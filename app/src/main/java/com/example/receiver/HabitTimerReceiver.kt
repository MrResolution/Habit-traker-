package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.example.data.AppDatabase
import com.example.data.GoalUnit
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitProgress
import com.example.data.HabitRepository
import com.example.util.NotificationHelper
import com.example.widget.HabitProgressWidget
import com.example.widget.QuickCheckInWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Finishes a habit whose timer runs out while its card is not on screen, and says so.
 * The timer itself is only a start time in the database, so it survives the app being closed.
 */
class HabitTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                finishElapsed(context, notify = true)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to finish a timer", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "HabitTimerReceiver"

        // A card on screen finishes its own timer and shows the fox. The alarm leaves it that chance.
        private const val HEAD_START_MS = 2_000L

        /** Completes every timer that has reached its goal, and sets the alarm again for the others. */
        suspend fun finishElapsed(context: Context, notify: Boolean) {
            val database = AppDatabase.getDatabase(context)
            val repository = HabitRepository(database.habitDao(), database)
            var hasChanged = false
            for (timer in repository.getRunningTimers()) {
                val habit = repository.getHabit(timer.habitId) ?: continue
                val goal = countdownOf(habit) ?: continue
                if (timer.amountAt(System.currentTimeMillis()) < goal.amount) {
                    schedule(context, habit, timer)
                } else if (repository.finish(habit.id, timer.date, goal.amount, context = context) != null) {
                    hasChanged = true
                    if (notify) NotificationHelper.showTimerFinishedNotification(context, habit, goal)
                }
            }
            if (hasChanged) {
                HabitProgressWidget().updateAll(context)
                QuickCheckInWidget().updateAll(context)
            }
        }

        fun schedule(context: Context, habit: Habit, timer: HabitProgress) {
            val goal = countdownOf(habit) ?: return
            val startedAt = timer.runningSince ?: return
            val at = startedAt + (goal.amount - timer.amount) * 1000L + HEAD_START_MS
            val alarms = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val alarm = pendingIntent(context, habit.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
            val isExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            try {
                if (isExact) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
                } else {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
                }
            } catch (e: SecurityException) { // the permission was taken away a moment ago
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
            }
        }

        fun cancel(context: Context, habitId: Int) {
            val alarms = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            pendingIntent(context, habitId, PendingIntent.FLAG_NO_CREATE)?.let {
                alarms.cancel(it)
                it.cancel()
            }
        }

        /** A night has no countdown: it ends when the sleeper says so. */
        private fun countdownOf(habit: Habit): HabitGoal? =
            HabitGoal.of(habit)?.takeIf { it.unit == GoalUnit.SECOND && it.activity != HabitActivity.SLEEP }

        private fun pendingIntent(context: Context, habitId: Int, flag: Int): PendingIntent? =
            PendingIntent.getBroadcast(
                context, habitId, Intent(context, HabitTimerReceiver::class.java), flag or PendingIntent.FLAG_IMMUTABLE
            )
    }
}

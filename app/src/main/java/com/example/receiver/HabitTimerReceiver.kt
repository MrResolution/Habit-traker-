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
import com.example.util.LiveTimerNotification
import com.example.util.NotificationHelper
import com.example.widget.HabitProgressWidget
import com.example.widget.QuickCheckInWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Finishes a habit whose timer runs out while its card is not on screen, and says so. Also moves the bar of the
 * [LiveTimerNotification] on, and answers its buttons.
 * The timer itself is only a start time in the database, so it survives the app being closed.
 */
class HabitTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_PAUSE, ACTION_RESUME, ACTION_FINISH -> onButton(context, intent)
                    else -> finishElapsed(context, notify = true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to finish a timer", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun onButton(context: Context, intent: Intent) {
        val habitId = intent.getIntExtra(EXTRA_HABIT, -1)
        val date = intent.getStringExtra(EXTRA_DATE) ?: return
        val database = AppDatabase.getDatabase(context)
        val repository = HabitRepository(database.habitDao(), database)
        val habit = repository.getHabit(habitId)
        val goal = habit?.let(::countdownOf)
        if (goal == null || repository.isDone(habitId, date)) return cancel(context, habitId)
        when (intent.action) {
            ACTION_PAUSE -> {
                repository.pauseTimer(habitId, date)
                cancelAlarms(context, habitId)
                repository.getTimer(habitId, date)?.let { LiveTimerNotification.show(context, habit, goal, it) }
            }
            ACTION_RESUME -> repository.startTimer(habitId, date)?.let { start(context, habit, it) }
            ACTION_FINISH -> {
                cancel(context, habitId)
                if (repository.finish(habitId, date, goal.amount, context = context) != null) refreshWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.example.timer.PAUSE"
        const val ACTION_RESUME = "com.example.timer.RESUME"
        const val ACTION_FINISH = "com.example.timer.FINISH"
        const val EXTRA_HABIT = "habitId"
        const val EXTRA_DATE = "date"

        private const val ACTION_NEXT_PART = "com.example.timer.NEXT_PART"
        private const val TAG = "HabitTimerReceiver"

        // A card on screen finishes its own timer and shows the fox. The alarm leaves it that chance.
        private const val HEAD_START_MS = 2_000L

        /**
         * Completes every timer that has reached its goal, and sets the alarms again for the others.
         * Their notification is only brought up to date, as someone may have swiped it away, unless [show] asks for it.
         */
        suspend fun finishElapsed(context: Context, notify: Boolean, show: Boolean = false) {
            val database = AppDatabase.getDatabase(context)
            val repository = HabitRepository(database.habitDao(), database)
            var hasChanged = false
            for (timer in repository.getRunningTimers()) {
                val habit = repository.getHabit(timer.habitId) ?: continue
                val goal = countdownOf(habit) ?: continue
                if (timer.amountAt(System.currentTimeMillis()) < goal.amount) {
                    schedule(context, habit, timer)
                    if (show || LiveTimerNotification.isShown(context, habit.id)) LiveTimerNotification.show(context, habit, goal, timer)
                } else {
                    cancel(context, habit.id)
                    if (repository.finish(habit.id, timer.date, goal.amount, context = context) == null) continue
                    hasChanged = true
                    if (notify) NotificationHelper.showTimerFinishedNotification(context, habit, goal)
                }
            }
            if (hasChanged) refreshWidgets(context)
        }

        private suspend fun refreshWidgets(context: Context) {
            HabitProgressWidget().updateAll(context)
            QuickCheckInWidget().updateAll(context)
        }

        /** For a timer that was started just now: sets its alarms and shows it outside the app. */
        fun start(context: Context, habit: Habit, timer: HabitProgress) {
            schedule(context, habit, timer)
            countdownOf(habit)?.let { LiveTimerNotification.show(context, habit, it, timer) }
        }

        private fun schedule(context: Context, habit: Habit, timer: HabitProgress) {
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
            // The next part only moves a bar. That can wait until the phone is awake.
            val nextPartAt = LiveTimerNotification.nextPartAt(goal, timer, System.currentTimeMillis()) ?: return
            val nextPart = pendingIntent(context, habit.id, PendingIntent.FLAG_UPDATE_CURRENT, ACTION_NEXT_PART) ?: return
            try {
                if (isExact) alarms.setExact(AlarmManager.RTC, nextPartAt, nextPart) else alarms.set(AlarmManager.RTC, nextPartAt, nextPart)
            } catch (e: SecurityException) {
                alarms.set(AlarmManager.RTC, nextPartAt, nextPart)
            }
        }

        /** Ends the alarms and the notification of a habit's timer. */
        fun cancel(context: Context, habitId: Int) {
            cancelAlarms(context, habitId)
            LiveTimerNotification.cancel(context, habitId)
        }

        private fun cancelAlarms(context: Context, habitId: Int) {
            val alarms = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            for (action in listOf(null, ACTION_NEXT_PART)) {
                pendingIntent(context, habitId, PendingIntent.FLAG_NO_CREATE, action)?.let {
                    alarms.cancel(it)
                    it.cancel()
                }
            }
        }

        /** A night has no countdown: it ends when the sleeper says so. */
        fun countdownOf(habit: Habit): HabitGoal? =
            HabitGoal.of(habit)?.takeIf { it.unit == GoalUnit.SECOND && it.activity != HabitActivity.SLEEP }

        private fun pendingIntent(context: Context, habitId: Int, flag: Int, action: String? = null): PendingIntent? =
            PendingIntent.getBroadcast(
                context, habitId, Intent(context, HabitTimerReceiver::class.java).setAction(action), flag or PendingIntent.FLAG_IMMUTABLE
            )
    }
}

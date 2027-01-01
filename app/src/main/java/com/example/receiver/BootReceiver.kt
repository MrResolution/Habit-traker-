package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val habits = db.habitDao().getAllHabitsList()
                    habits.forEach { habit ->
                        if (habit.isNotificationEnabled && !habit.reminderTime.isNullOrEmpty()) {
                            NotificationReceiver.scheduleNotification(
                                context,
                                habit.id,
                                habit.name,
                                habit.description.ifEmpty { "Keep going with your daily goals!" },
                                habit.reminderTime!!
                            )
                        }
                    }
                    HabitTimerReceiver.finishElapsed(context, notify = true, show = true)
                    IncompleteHabitsReceiver.scheduleEveningReminder(context)
                    LeaderboardReminderReceiver.scheduleWeeklyLeaderboardReminder(context)
                } catch (e: Exception) {
                    android.util.Log.e("BootReceiver", "Failed to reschedule habit notifications on boot", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

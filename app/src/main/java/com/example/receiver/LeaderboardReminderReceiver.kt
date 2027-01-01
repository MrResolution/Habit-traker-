package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.AppDatabase
import com.example.data.FirestoreRepository
import com.example.data.ScoringEngine
import com.example.data.ThemePreferences
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.Calendar

class LeaderboardReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(context)
                val habits = db.habitDao().getAllHabitsList()
                val logs = db.habitDao().getAllLogsList()
                val milestones = db.streakMilestoneDao().getAllMilestonesList()

                val scoreBreakdown = ScoringEngine.calculateScore(habits, logs, milestones)
                val userScore = scoreBreakdown.totalScore

                // Fetch current user rank from Firestore leaderboard if available
                val firestoreRepo = FirestoreRepository()
                val uid = firestoreRepo.getCurrentUserId()
                var userRank = 1

                if (uid != null) {
                    val entries = firestoreRepo.getLeaderboard().firstOrNull() ?: emptyList()
                    val index = entries.indexOfFirst { it.userId == uid }
                    if (index != -1) {
                        userRank = index + 1
                    }
                }

                if (uid != null && ThemePreferences.getInstance(context).isOnLeaderboard.value) {
                    NotificationHelper.showWeeklyLeaderboardSummaryNotification(context, userRank, userScore)
                }

                // Reschedule for next Sunday
                scheduleWeeklyLeaderboardReminder(context)
            } catch (e: Exception) {
                android.util.Log.e("LeaderboardReminderReceiver", "Error sending weekly leaderboard summary", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val REQUEST_CODE = 9006

        fun scheduleWeeklyLeaderboardReminder(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, LeaderboardReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                timeInMillis = System.currentTimeMillis()
                set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
                set(Calendar.HOUR_OF_DAY, 17) // 5:00 PM Sunday
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.WEEK_OF_YEAR, 1)
                }
            }

            val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            try {
                if (canScheduleExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val launchIntent = Intent(context, com.example.MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    val showIntent = PendingIntent.getActivity(
                        context,
                        0,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val clockInfo = AlarmManager.AlarmClockInfo(calendar.timeInMillis, showIntent)
                    alarmManager.setAlarmClock(clockInfo, pendingIntent)
                } else if (canScheduleExact) {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
                }
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
                }
            }
        }
    }
}

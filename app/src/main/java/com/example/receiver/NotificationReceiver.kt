package com.example.receiver

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import com.example.data.AppDatabase
import com.example.data.HabitRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.widget.HabitProgressWidget
import com.example.widget.QuickCheckInWidget
import androidx.glance.appwidget.updateAll

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getIntExtra("habitId", -1)
        val action = intent.action

        if (action == "ACTION_MARK_DONE" && habitId != -1) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val repository = HabitRepository(db.habitDao(), db)
                    val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    val existingLogs = db.habitDao().getLogsForHabitSuspend(habitId)
                    val isAlreadyCompleted = existingLogs.any { it.date == dateStr }
                    // Only complete if not already completed today
                    if (!isAlreadyCompleted) {
                        repository.toggleHabitCompletion(habitId, dateStr, context)
                        HabitTimerReceiver.cancel(context, habitId) // done is done
                    }
                    
                    try {
                        NotificationManagerCompat.from(context).cancel(habitId)
                    } catch (e: Exception) {
                        android.util.Log.e("NotificationReceiver", "Error cancelling notification", e)
                    }

                    // Refresh widgets to reflect the updated state
                    HabitProgressWidget().updateAll(context)
                    QuickCheckInWidget().updateAll(context)
                } catch (e: Exception) {
                    android.util.Log.e("NotificationReceiver", "Error marking habit done", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val habitName = intent.getStringExtra("habitName") ?: "Habit"
        val habitDesc = intent.getStringExtra("habitDesc") ?: "Keep going with your daily goals!"
        val timeStr = intent.getStringExtra("timeStr")

        if (action == "ACTION_SNOOZE" && habitId != -1) {
            // Schedule a 15-minute snooze alarm
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            if (alarmManager != null) {
                val snoozeIntent = Intent(context, NotificationReceiver::class.java).apply {
                    putExtra("habitId", habitId)
                    putExtra("habitName", habitName)
                    putExtra("habitDesc", habitDesc)
                    // Don't pass timeStr so the snoozed notification won't reschedule daily alarms
                }
                val requestCode = habitId * 1000 + 999
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val triggerTime = System.currentTimeMillis() + 15 * 60 * 1000 // 15 minutes from now
                scheduleZeroDelayAlarm(context, alarmManager, triggerTime, pendingIntent)
            }
            NotificationManagerCompat.from(context).cancel(habitId)
            return
        }

        showNotification(context, habitId, habitName, habitDesc, timeStr)
        
        // Re-schedule the alarm for the next day since setExact is a one-shot alarm
        if (timeStr != null) {
            scheduleNotification(context, habitId, habitName, habitDesc, timeStr)
        }
    }

    @SuppressLint("MissingPermission")
    private fun showNotification(context: Context, habitId: Int, habitName: String, habitDesc: String, timeStr: String? = null) {
        val channelId = "habit_reminders_v2"
        val soundUri: Uri = Uri.parse("android.resource://" + context.packageName + "/" + R.raw.notification_sound)
        val vibrationPattern = longArrayOf(0, 250, 250, 250)
        
        // Create Notification Channel on Android O+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Habit Reminders"
            val descriptionText = "Get reminders to keep up with your daily habits"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
                setSound(soundUri, audioAttributes)
                enableVibration(true)
                this.vibrationPattern = vibrationPattern
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }

        // Action when clicking the notification (opens main screen)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            context,
            habitId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action for "Mark Done"
        val markDoneIntent = Intent(context, NotificationReceiver::class.java).apply {
            action = "ACTION_MARK_DONE"
            putExtra("habitId", habitId)
        }
        val markDonePendingIntent = PendingIntent.getBroadcast(
            context,
            habitId * 1000 + 997,
            markDoneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action for "Snooze"
        val snoozeIntent = Intent(context, NotificationReceiver::class.java).apply {
            action = "ACTION_SNOOZE"
            putExtra("habitId", habitId)
            putExtra("habitName", habitName)
            putExtra("habitDesc", habitDesc)
            putExtra("timeStr", timeStr)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            habitId * 1000 + 998,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setContentTitle("Goal Reminder: $habitName")
            .setContentText(habitDesc)
            .setColor(android.graphics.Color.parseColor("#9D4EDD")) // Custom Color (Neon Purple)
            .setSound(soundUri)
            .setVibrate(vibrationPattern)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_edit, "Mark Done", markDonePendingIntent)
            .addAction(android.R.drawable.ic_menu_recent_history, "Snooze", snoozePendingIntent)
            .setAutoCancel(true)

        try {
            with(NotificationManagerCompat.from(context)) {
                notify(habitId, builder.build())
            }
        } catch (e: SecurityException) {
            android.util.Log.e("NotificationReceiver", "POST_NOTIFICATIONS permission missing or denied", e)
        } catch (e: Exception) {
            android.util.Log.e("NotificationReceiver", "Failed to post notification", e)
        }
    }

    companion object {
        fun scheduleNotification(context: Context, habitId: Int, habitName: String, habitDesc: String, timeStr: String) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            
            val intent = Intent(context, NotificationReceiver::class.java).apply {
                putExtra("habitId", habitId)
                putExtra("habitName", habitName)
                putExtra("habitDesc", habitDesc)
                putExtra("timeStr", timeStr)
            }

            val times = timeStr.split(",")
            times.forEachIndexed { index, time ->
                val requestCode = habitId * 1000 + index
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                // Parse time string e.g. "08:00"
                val parts = time.trim().split(":")
                if (parts.size == 2) {
                    val hour = parts[0].toIntOrNull()
                    val minute = parts[1].toIntOrNull()
                    if (hour != null && minute != null) {
                        val calendar = Calendar.getInstance().apply {
                            timeInMillis = System.currentTimeMillis()
                            set(Calendar.HOUR_OF_DAY, hour)
                            set(Calendar.MINUTE, minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                            // If the time has already passed today, set it for tomorrow
                            if (timeInMillis <= System.currentTimeMillis()) {
                                add(Calendar.DAY_OF_YEAR, 1)
                            }
                        }

                        val triggerTime = calendar.timeInMillis
                        scheduleZeroDelayAlarm(context, alarmManager, triggerTime, pendingIntent)
                    }
                }
            }
        }

        private fun scheduleZeroDelayAlarm(
            context: Context,
            alarmManager: AlarmManager,
            triggerTime: Long,
            pendingIntent: PendingIntent
        ) {
            val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            try {
                if (canScheduleExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    val showIntent = PendingIntent.getActivity(
                        context,
                        0,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val clockInfo = AlarmManager.AlarmClockInfo(triggerTime, showIntent)
                    alarmManager.setAlarmClock(clockInfo, pendingIntent)
                } else if (canScheduleExact) {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            }
        }

        fun cancelNotification(context: Context, habitId: Int) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, NotificationReceiver::class.java)
            for (index in 0..999) {
                val requestCode = habitId * 1000 + index
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pendingIntent != null) {
                    alarmManager.cancel(pendingIntent)
                    pendingIntent.cancel()
                }
            }
        }
    }
}

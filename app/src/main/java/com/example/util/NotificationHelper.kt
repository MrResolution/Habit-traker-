package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Habit

object NotificationHelper {

    private const val CHANNEL_DO_ALL = "do_all_celebration_v1"
    private const val CHANNEL_INCOMPLETE = "incomplete_activities_v1"
    private const val CHANNEL_LEADERBOARD = "leaderboard_updates_v1"
    private const val CHANNEL_TIMER = "habit_timer_v1"

    private const val NOTIF_ID_DO_ALL = 9001
    private const val NOTIF_ID_INCOMPLETE = 9002
    private const val NOTIF_ID_LEADERBOARD = 9003
    private const val NOTIF_ID_WEEKLY_LEADERBOARD = 9004
    private const val NOTIF_ID_TIMER = 9005

    private fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val soundUri: Uri = Uri.parse("android.resource://" + context.packageName + "/" + R.raw.notification_sound)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            val vibrationPattern = longArrayOf(0, 250, 250, 250)

            // Do All Channel
            val doAllChannel = NotificationChannel(
                CHANNEL_DO_ALL,
                "Daily Achievements",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for completing all daily habits"
                setSound(soundUri, audioAttributes)
                enableVibration(true)
                this.vibrationPattern = vibrationPattern
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            // Timer Channel
            val timerChannel = NotificationChannel(
                CHANNEL_TIMER,
                "Finished Timers",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Tells you when a habit's timer is done"
                setSound(soundUri, audioAttributes)
                enableVibration(true)
                this.vibrationPattern = vibrationPattern
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(timerChannel)

            // Incomplete Activities Channel
            val incompleteChannel = NotificationChannel(
                CHANNEL_INCOMPLETE,
                "Incomplete Activity Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for uncompleted daily activities"
                setSound(soundUri, audioAttributes)
                enableVibration(true)
                this.vibrationPattern = vibrationPattern
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            // Leaderboard Channel
            val leaderboardChannel = NotificationChannel(
                CHANNEL_LEADERBOARD,
                "Leaderboard Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Updates about your leaderboard position and weekly ranking"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            notificationManager.createNotificationChannel(doAllChannel)
            notificationManager.createNotificationChannel(incompleteChannel)
            notificationManager.createNotificationChannel(leaderboardChannel)
        }
    }

    private fun getLaunchPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showTimerFinishedNotification(context: Context, habit: Habit, goal: com.example.data.HabitGoal) {
        createNotificationChannels(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${habit.name}: done!")
            .setContentText("${goal.total()} finished. It is checked off for today.")
            .setColor(android.graphics.Color.parseColor("#8B5CF6"))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(getLaunchPendingIntent(context, NOTIF_ID_TIMER))
            .setAutoCancel(true)
        try {
            NotificationManagerCompat.from(context).notify("timer", habit.id, builder.build())
        } catch (e: SecurityException) {
            android.util.Log.e("NotificationHelper", "Notification permission denied", e)
        }
    }

    fun showDoAllNotification(context: Context, completedCount: Int) {
        createNotificationChannels(context)
        val pendingIntent = getLaunchPendingIntent(context, NOTIF_ID_DO_ALL)

        val largeIcon = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)

        val builder = NotificationCompat.Builder(context, CHANNEL_DO_ALL)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setContentTitle("It's Do All! Perfect Day Achieved")
            .setContentText("Outstanding consistency! You completed all $completedCount habits today.")
            .setColor(android.graphics.Color.parseColor("#9D4EDD"))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            with(NotificationManagerCompat.from(context)) {
                notify(NOTIF_ID_DO_ALL, builder.build())
            }
        } catch (e: SecurityException) {
            android.util.Log.e("NotificationHelper", "POST_NOTIFICATIONS permission missing", e)
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to post Do All notification", e)
        }
    }

    fun showIncompleteActivitiesNotification(context: Context, incompleteHabits: List<Habit>) {
        if (incompleteHabits.isEmpty()) return
        createNotificationChannels(context)
        val pendingIntent = getLaunchPendingIntent(context, NOTIF_ID_INCOMPLETE)

        val namesStr = incompleteHabits.take(3).joinToString(", ") { it.name } +
                if (incompleteHabits.size > 3) " and ${incompleteHabits.size - 3} more" else ""
        val countStr = "${incompleteHabits.size} habit${if (incompleteHabits.size > 1) "s" else ""}"

        val largeIcon = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)

        val builder = NotificationCompat.Builder(context, CHANNEL_INCOMPLETE)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setContentTitle("Incomplete Activities Reminder")
            .setContentText("You have $countStr remaining today: $namesStr. Complete them before midnight to maintain your streak.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("You have $countStr remaining today: $namesStr. Complete them before midnight to maintain your streak."))
            .setColor(android.graphics.Color.parseColor("#9D4EDD"))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            with(NotificationManagerCompat.from(context)) {
                notify(NOTIF_ID_INCOMPLETE, builder.build())
            }
        } catch (e: SecurityException) {
            android.util.Log.e("NotificationHelper", "POST_NOTIFICATIONS permission missing", e)
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to post Incomplete Activities notification", e)
        }
    }

    fun showLeaderboardRankChangeNotification(context: Context, oldRank: Int, newRank: Int, score: Int) {
        createNotificationChannels(context)
        val pendingIntent = getLaunchPendingIntent(context, NOTIF_ID_LEADERBOARD)

        val message = if (newRank < oldRank) {
            "Congratulations! You climbed to rank #$newRank on the global leaderboard with $score points."
        } else {
            "Another user passed your position. You are now ranked #$newRank with $score points."
        }

        val largeIcon = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)

        val builder = NotificationCompat.Builder(context, CHANNEL_LEADERBOARD)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setContentTitle("Leaderboard Update")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setColor(android.graphics.Color.parseColor("#9D4EDD"))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            with(NotificationManagerCompat.from(context)) {
                notify(NOTIF_ID_LEADERBOARD, builder.build())
            }
        } catch (e: SecurityException) {
            android.util.Log.e("NotificationHelper", "POST_NOTIFICATIONS permission missing", e)
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to post Leaderboard notification", e)
        }
    }

    fun showWeeklyLeaderboardSummaryNotification(context: Context, rank: Int, score: Int) {
        createNotificationChannels(context)
        val pendingIntent = getLaunchPendingIntent(context, NOTIF_ID_WEEKLY_LEADERBOARD)

        val message = "Weekly Leaderboard Summary: You are currently ranked #$rank with $score points. Complete your daily habits to climb higher."

        val largeIcon = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)

        val builder = NotificationCompat.Builder(context, CHANNEL_LEADERBOARD)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setContentTitle("Weekly Leaderboard Standing")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setColor(android.graphics.Color.parseColor("#9D4EDD"))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            with(NotificationManagerCompat.from(context)) {
                notify(NOTIF_ID_WEEKLY_LEADERBOARD, builder.build())
            }
        } catch (e: SecurityException) {
            android.util.Log.e("NotificationHelper", "POST_NOTIFICATIONS permission missing", e)
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to post Weekly Leaderboard notification", e)
        }
    }
}

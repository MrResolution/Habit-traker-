package com.example.util

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.ProgressStyle
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitProgress
import com.example.receiver.HabitTimerReceiver

/**
 * A habit's timer outside the app: on the lock screen, and from Android 16 on as a Live Update with a countdown in the
 * status bar. The system counts down by itself. Only the bar and the block wait for the next [show].
 */
object LiveTimerNotification {

    private const val CHANNEL = "habit_timer_live_v1"
    private const val TAG = "timer_live" // the finished timer uses "timer"
    private const val ORANGE = 0xFFF1761D.toInt()

    // The alarm that finishes the timer comes a little after zero. Should it be late, no minus is shown.
    private const val GRACE_MS = 5_000L

    // A paused timer that nobody comes back to. Its card keeps the time.
    private const val PAUSED_MS = 60 * 60 * 1000L

    fun show(context: Context, habit: Habit, goal: HabitGoal, timer: HabitProgress) {
        val now = System.currentTimeMillis()
        notify(context, habit.id, build(context, habit, goal, timer, now))
    }

    fun cancel(context: Context, habitId: Int) = NotificationManagerCompat.from(context).cancel(TAG, habitId)

    /** False once the user has swiped it away. */
    fun isShown(context: Context, habitId: Int): Boolean =
        NotificationManagerCompat.from(context).activeNotifications.any { it.tag == TAG && it.id == habitId }

    /** [timer] either runs, or was paused on the notification itself and can go on from there. */
    internal fun build(context: Context, habit: Habit, goal: HabitGoal, timer: HabitProgress, now: Long): android.app.Notification {
        val done = timer.amountAt(now).coerceAtMost(goal.amount)
        val left = goal.amount - done
        val isRunning = timer.runningSince != null
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.app_logo))
            .setContentTitle(habit.name)
            .setContentText(if (isRunning) partText(goal, done) else "Paused, ${HabitGoal.clock(left)} left")
            .setColor(ORANGE)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(context))
            // Paused, it stays a Live Update, with "Resume" one tap away. Elsewhere it can then be swiped away.
            .setOngoing(isRunning || Build.VERSION.SDK_INT >= 36)
            .setRequestPromotedOngoing(true)
        if (isRunning) {
            builder.setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
                .setWhen(now + left * 1000L)
                .setTimeoutAfter(left * 1000L + GRACE_MS)
                .addAction(0, "Pause", action(context, habit.id, timer.date, HabitTimerReceiver.ACTION_PAUSE))
        } else {
            builder.setShowWhen(false).setShortCriticalText("Paused")
                .setTimeoutAfter(PAUSED_MS)
                .addAction(0, "Resume", action(context, habit.id, timer.date, HabitTimerReceiver.ACTION_RESUME))
        }
        builder.addAction(0, "Finish", action(context, habit.id, timer.date, HabitTimerReceiver.ACTION_FINISH))
        // A meditation has one part, so its bar would stand still
        if (goal.parts > 1) {
            if (Build.VERSION.SDK_INT >= 36) {
                val part = goal.amount / goal.parts
                builder.setStyle(
                    ProgressStyle().setProgress(done).setProgressSegments(
                        List(goal.parts) { index ->
                            ProgressStyle.Segment(if (index < goal.parts - 1) part else goal.amount - part * index).setColor(ORANGE)
                        }
                    )
                )
            } else builder.setProgress(goal.amount, done, false)
        }
        return builder.build()
    }

    internal fun partText(goal: HabitGoal, done: Int): String =
        if (goal.activity == HabitActivity.STUDY && goal.parts > 1) {
            "Block ${(done / (goal.amount / goal.parts) + 1).coerceAtMost(goal.parts)} of ${goal.parts}"
        } else "${goal.total()} today"

    /** When the next part begins, or null during the last one. */
    internal fun nextPartAt(goal: HabitGoal, timer: HabitProgress, now: Long): Long? {
        val startedAt = timer.runningSince ?: return null
        val part = goal.amount / goal.parts
        val next = timer.amountAt(now) / part + 1
        return if (next >= goal.parts) null else startedAt + (next * part - timer.amount) * 1000L
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0,
        // as from the launcher: the app comes back as it was left
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun action(context: Context, habitId: Int, date: String, action: String) = PendingIntent.getBroadcast(
        context, habitId,
        Intent(context, HabitTimerReceiver::class.java).setAction(action)
            .putExtra(HabitTimerReceiver.EXTRA_HABIT, habitId).putExtra(HabitTimerReceiver.EXTRA_DATE, date),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    @SuppressLint("MissingPermission") // without it, nothing is shown and the timer runs all the same
    private fun notify(context: Context, habitId: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Quiet, but not of low importance: Android leaves those off the lock screen
            val channel = NotificationChannel(CHANNEL, "Running Timers", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                description = "Shows how much time is left while a habit's timer runs"
                setShowBadge(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        try {
            NotificationManagerCompat.from(context).notify(TAG, habitId, notification)
        } catch (e: SecurityException) {
            android.util.Log.w("LiveTimer", "Notification permission denied", e)
        }
    }
}

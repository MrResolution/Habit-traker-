package com.example

import android.app.Application
import android.app.Notification
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.Habit
import com.example.data.HabitGoal
import com.example.data.HabitProgress
import com.example.util.LiveTimerNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 37], application = Application::class)
class LiveTimerNotificationTest {

    private val now = 1_800_000_000_000L
    private val study = Habit(id = 1, name = "Study 2 hours")
    private val goal = HabitGoal.of(study)!! // three blocks of 40 minutes

    private fun build(habit: Habit, amount: Int, runningSince: Long?): Notification = LiveTimerNotification.build(
        ApplicationProvider.getApplicationContext(), habit, HabitGoal.of(habit)!!, HabitProgress(habit.id, "2027-01-15", amount, runningSince), now
    )

    private fun Notification.text() = extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString()
    private fun Notification.buttons() = actions.map { it.title.toString() }

    @Test
    fun aRunningTimerCountsDownToItsEnd() {
        val shown = build(study, amount = 600, runningSince = now - 2_000_000) // 2600 of 7200 seconds

        assertEquals("Block 2 of 3", shown.text())
        assertEquals(now + 4_600_000, shown.`when`)
        assertTrue(shown.extras.getBoolean(NotificationCompat.EXTRA_SHOW_CHRONOMETER))
        assertTrue(shown.extras.getBoolean(NotificationCompat.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertTrue(NotificationCompat.getOngoing(shown))
        assertEquals(listOf("Pause", "Finish"), shown.buttons())
        if (Build.VERSION.SDK_INT >= 36) assertTrue(shown.hasPromotableCharacteristics())
        else assertEquals(2_600, shown.extras.getInt(NotificationCompat.EXTRA_PROGRESS))
    }

    @Test
    fun aPausedTimerStandsStillAndCanGoOn() {
        val shown = build(study, amount = 2_600, runningSince = null)

        assertEquals("Paused, 1:16:40 left", shown.text())
        assertFalse(shown.extras.getBoolean(NotificationCompat.EXTRA_SHOW_CHRONOMETER))
        if (Build.VERSION.SDK_INT >= 36) assertTrue(shown.hasPromotableCharacteristics())
        else assertFalse(NotificationCompat.getOngoing(shown)) // can be swiped away
        assertEquals(listOf("Resume", "Finish"), shown.buttons())
    }

    @Test
    fun aMeditationHasNoBar() {
        val shown = build(Habit(id = 2, name = "Meditate 10 minutes"), amount = 0, runningSince = now)

        assertEquals("10 minutes today", shown.text())
        assertEquals(0, shown.extras.getInt(NotificationCompat.EXTRA_PROGRESS_MAX))
        if (Build.VERSION.SDK_INT >= 36) assertTrue(shown.hasPromotableCharacteristics())
    }

    @Test
    fun theBarMovesWhenABlockBegins() {
        fun next(amount: Int, startedAt: Long) = LiveTimerNotification.nextPartAt(goal, HabitProgress(1, "2027-01-15", amount, startedAt), now)

        assertEquals(now + 2_400_000, next(amount = 0, startedAt = now))
        assertEquals(now + 1_800_000, next(amount = 600, startedAt = now))
        assertEquals(now + 2_400_000, next(amount = 0, startedAt = now - 2_400_000)) // the second block begins right now
        assertNull(next(amount = 4_800, startedAt = now)) // the last one ends with the timer
    }
}

package com.example

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.HabitGoal
import com.example.data.HabitProgress
import com.example.data.HabitRepository
import com.example.data.SleepRating
import com.example.receiver.HabitTimerReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Uses the interactive cards: counting, timers, nights, and choosing a goal. */
@RunWith(AndroidJUnit4::class)
class HabitCardsInstrumentedTest : DashboardTest() {

    private fun save(id: Int, amount: Int, date: String = day(0), runningSince: Long? = null) =
        runBlocking { dao.saveProgress(HabitProgress(id, date, amount, runningSince)) }

    private fun isDone(id: Int) = runBlocking { dao.getLogsForHabitSuspend(id).any { it.date == day(0) } }

    private fun press(tag: String, action: Int = AccessibilityNodeInfo.ACTION_CLICK) =
        assertTrue(tag, waitFor(tag) { byTag(tag) }.performAction(action))

    /** Clicks the element or the parent that handles its clicks, once a dialog that is still opening takes them. */
    private fun clickWhenReady(what: String, matches: (AccessibilityNodeInfo) -> Boolean) {
        waitFor(what) {
            var node = find(matches)
            while (node != null && !node.isClickable) node = node.parent
            node?.takeIf { it.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        }
        SystemClock.sleep(300)
    }

    @Test
    fun theBottleIsEmptyAfterTheLastGlass() {
        add(1, "Drink water", goal = 0)
        add(2, "Call Grandma")
        showDashboard()

        for (glasses in 1..4) {
            press("habit_card_1")
            waitFor("$glasses glasses") { byText("$glasses of 5 glasses") }
        }
        assertFalse(isDone(1))
        press("minus_1")
        waitFor("one glass back") { byText("3 of 5 glasses") }
        repeat(2) { press("habit_card_1"); SystemClock.sleep(200) }

        waitFor("the headline") { byText("Bottle empty!") }
        assertTrue(isDone(1))
        waitUntilGone("fox_celebration", timeout = 12_000)
        // it joins the Done rows, where a tap opens the card again
        press("done_row_1")
        // a tap on the finished card changes nothing, the button does
        press("habit_card_1")
        SystemClock.sleep(400)
        assertTrue(isDone(1))
        press("minus_1")
        waitFor("four again") { byText("4 of 5 glasses") }
        assertFalse(isDone(1))
    }

    @Test
    fun aTimerPausesGoesOnAndFinishesItself() {
        add(1, "Meditate", goal = 60)
        add(2, "Call Grandma")
        save(1, amount = 50)
        showDashboard(darkTheme = true)

        waitFor("the saved time") { byText("0:10 left, paused") }
        val start = SystemClock.elapsedRealtime()
        press("habit_card_1")
        waitFor("a breath") { byText("Breathe in") }
        SystemClock.sleep(2_000)
        press("habit_card_1")
        waitFor("the pause") { find { it.text?.endsWith("left, paused") == true } }
        val saved = runBlocking { dao.getProgress(1, day(0))!! }
        assertNull(saved.runningSince)
        val passed = ((SystemClock.elapsedRealtime() - start) / 1000).toInt() // a slow emulator takes its time
        assertTrue("${saved.amount} s after $passed s", saved.amount in 51..50 + passed)
        press("habit_card_1")

        waitFor("the headline", timeout = 12_000) { byText("Mind cleared!") }
        assertTrue(isDone(1))
    }

    @Test
    fun aTimerFinishesWhileTheAppIsClosed() {
        add(1, "Study", goal = 60)
        val timer = HabitProgress(1, day(0), 57, System.currentTimeMillis())
        runBlocking {
            dao.saveProgress(timer)
            HabitTimerReceiver.schedule(context, dao.getHabitByIdSuspend(1)!!, timer)
        }

        val end = SystemClock.uptimeMillis() + 20_000
        while (!isDone(1) && SystemClock.uptimeMillis() < end) SystemClock.sleep(200)

        assertTrue(isDone(1))
        assertTrue(runBlocking { dao.getRunningProgress() }.isEmpty())
    }

    @Test
    fun aNightIsRatedInTheMorning() {
        add(1, "Sleep 8 hours", goal = 0)
        add(2, "Call Grandma")
        save(1, amount = 0, date = day(-1), runningSince = System.currentTimeMillis() - 7 * 3_600_000L - 40 * 60_000L)
        showDashboard()

        waitFor("the night") { find { it.text?.startsWith("Asleep since") == true } }
        SystemClock.sleep(1_200)
        press("wake_up_1")
        waitFor("the question") { byText("How did you sleep?") }
        SystemClock.sleep(1_500)
        press("sleep_good_1")

        waitFor("the headline") { byText("Well rested!") }
        waitUntilGone("fox_celebration", timeout = 12_000)
        press("done_row_1")
        waitFor("the night") { byText("7 h 40 min, slept well") }
        assertEquals(SleepRating.GOOD, runBlocking { dao.getProgress(1, day(0))!!.rating })
    }

    @Test
    fun theGoalCanBeChangedOrTurnedOff() {
        add(1, "Read 20 pages", goal = 0)
        add(2, "Call Grandma")
        showDashboard()

        press("habit_card_1", AccessibilityNodeInfo.ACTION_LONG_CLICK)
        // a dialog is a window of its own, where the test tags are not visible
        clickWhenReady("the plus button") { it.contentDescription?.toString() == "More" }
        waitFor("the new goal") { byText("25 pages") }
        tap("Save")
        waitFor("the card follows") { byText("25 pages today") }

        press("habit_card_1", AccessibilityNodeInfo.ACTION_LONG_CLICK)
        clickWhenReady("the switch") { it.isCheckable }
        waitFor("the switch to be off") { byText("Off: one tap ticks the habit off") }
        tap("Save")
        SystemClock.sleep(600)
        assertEquals(HabitGoal.PLAIN, runBlocking { dao.getHabitByIdSuspend(1)!!.goalAmount })
        press("habit_card_1")
        waitFor("one tap is enough") { byText("Plot twist!") }
    }

    @Test
    fun aMissedHabitCanBeTickedOnAnEarlierDay() {
        add(1, "Call Grandma")
        add(2, "Drink water", goal = 0)
        // On a Monday there is no earlier day in the strip
        assumeTrue(weekStartsBeforeToday())
        showDashboard()

        press("day_${day(-1)}")
        press("did_it_1")
        waitFor("yesterday's log") { byTag("done_row_1") ?: byTag("fox_celebration") }
        assertTrue(runBlocking { dao.getLogsForHabitSuspend(1).map { it.date } } == listOf(day(-1)))
        assertFalse(isDone(1))
    }

    private fun weekStartsBeforeToday() =
        java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) != java.util.Calendar.MONDAY

    /** Every card with something on it, then every card finished. For looking at, and to see that nothing crashes. */
    @Test
    fun allCardsTogether() {
        val habits = listOf(
            "Drink water" to 2, "Evening gym" to 3, "Meditate" to 240, "Read 20 pages" to 10, "Morning run" to 1_000,
            "Study 1 hour" to 1_500, "Sleep 8 hours" to 0, "30 Min Workout" to 900, "Call Grandma" to 0
        )
        for (isDark in listOf(false, true)) {
            habits.forEachIndexed { index, (name, amount) ->
                add(index + 1, name, streak = 3, goal = 0)
                if (amount > 0) save(index + 1, amount)
            }
            val repository = HabitRepository(dao)
            runBlocking { repository.startTimer(6, day(0)) }
            showDashboard(darkTheme = isDark, firstCard = 9)
            scrollThrough()
            runBlocking { (1..9).forEach { repository.finish(it, day(0), HabitGoal.of(dao.getHabitByIdSuspend(it)!!)?.amount ?: 1) } }
            SystemClock.sleep(900)
            scrollThrough()
            scenario!!.close()
            runBlocking { dao.clearAllProgress(); dao.clearAllLogs(); dao.clearAllHabits() }
        }
    }

    /** Down to the end of the list and up again, with a stop at every screen. */
    private fun scrollThrough() {
        for (direction in listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
            SystemClock.sleep(900)
            while (byTag("today_list")?.performAction(direction) == true) SystemClock.sleep(900)
        }
    }
}

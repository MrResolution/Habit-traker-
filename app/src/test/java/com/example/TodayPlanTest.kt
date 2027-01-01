package com.example

import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.TodayPlan
import java.text.SimpleDateFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayPlanTest {

    private val monday = "2026-12-21"
    private val sunday = "2026-12-27"

    private fun habit(id: Int, name: String, reminder: String? = null, since: String = monday) = Habit(
        id = id, name = name, reminderTime = reminder, isNotificationEnabled = reminder != null,
        createdTimestamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(since)!!.time
    )

    private val sleep = habit(1, "Sleep 8 hours")
    private val call = habit(2, "Call Grandma")
    private val read = habit(3, "Read", "21:30")
    private val water = habit(4, "Drink water", "18:00, 08:00")
    private val walk = habit(5, "Walk")
    private val all = listOf(sleep, call, read, water, walk)

    @Test
    fun remindersComeFirstThenTheOthersAndSleepLast() {
        assertEquals(listOf(water, read, call, walk, sleep), TodayPlan.of(all, emptySet(), sunday).open)
    }

    @Test
    fun aReminderThatIsTurnedOffDoesNotCount() {
        val off = water.copy(isNotificationEnabled = false)
        assertEquals(listOf(read, call, off), TodayPlan.of(listOf(call, off, read), emptySet(), sunday).open)
    }

    @Test
    fun doneHabitsLeaveTheOpenOnes() {
        val plan = TodayPlan.of(all, setOf(4, 2), sunday)
        assertEquals(listOf(call, water), plan.done)
        assertEquals(listOf(read, walk, sleep), plan.open)
        assertEquals(5, plan.total)
    }

    @Test
    fun aHabitIsNotMissingOnDaysBeforeItExisted() {
        val new = habit(6, "Stretch", since = "2026-12-25")
        assertTrue(TodayPlan.of(listOf(new), emptySet(), "2026-12-24").open.isEmpty())
        assertEquals(listOf(new), TodayPlan.of(listOf(new), emptySet(), "2026-12-25").open)
        // but one that was logged earlier, on another phone or by hand, still counts
        assertEquals(listOf(new), TodayPlan.of(listOf(new), setOf(6), "2026-12-24").done)
    }

    @Test
    fun theWeekShowsFullPartialAndFutureDays() {
        val logs = listOf(
            HabitLog(habitId = 2, date = monday), HabitLog(habitId = 5, date = monday), HabitLog(habitId = 5, date = "2026-12-22"),
            HabitLog(habitId = 99, date = "2026-12-22") // of a deleted habit
        )
        val week = TodayPlan.week(listOf(monday, "2026-12-22", "2026-12-23"), listOf(call, walk), logs, today = "2026-12-22")
        assertTrue(week[0].isFull)
        assertEquals(.5f, week[1].fraction)
        assertFalse(week[1].isFuture)
        assertTrue(week[2].isFuture)
        assertEquals(0, TodayPlan.week(listOf(monday), emptyList(), logs, monday)[0].total)
    }
}

package com.example

import com.example.data.Amount
import com.example.data.Days
import com.example.data.GoalUnit
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitLog
import com.example.data.HabitProgress
import com.example.data.LeaderboardEntry
import com.example.data.Mark
import com.example.data.MonthInsights
import com.example.data.OpenToday
import com.example.data.WeekInsights
import com.example.ui.screens.amountTexts
import com.example.ui.screens.dayNote
import com.example.ui.screens.deleteText
import com.example.ui.screens.easierGoal
import com.example.ui.screens.habitSummary
import com.example.ui.screens.nudgeText
import com.example.ui.screens.ordinal
import com.example.ui.screens.ranked
import com.example.ui.screens.reminderText
import com.example.ui.screens.renamed
import com.example.ui.screens.standing
import com.example.ui.screens.tip
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InsightsTest {

    private val sunday = "2026-12-27"
    private val locale = Locale.getDefault()

    @Before fun english() = Locale.setDefault(Locale.US)
    @After fun back() = Locale.setDefault(locale)

    private fun habit(id: Int, name: String = "Habit $id", since: String = "2026-11-01", frequency: String = "Daily") = Habit(
        id = id, name = name, category = "General", frequency = frequency, createdTimestamp = Days.parse(since).time
    )
    private fun log(id: Int, vararg dates: String) = dates.map { HabitLog(habitId = id, date = it) }
    private fun week(habits: List<Habit>, logs: List<HabitLog>, today: String = sunday, shown: String = today, progress: List<HabitProgress> = emptyList()) =
        WeekInsights.of(shown, habits, logs, progress, today)

    @Test
    fun weeksRunFromMondayToSunday() {
        assertEquals("2026-12-21", Days.week(sunday).first())
        assertEquals(sunday, Days.week("2026-12-21").last())
        assertEquals(31, Days.month(sunday).size)
        assertEquals("2026-11-01", Days.plusMonths("2026-12-31", -1))
    }

    @Test
    fun aDayIsDoneMissedOpenOrNothing() {
        val row = week(listOf(habit(1, since = "2026-12-23")), log(1, "2026-12-24"), today = "2026-12-26").habits.single()
        assertEquals(listOf(Mark.NONE, Mark.NONE, Mark.MISSED, Mark.DONE, Mark.MISSED, Mark.OPEN, Mark.NONE), row.marks)
        assertEquals(4, row.possible)
    }

    @Test
    fun aWeeklyHabitMissesNoDay() {
        val row = week(listOf(habit(1, frequency = "Weekly")), log(1, "2026-12-24")).habits.single()
        assertEquals(0, row.missed)
        assertEquals(1, row.possible)
    }

    @Test
    fun aRunningWeekIsComparedWithTheSameDaysBefore() {
        // Wednesday: Thursday of last week must not count against this week
        val logs = log(1, "2026-12-14", "2026-12-17", "2026-12-18", "2026-12-21", "2026-12-22")
        val week = week(listOf(habit(1)), logs, today = "2026-12-23")
        assertEquals(1, week.before)
        assertEquals("A stronger week" to "2 of 3 done, 1 more than last week by now.", week.headline())
    }

    @Test
    fun theBestWeekIsNamed() {
        val logs = log(1, "2026-12-14", "2026-12-21", "2026-12-22", "2026-12-23")
        assertEquals("Your best week yet" to "3 of 7 done, 2 more than ever before.", week(listOf(habit(1)), logs).headline())
    }

    @Test
    fun theFirstDaysAreNotJudged() {
        val fresh = listOf(habit(1, since = sunday))
        assertEquals("Day one is in the books", week(fresh, log(1, sunday)).headline().first)
        assertEquals("A fresh start", week(fresh, emptyList()).headline().first)
        assertTrue(week(fresh, emptyList()).isFirstWeek)
    }

    @Test
    fun adviceNeedsOneHabitThatStandsOut() {
        val all = Days.week(sunday).toTypedArray()
        assertEquals(2, week(listOf(habit(1), habit(2)), log(1, *all) + log(2, *all.take(4).toTypedArray())).slipping?.habit?.id)
        assertNull(week(listOf(habit(1), habit(2)), emptyList()).slipping)
    }

    @Test
    fun aDaySaysWhatWasMissed() {
        val week = week(listOf(habit(1, "Run"), habit(2, "Read")), log(1, "2026-12-21", "2026-12-22") + log(2, "2026-12-21"))
        assertEquals("A full day", dayNote(week, 0))
        assertEquals("Missed Read", dayNote(week, 1))
        assertEquals("Missed Run and Read", dayNote(week, 2))
        assertEquals("2 still open", dayNote(week, 6))
    }

    @Test
    fun amountsAddUpAndATickCountsAsTheWholeGoal() {
        val water = habit(1, "Drink water")
        val progress = listOf(HabitProgress(1, "2026-12-22", 2))
        assertEquals(listOf(Amount(HabitActivity.WATER, GoalUnit.GLASS, 7)), week(listOf(water), log(1, "2026-12-21"), progress = progress).amounts)
        assertEquals("7" to "glasses of water", amountTexts(Amount(HabitActivity.WATER, GoalUnit.GLASS, 7)))
        assertEquals("2.5" to "kilometres", amountTexts(Amount(HabitActivity.RUNNING, GoalUnit.METER, 2_500)))
        assertEquals("3.5" to "hours studied", amountTexts(Amount(HabitActivity.STUDY, GoalUnit.SECOND, 12_600)))
    }

    @Test
    fun anEasierGoalIsAboutHalf() {
        assertEquals(1_000, easierGoal(HabitGoal.of(habit(1, "Run 2 km"))!!)?.amount)
        assertEquals(10, easierGoal(HabitGoal.of(habit(1, "Read 20 pages"))!!)?.amount)
        assertNull(easierGoal(HabitGoal.of(habit(1, "Drink 1 glass of water"))!!))
    }

    @Test
    fun theMonthStartsOnItsWeekday() {
        val month = MonthInsights.of(sunday, listOf(habit(1)), log(1, "2026-12-01", "2026-12-08", "2026-12-09"), sunday)
        assertNull(month.weeks.first()[0]) // 1 December 2026 is a Tuesday
        assertEquals("2026-12-01", month.weeks.first()[1]?.date)
        assertEquals(27, month.countedDays)
        assertEquals(3, month.done)
        assertEquals(1, month.strongest)
        assertNull(month.hardest) // five weekdays are equally empty
    }

    @Test
    fun theBoardSaysWhoIsNext() {
        fun entry(id: String, score: Int, streak: Int = 0) = LeaderboardEntry(userId = id, displayName = "$id ", score = score, currentStreak = streak)
        val entries = listOf(entry("A", 1320, 2), entry("B", 300, 9), entry("C", 299, 2))
        assertEquals("1,020 points ahead of B", standing(entries, "A"))
        assertEquals("1 point behind B", standing(entries, "C"))
        assertEquals("You’re the first one here", standing(entries.take(1), "A"))
        assertEquals(listOf("B", "A", "C"), ranked(entries, byStreak = true).map { it.userId })
        assertEquals("7 days behind B", standing(ranked(entries, true), "A", byStreak = true))
        assertEquals("Finish today’s 2 habits for 40 points and you pass.", tip(entries, "C", OpenToday(2, 40), false))
        assertEquals("Finish today’s habit for 1 point.", tip(entries, "C", OpenToday(1, 1), false))
        assertEquals("Everything is done for today.", tip(entries, "C", OpenToday(0, 0), false))
        assertEquals(listOf("1st", "2nd", "3rd", "11th", "21st", "112th"), listOf(1, 2, 3, 11, 21, 112).map(::ordinal))
    }

    @Test
    fun finishingTodayGivesMoreThanTheBasePoints() = runBlocking {
        val open = OpenToday.of(listOf(habit(1, since = sunday)), emptyList(), emptyList(), sunday)
        assertEquals(OpenToday(1, 87), open) // (10 + 23 for the streak + 25 for the perfect day) x 1.5
        assertEquals(OpenToday(0, 0), OpenToday.of(listOf(habit(1)), log(1, sunday), emptyList(), sunday))
    }

    @Test
    fun namesTellTheActivityAndTheCategory() {
        assertEquals(HabitActivity.WATER, HabitActivity.of(habit(1, "Drink 8 glasses")))
        assertEquals(HabitActivity.OTHER, HabitActivity.of(habit(1, "Drink 1 glass of wine")))
        assertEquals("Fitness", HabitActivity.categoryFor("Gym 4 sets"))
        assertEquals("General", HabitActivity.categoryFor("Call a friend"))
    }

    @Test
    fun aNewNameForgetsAGoalOfAnotherKind() {
        val read = habit(1, "Read").copy(goalAmount = 35)
        assertEquals(35, renamed(read, "Read a book").goalAmount)
        assertEquals(0, renamed(read, "Run").goalAmount)
        assertEquals(HabitGoal.PLAIN, renamed(read.copy(goalAmount = HabitGoal.PLAIN), "Run").goalAmount)
    }

    @Test
    fun habitsAreSummedUpInAFewWords() {
        fun plain(text: String) = text.replace('\u202f', ' ') // some Java versions put a narrow space before AM
        assertEquals("8:00 AM, 6:30 PM", plain(reminderText("18:30, 08:00")))
        assertEquals("", reminderText(null))
        assertEquals("You get a nudge every day at 8:00 AM.", plain(nudgeText("08:00")))
        assertEquals("You get a nudge every day at 8:00 AM, 1:00 PM and 6:30 PM.", plain(nudgeText("13:00,18:30,08:00")))
        assertEquals("5 glasses, 8:00 AM", plain(habitSummary(habit(1, "Drink water").copy(reminderTime = "08:00", isNotificationEnabled = true))))
        assertEquals("Every day, no reminder", habitSummary(habit(1, "Call Grandma")))
        assertEquals("Once a week, no reminder", habitSummary(habit(1, "Call Grandma", frequency = "Weekly")))
        assertTrue(deleteText(1).startsWith("Its 1 day of history"))
        assertTrue(deleteText(0).startsWith("It has no history"))
    }
}

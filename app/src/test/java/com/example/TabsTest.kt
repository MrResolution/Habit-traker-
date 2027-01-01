package com.example

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.test.core.app.ApplicationProvider
import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.LeaderboardEntry
import com.example.data.ScoringEngine
import com.example.data.StreakMilestone
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.OpenToday
import com.example.ui.screens.EditHabitPage
import com.example.ui.screens.HabitInsightsPage
import com.example.ui.screens.ImmutableListWrapper
import com.example.ui.screens.InsightsTab
import com.example.ui.screens.LeaderboardSignIn
import com.example.ui.screens.LeaderboardTab
import com.example.ui.screens.NewHabitPage
import com.example.ui.screens.PointsPage
import com.example.ui.screens.SettingsTab
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.text.SimpleDateFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Insights, Board, Settings and the pages behind them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34, 37], application = Application::class, qualifiers = "w400dp-h850dp-xhdpi")
class TabsTest {

    @get:Rule
    val rule = createComposeRule()

    private val today = "2026-12-27"
    private val preferences = ThemePreferences.getInstance(ApplicationProvider.getApplicationContext())

    private val habits = listOf(
        habit(1, "Drink water", "Health", 4, "08:00,18:30"), habit(2, "Read 20 pages", "Learning", 9),
        habit(3, "Morning run", "Fitness", 2), habit(4, "Call Grandma", "Health", 1)
    )
    private val logs = (0..20).flatMap { back ->
        habits.filter { (back + it.id) % 4 != 0 || back % 5 == 0 }.map { HabitLog(habitId = it.id, date = dayBefore(back)) }
    }
    private val milestones = listOf(
        StreakMilestone("starter_3", "Consistent Starter", "", 3, true, "2026-12-20"), StreakMilestone("warrior_7", "7-Day Warrior", "", 7, true, "2026-12-24"),
        StreakMilestone("champion_14", "Habit Champion", "", 14), StreakMilestone("legend_30", "Golden Legend", "", 30)
    )
    private val people = listOf("Asha" to 640, "Ben" to 512, "A very long name that never ends" to 498, "Fox" to 312, "Dina" to 1)
        .map { (name, score) ->
            LeaderboardEntry(
                userId = name, displayName = name, score = score, currentStreak = score / 100, totalCompletions = score / 12,
                basePoints = 200, streakSynergyPoints = 48, perfectDayBonus = 25, milestoneBonus = 50, consistencyMultiplier = 1.25
            )
        }

    @Before
    fun setUp() {
        preferences.setSoundEnabled(true)
        preferences.setCelebrationEnabled(true)
        preferences.setThemeMode(ThemeMode.AUTO)
    }

    private fun habit(id: Int, name: String, category: String, best: Int, reminder: String? = null) = Habit(
        id = id, name = name, category = category, streak = best, bestStreak = best, reminderTime = reminder, isNotificationEnabled = reminder != null,
        createdTimestamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse("2026-11-01")!!.time
    )

    private fun dayBefore(days: Int): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val calendar = java.util.Calendar.getInstance().apply { time = format.parse(today)!!; add(java.util.Calendar.DAY_OF_YEAR, -days) }
        return format.format(calendar.time)
    }

    private fun show(isDark: Boolean = false, content: @Composable () -> Unit) = rule.setContent {
        MyApplicationTheme(darkTheme = isDark) { Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() } }
    }

    private fun picture(name: String) = rule.onRoot().captureRoboImage("build/outputs/roborazzi/tabs_$name.png")

    private var opened: Habit? = null
    private var newGoal: Pair<Int, Int>? = null

    private fun insights(habits: List<Habit> = this.habits, logs: List<HabitLog> = this.logs, milestones: List<StreakMilestone> = this.milestones) = @Composable {
        InsightsTab(
            ImmutableListWrapper(habits), ImmutableListWrapper(logs), ImmutableListWrapper(emptyList()), ImmutableListWrapper(milestones),
            dayStreak = 5, onOpenHabit = { opened = it }, onSetGoal = { habit, goal -> newGoal = habit.id to goal }, today = today
        )
    }

    @Test
    fun insights_week() {
        // The run slips: only on two days of this week
        show(content = insights(logs = logs.filter { it.habitId != 3 || it.date in listOf(dayBefore(6), dayBefore(4)) }))
        rule.onNodeWithTag("insights_panel").assertIsDisplayed()
        rule.onNodeWithTag("insights_day_2").performClick()
        rule.onNodeWithTag("insights_day_note").assertExists()
        picture("insights_week_1")
        rule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("easier_goal"))
        rule.onNodeWithTag("easier_goal").performClick()
        assertEquals(3 to 1_000, newGoal)
        picture("insights_week_2")
        rule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("milestone_path"))
        picture("insights_week_3")
    }

    @Test
    fun insights_month() {
        show(content = insights())
        rule.onNodeWithTag("insights_span_1").performClick()
        rule.onNodeWithTag("insights_dates").assertTextEquals("December 2026")
        picture("insights_month_1")
        rule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("milestone_path"))
        picture("insights_month_2")
        rule.onNodeWithTag("month_habit_1", useUnmergedTree = true).performClick()
        assertEquals(1, opened?.id)
        rule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("insights_later"))
        rule.onNodeWithTag("insights_later").assertIsNotEnabled()
        rule.onNodeWithTag("insights_earlier").performClick()
        rule.onNodeWithTag("insights_dates").assertTextEquals("November 2026")
    }

    @Test
    fun insights_inTheDark() {
        show(isDark = true, content = insights())
        picture("insights_dark")
    }

    @Test
    fun insights_onTheFirstDay() {
        val first = habits[3].copy(createdTimestamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(today)!!.time)
        show(content = insights(listOf(first), listOf(HabitLog(habitId = 4, date = today)), milestones.map { it.copy(isAchieved = false) }))
        rule.onNodeWithText("Day one is in the books").assertIsDisplayed()
        rule.onNodeWithTag("insights_span_1").assertDoesNotExist()
        picture("insights_first_day")
    }

    @Test
    fun insights_withoutHabits() {
        show(content = insights(emptyList(), emptyList()))
        rule.onNodeWithTag("insights_panel").assertIsDisplayed()
        rule.onNodeWithTag("insights_span_1").assertDoesNotExist()
    }

    @Test
    fun oneHabit() {
        var edits = 0
        show { HabitInsightsPage(habits[0], logs, emptyList(), today, onEdit = { edits++ }, onBack = {}) }
        rule.onNodeWithText("Glasses a day").assertExists()
        rule.onNodeWithTag("habit_goal_row").performScrollTo().performClick()
        assertEquals(1, edits)
        picture("one_habit")
    }

    private fun board(user: String?, entries: List<LeaderboardEntry> = people, isJoined: Boolean = true, onJoin: () -> Unit = {}, onPoints: () -> Unit = {}) =
        @Composable {
            LeaderboardTab(
                ImmutableListWrapper(entries), currentUserId = user, isJoined = isJoined, userName = "Fox", score = 312, dayStreak = 5,
                openToday = OpenToday(2, 200), onJoin = onJoin, onOpenPoints = onPoints
            )
        }

    @Test
    fun board_showsWhereTheUserStands() {
        var opens = 0
        show(content = board("Fox", onPoints = { opens++ }))
        rule.onNodeWithText("186 points behind A very long name that never ends").assertIsDisplayed()
        rule.onNodeWithText("Finish today’s 2 habits for 200 points and you pass.").assertIsDisplayed()
        picture("board")
        rule.onNodeWithTag("leaderboard_by_1").performClick()
        rule.onNodeWithText("1 day behind A very long name that never ends").assertIsDisplayed()
        rule.onNodeWithTag("leaderboard_list").performScrollToNode(hasTestTag("open_points"))
        rule.onNodeWithTag("open_points").performClick()
        assertEquals(1, opens)
    }

    @Test
    fun board_inTheDark_onThePodium() {
        show(isDark = true, content = board("Ben"))
        rule.onNodeWithText("128 points behind Asha").assertIsDisplayed()
        picture("board_dark")
    }

    @Test
    fun board_beforeJoining() {
        var joins = 0
        show(content = board("Zoe", isJoined = false, onJoin = { joins++ }))
        rule.onNodeWithText("You would be 4th").assertIsDisplayed()
        rule.onNodeWithTag("join_board").performClick()
        assertEquals(1, joins)
        picture("board_not_joined")
    }

    @Test
    fun board_forTheFirstOne() {
        show(content = board("Asha", people.take(1)))
        rule.onNodeWithText("You’re the first one here").assertIsDisplayed()
        rule.onNodeWithTag("leaderboard_by_1").assertDoesNotExist()
        picture("board_first")
    }

    @Test
    fun board_asksGuestsForAnAccount() {
        var clicks = 0
        show { LeaderboardSignIn { clicks++ } }
        rule.onNodeWithTag("leaderboard_sign_in").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun points_addUp() {
        val score = ScoringEngine.calculateScore(habits, logs, milestones, today)
        show { PointsPage(score, habits, logs.size, milestones, OpenToday(3, 110), onBack = {}) }
        rule.onNodeWithText("Finish today’s 3 habits and you gain 110 points.").assertExists()
        picture("points")
    }

    @Test
    fun settings_switchesAndPages() {
        var joined: Boolean? = null
        var adds = 0
        show {
            SettingsTab(
                ImmutableListWrapper(habits), preferences, "Maya", onOpenProfile = {}, onOpenHabit = { opened = it }, onAddHabit = { adds++ },
                onPrivacyPolicy = {}, isOnLeaderboard = false, onLeaderboardChoice = { joined = it }
            )
        }
        picture("settings_1")
        rule.onNodeWithTag("edit_habit_2").performClick()
        assertEquals(2, opened?.id)
        rule.onNodeWithTag("settings_add_habit").performClick()
        assertEquals(1, adds)
        rule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("theme_2"))
        rule.onNodeWithTag("theme_2").assertIsSelected()
        rule.onNodeWithTag("theme_1").performClick().assertIsSelected()
        assertEquals(ThemeMode.DARK, preferences.themeMode.value)
        rule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("leaderboard_toggle_switch"))
        rule.onNodeWithTag("sfx_toggle_switch").assertIsOn().performClick().assertIsOff()
        rule.onNodeWithTag("celebration_toggle_switch").assertIsOn().performClick().assertIsOff()
        rule.onNodeWithTag("leaderboard_toggle_switch").assertIsOff().performClick()
        assertEquals(true, joined)
        picture("settings_2")
    }

    @Test
    fun settings_inTheDark_asAGuest() {
        var signIns = 0
        show(isDark = true) {
            SettingsTab(ImmutableListWrapper(habits), preferences, "", {}, {}, {}, {}, onSignIn = { signIns++ })
        }
        rule.onNodeWithTag("settings_sign_in").performClick()
        assertEquals(1, signIns)
        rule.onNodeWithTag("leaderboard_toggle_switch").assertDoesNotExist()
        picture("settings_dark")
    }

    @Test
    fun editHabit_changesNothingBeforeSaving() {
        val saved = mutableListOf<Habit>()
        var deletes = 0
        show { EditHabitPage(habits[0], 11, onSave = { saved += it }, onDelete = { deletes++ }, onBack = {}) }
        rule.onNodeWithTag("save_habit").assertIsNotEnabled()
        picture("edit_habit")
        rule.onNodeWithTag("edit_habit_name").performTextReplacement("Water at work")
        rule.onNodeWithTag("goal_more").performClick()
        rule.onNodeWithTag("frequency_1").performClick()
        rule.onNodeWithTag("time_08:00").performScrollTo().performClick()
        rule.onNodeWithTag("category_Fitness").performScrollTo().performClick()
        assertEquals(emptyList<Habit>(), saved)
        rule.onNodeWithTag("save_habit").performClick()
        assertEquals(
            listOf(habits[0].copy(name = "Water at work", goalAmount = 6, frequency = "Weekly", reminderTime = "18:30", category = "Fitness")), saved
        )
        rule.onNodeWithTag("delete_habit").performScrollTo().performClick()
        assertEquals(0, deletes)
        rule.onNodeWithTag("confirm_delete").performClick()
        assertEquals(1, deletes)
    }

    @Test
    fun newHabit_becomesACard() {
        val added = mutableListOf<Habit>()
        var done = 0
        show { NewHabitPage(onAdd = { added += it }, onDone = { done++ }, onClose = {}) }
        rule.onNodeWithTag("add_this_habit").assertDoesNotExist()
        picture("new_habit_1")
        rule.onNodeWithTag("new_habit_name").performTextInput("Run 3 km")
        rule.onNodeWithTag("card_preview").assertIsDisplayed()
        rule.onNodeWithTag("goal_more").performScrollTo().performClick()
        rule.onNodeWithTag("time_08:00").performScrollTo().performClick()
        picture("new_habit_2")
        rule.onNodeWithTag("add_this_habit").performClick()
        val habit = added.single()
        assertEquals(listOf("Run 3 km", "Fitness", "Daily", "08:00"), listOf(habit.name, habit.category, habit.frequency, habit.reminderTime))
        assertEquals(3_500, habit.goalAmount)
        picture("new_habit_3")
        rule.onNodeWithTag("back_to_today").performClick()
        assertEquals(1, done)
    }

    @Test
    fun newHabit_fromAnIdea_canBePlain() {
        val added = mutableListOf<Habit>()
        show(isDark = true) { NewHabitPage(onAdd = { added += it }, onDone = {}, onClose = {}) }
        rule.onNodeWithTag("idea_Call a friend").performScrollTo().performClick()
        rule.onNodeWithTag("interactive_switch").assertDoesNotExist()
        picture("new_habit_plain")
        rule.onNodeWithTag("add_this_habit").performClick()
        assertEquals("General", added.single().category)
        assertEquals(false, added.single().isNotificationEnabled)
    }
}

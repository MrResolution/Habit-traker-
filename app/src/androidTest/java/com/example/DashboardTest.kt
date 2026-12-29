package com.example

import android.app.Application
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.AppDatabase
import com.example.data.Habit
import com.example.data.HabitGoal
import com.example.data.HabitLog
import com.example.data.ThemePreferences
import com.example.ui.HabitViewModel
import com.example.ui.screens.MainDashboard
import com.example.ui.theme.MyApplicationTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before

/**
 * The real dashboard on a real device. Skipped on a device that already has habits.
 *
 * It looks at the screen the way an accessibility service does, not through a Compose test rule: the rule runs
 * animations on a virtual clock, which drifts away from the videos and the timers.
 */
@OptIn(ExperimentalComposeUiApi::class)
abstract class DashboardTest {

    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val context = instrumentation.targetContext
    protected val dao = AppDatabase.getDatabase(context).habitDao()
    protected val preferences = ThemePreferences.getInstance(context)
    protected var scenario: ActivityScenario<ComponentActivity>? = null
    private var isOwnData = false

    @Before
    fun setUp() {
        assumeTrue("This device has habits of its own", runBlocking { dao.getAllHabitsList().isEmpty() })
        isOwnData = true
        preferences.setCelebrationEnabled(true)
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation
                .grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        if (!isOwnData) return
        preferences.setCelebrationEnabled(true)
        runBlocking {
            dao.clearAllProgress()
            dao.clearAllLogs()
            dao.clearAllHabits()
        }
    }

    protected fun day(offset: Int): String {
        val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    /** [goal] is [Habit.goalAmount]: 0 gives the habit its interactive card. */
    protected fun add(id: Int, name: String, streak: Int = 0, goal: Int = HabitGoal.PLAIN) = runBlocking {
        dao.insertHabit(Habit(id = id, name = name, category = "Health", createdTimestamp = id.toLong(), goalAmount = goal))
        dao.insertLogs((1..streak).map { HabitLog(habitId = id, date = day(-it)) })
    }

    protected fun showDashboard(darkTheme: Boolean = false, firstCard: Int = 1) {
        scenario = ActivityScenario.launch(ComponentActivity::class.java).onActivity { activity ->
            val viewModel = HabitViewModel(context.applicationContext as Application)
            activity.setContent {
                MyApplicationTheme(darkTheme = darkTheme) {
                    Box(Modifier.semantics { testTagsAsResourceId = true }) {
                        MainDashboard(viewModel = viewModel, userName = "Fox", themePreferences = preferences)
                    }
                }
            }
        }
        waitFor("the first card", timeout = 30_000) { byTag("habit_card_$firstCard") }
    }

    protected fun find(matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        fun search(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (matches(node)) return node
            for (i in 0 until node.childCount) search(node.getChild(i))?.let { return it }
            return null
        }
        // What is on screen now, not what was there when this node was last read
        if (Build.VERSION.SDK_INT >= 34) instrumentation.uiAutomation.clearCache()
        return search(instrumentation.uiAutomation.rootInActiveWindow)
    }

    protected fun byTag(tag: String) = find { it.viewIdResourceName == tag }
    protected fun byText(text: String) = find { it.text?.toString() == text }

    protected fun waitFor(what: String, timeout: Long = 10_000, node: () -> AccessibilityNodeInfo?): AccessibilityNodeInfo {
        val end = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < end) {
            node()?.let { return it }
            SystemClock.sleep(50)
        }
        throw AssertionError("Waited $timeout ms for $what")
    }

    protected fun waitUntilGone(tag: String, timeout: Long): Long {
        val start = SystemClock.uptimeMillis()
        while (byTag(tag) != null) {
            if (SystemClock.uptimeMillis() - start > timeout) throw AssertionError("$tag still there after $timeout ms")
            SystemClock.sleep(50)
        }
        return SystemClock.uptimeMillis() - start
    }

    protected fun complete(id: Int) {
        val card = waitFor("card $id") { byTag("habit_card_$id") }
        assertTrue(card.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    /** Clicks the element with this text, or the parent that handles its clicks. */
    protected fun tap(text: String) {
        var node: AccessibilityNodeInfo? = waitFor(text) { byText(text) }
        while (node != null && !node.isClickable) node = node.parent
        assertTrue(node!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
}

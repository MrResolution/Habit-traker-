package com.example

import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.Habit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Adds a habit by typing it, changes it, and deletes it again. */
@RunWith(AndroidJUnit4::class)
class HabitPagesInstrumentedTest : DashboardTest() {

    private fun press(tag: String) = assertTrue(tag, waitFor(tag) { byTag(tag)?.takeIf { it.isEnabled } }.performAction(AccessibilityNodeInfo.ACTION_CLICK))

    private fun habits() = runBlocking { dao.getAllHabitsList() }

    private fun waitForHabits(what: String, matches: (List<Habit>) -> Boolean) {
        val end = SystemClock.uptimeMillis() + 10_000
        while (!matches(habits())) {
            if (SystemClock.uptimeMillis() > end) throw AssertionError("Waited for $what, but there is ${habits()}")
            SystemClock.sleep(100)
        }
    }

    @Test
    fun aHabitIsAddedChangedAndDeleted() {
        add(1, "Vitamins")
        showDashboard()

        press("add_habit_button")
        val text = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "Run 3 km") }
        assertTrue(waitFor("the name") { byTag("new_habit_name") }.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, text))
        press("add_this_habit")
        press("back_to_today")
        waitForHabits("the new habit") { it.size == 2 }
        val run = habits().single { it.id != 1 }
        assertEquals(listOf("Run 3 km", "Fitness", 0), listOf(run.name, run.category, run.goalAmount))

        tap("Settings")
        press("edit_habit_${run.id}")
        waitFor("the goal") { byText("3 km") }
        press("goal_more")
        press("save_habit")
        waitForHabits("the new goal") { list -> list.single { it.id == run.id }.goalAmount == 3_500 }
        waitUntilGone("edit_habit_page", timeout = 5_000)
        waitFor("the row") { byText("3.5 km, no reminder") }

        press("edit_habit_${run.id}")
        val delete = waitFor("the delete button") {
            byTag("delete_habit").also { if (it == null) find { node -> node.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) }
        }
        assertTrue(delete.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        waitFor("the question") { byText("Delete Run 3 km?") }
        assertEquals(2, habits().size)
        tap("Delete it")
        waitForHabits("the habit to be gone") { list -> list.map { it.id } == listOf(1) }
        waitFor("the settings") { byTag("edit_habit_1") }
    }
}

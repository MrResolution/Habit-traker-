package com.example

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Completes ordinary habits, with the real clips. */
@RunWith(AndroidJUnit4::class)
class FoxCelebrationInstrumentedTest : DashboardTest() {

    @Test
    fun finishingAHabit_playsItsFox_andReturnsToTheList() {
        add(1, "Drink water", streak = 6)
        add(2, "Call Grandma")
        showDashboard()

        complete(1)

        waitFor("the headline") { byText("Bottle empty!") }
        waitFor("the points") { byText("+10 pts") }
        waitFor("the new streak") { find { it.viewIdResourceName == "fox_celebration_streak" && it.text?.toString() == "7" } }
        val shownFor = waitUntilGone("fox_celebration", timeout = 12_000)
        assertTrue("The fox had no time to act: $shownFor ms", shownFor > 1_500)
        waitFor("the streak on the card") { byText("7d") }
    }

    @Test
    fun lastHabitOfTheDay_isAPerfectDay_andATapSkips() {
        add(1, "Call Grandma", streak = 2)
        showDashboard()

        complete(1)
        waitFor("the headline") { byText("Perfect day!") }

        byTag("fox_celebration")!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        waitUntilGone("fox_celebration", timeout = 1_500)
    }

    @Test
    fun turnedOff_nothingCoversTheList() {
        preferences.setCelebrationEnabled(false)
        add(1, "Drink water")
        showDashboard()

        complete(1)

        waitFor("the streak on the card") { byText("1d") }
        SystemClock.sleep(500)
        assertNull(byTag("fox_celebration"))
    }

    @Test
    fun theSettingsSwitch_turnsItOffAndOnAgain() {
        add(1, "Drink water")
        add(2, "Call Grandma")
        showDashboard(darkTheme = true)

        tap("Settings")
        waitFor("the settings") { byText("Look and sound") }
        SystemClock.sleep(700) // while the page slides in, nothing can be found and the search would scroll past the switch
        val switch = waitFor("the switch") {
            byTag("celebration_toggle_switch").also {
                if (it == null) find { node -> node.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            }
        }
        switch.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        waitFor("the switch to be off") { byTag("celebration_toggle_switch")?.takeIf { !it.isChecked } }
        assertFalse(preferences.isCelebrationEnabled.value)
        SystemClock.sleep(700)

        byTag("celebration_toggle_switch")!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        waitFor("the switch to be on") { byTag("celebration_toggle_switch")?.takeIf { it.isChecked } }

        tap("Today")
        complete(1)
        waitFor("the headline") { byText("Bottle empty!") }
        waitUntilGone("fox_celebration", timeout = 12_000)
    }

    @Test
    fun everyActivity_hasItsOwnFox() {
        val foxes = listOf(
            "Gym" to "Beast mode!", "Meditate" to "Mind cleared!", "Read 20 pages" to "Plot twist!",
            "Morning run" to "Runner’s high!", "Sleep 8 hours" to "Well rested!", "Study" to "Big brain!",
            "Call Grandma" to "Habit done!"
        )
        add(1, "Vitamins") // keeps the day unfinished
        showDashboard()

        foxes.forEachIndexed { index, (name, headline) ->
            add(index + 2, name, streak = index) // the newest habit is on top of the list
            complete(index + 2)
            waitFor(headline) { byText(headline) }
            val shownFor = waitUntilGone("fox_celebration", timeout = 12_000)
            assertTrue("$headline had no time to act: $shownFor ms", shownFor > 1_500)
        }
    }
}

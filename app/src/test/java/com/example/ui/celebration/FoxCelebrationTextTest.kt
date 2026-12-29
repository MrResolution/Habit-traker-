package com.example.ui.celebration

import com.example.data.HabitActivity
import com.example.ui.HabitCelebration
import org.junit.Assert.assertEquals
import org.junit.Test

class FoxCelebrationTextTest {

    private fun celebration(activity: HabitActivity, isPerfectDay: Boolean = false) =
        HabitCelebration(1, activity, 10, 6, 7, isWeekly = false, isPerfectDay = isPerfectDay)

    @Test
    fun headline_followsTheActivity() {
        assertEquals("Bottle empty!", headlineFor(celebration(HabitActivity.WATER)))
        assertEquals("Habit done!", headlineFor(celebration(HabitActivity.OTHER)))
    }

    @Test
    fun headline_forTheLastHabitOfTheDay() {
        assertEquals("Perfect day!", headlineFor(celebration(HabitActivity.OTHER, isPerfectDay = true)))
        assertEquals("Perfect day!", headlineFor(celebration(HabitActivity.WATER, isPerfectDay = true)))
    }

    @Test
    fun streakUnits() {
        assertEquals("day", streakUnit(1, isWeekly = false))
        assertEquals("days", streakUnit(7, isWeekly = false))
        assertEquals("week", streakUnit(1, isWeekly = true))
        assertEquals("weeks", streakUnit(0, isWeekly = true))
    }
}

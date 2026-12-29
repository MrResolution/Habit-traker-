package com.example

import com.example.data.GoalUnit
import com.example.data.HabitGoal
import com.example.data.StarterHabit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterHabitTest {

    /** The card must ask for exactly what the onboarding promised. */
    @Test
    fun everyStarterGetsTheCardAndGoalItShows() {
        val goals = StarterHabit.entries.associateWith { HabitGoal.of(it.toHabit())!! }
        assertEquals(GoalUnit.GLASS to 1, goals.getValue(StarterHabit.WATER).let { it.unit to it.amount })
        assertEquals(GoalUnit.PAGE to 5, goals.getValue(StarterHabit.READ).let { it.unit to it.amount })
        goals.forEach { (starter, goal) -> assertEquals(starter.amount, goal.total()) }
    }

    @Test
    fun reminderTimesAreValid() {
        StarterHabit.entries.flatMap { it.reminderTimes }.forEach { assertTrue(it, Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(it)) }
    }
}

package com.example

import com.example.data.GoalUnit
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitGoalTest {

    private fun goal(name: String, category: String = "Health", description: String = "", amount: Int = 0) =
        HabitGoal.of(Habit(name = name, category = category, description = description, goalAmount = amount))

    private fun check(name: String, activity: HabitActivity, unit: GoalUnit, amount: Int, category: String = "Health") =
        assertEquals(name, HabitGoal(activity, unit, amount), goal(name, category))

    @Test
    fun theNameSaysHowMuch() {
        check("Drink 8 glasses of water", HabitActivity.WATER, GoalUnit.GLASS, 8)
        check("Drink 2 litres of water", HabitActivity.WATER, GoalUnit.GLASS, 8)
        check("Drink 1.5L water", HabitActivity.WATER, GoalUnit.GLASS, 6)
        check("Read 20 pages", HabitActivity.READING, GoalUnit.PAGE, 20)
        check("Run 5k", HabitActivity.RUNNING, GoalUnit.METER, 5_000)
        check("Morning run 2,5 km", HabitActivity.RUNNING, GoalUnit.METER, 2_500)
        check("Walk 10,000 steps", HabitActivity.RUNNING, GoalUnit.STEP, 10_000)
        check("Gym 6 sets", HabitActivity.GYM, GoalUnit.SET, 6)
        check("Sleep 7.5 hours", HabitActivity.SLEEP, GoalUnit.SECOND, 27_000)
        check("Study 1 h 30 min", HabitActivity.STUDY, GoalUnit.SECOND, 5_400)
    }

    @Test
    fun aDurationMakesItATimer() {
        check("🏋️ 30 Min Workout", HabitActivity.GYM, GoalUnit.SECOND, 1_800, category = "Engineer")
        check("💻 1 Hour Coding Practice", HabitActivity.STUDY, GoalUnit.SECOND, 3_600, category = "Engineer")
        check("Read 30 minutes", HabitActivity.READING, GoalUnit.SECOND, 1_800)
        check("Run 25 min", HabitActivity.RUNNING, GoalUnit.SECOND, 1_500)
    }

    @Test
    fun withoutANumberItIsTheUsualAmount() {
        check("Drink water", HabitActivity.WATER, GoalUnit.GLASS, 5)
        check("Gym", HabitActivity.GYM, GoalUnit.SET, 4)
        check("Meditate", HabitActivity.MEDITATION, GoalUnit.SECOND, 600)
        check("Sleep early", HabitActivity.SLEEP, GoalUnit.SECOND, 28_800)
        assertEquals(12, goal("Read", description = "12 pages before bed")?.amount)
    }

    @Test
    fun otherHabitsKeepTheirTick() {
        assertNull(goal("Call Grandma"))
        assertNull(goal("Water the plants"))
        // the category alone is too rough a guess for a timer
        assertNull(goal("Inbox zero", category = "Productivity"))
        assertNull(goal("Stretch", category = "Fitness"))
        assertNull(goal("Drink water", amount = HabitGoal.PLAIN))
    }

    @Test
    fun theUsersOwnGoalWins() {
        assertEquals(9, goal("Drink 8 glasses of water", amount = 9)?.amount)
        assertEquals(12, goal("Drink water", amount = 99)?.amount)
    }

    @Test
    fun tapsReachTheGoal() {
        assertEquals(4, goal("Read 20 pages")!!.parts)
        assertEquals(5, goal("Read 22 pages")!!.parts)
        assertEquals(3, goal("Study 1 hour")!!.parts)
        assertEquals(1, goal("Study 25 minutes")!!.parts)
        assertEquals(4, goal("Run 2 km")!!.parts)
        assertEquals(4, goal("Walk 10000 steps")!!.parts)
    }

    @Test
    fun wording() {
        val run = goal("Run 2 km")!!
        assertEquals("2 km today", run.progress(0))
        assertEquals("0.5 of 2 km", run.progress(500))
        assertEquals("0.5 km", run.stepName())
        assertEquals("3 of 5 glasses", goal("Drink water")!!.progress(3))
        assertEquals("1 glass", goal("Drink water")!!.stepName())
        assertEquals("2,500 of 10,000 steps", goal("Walk 10000 steps")!!.progress(2_500))
        assertEquals("1 hour", HabitGoal.duration(3_600))
        assertEquals("7 h 40 min", HabitGoal.duration(27_600))
        assertEquals("9:24", HabitGoal.clock(564))
        assertEquals("0:04", HabitGoal.clock(4))
        assertEquals("1:05:00", HabitGoal.clock(3_900))
    }

    @Test
    fun choosingAGoalGoesInRoundSteps() {
        val pages = goal("Read 12 pages")!!
        assertEquals(15, pages.changedBy(1).amount)
        assertEquals(10, pages.changedBy(-1).amount)
        assertEquals(1, goal("Drink 1 glass water")!!.changedBy(-1).amount)
        assertEquals(12, goal("Drink 12 glasses water")!!.changedBy(1).amount)
        assertEquals(11 * 60, goal("Meditate")!!.changedBy(1).amount)
        assertEquals(20 * 60, goal("Meditate 15 minutes")!!.changedBy(1).amount)
    }
}

package com.example

import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitActivity.*
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitActivityTest {

    private fun check(expected: HabitActivity, name: String, category: String = "Health") =
        assertEquals("$name ($category)", expected, HabitActivity.of(Habit(name = name, category = category)))

    @Test
    fun onboardingHabits_getTheirFox() {
        // Onboarding stores the profession as the category, so only the name can tell
        check(WATER, "💧 Drink 8 Glasses of Water", "Engineer")
        check(GYM, "🏋️ 30 Min Workout", "Engineer")
        check(GYM, "🏋️ 30 Min Exercise", "Student")
        check(MEDITATION, "🧘 10 Min Meditation", "Student")
        check(MEDITATION, "🧘 15 Min Mindfulness", "Doctor")
        check(READING, "📖 Read 30 Minutes", "Other")
        check(RUNNING, "🏃 Morning Run", "Doctor")
        check(SLEEP, "😴 Sleep 7+ Hours", "Doctor")
        check(STUDY, "📖 2 Hours Focused Study", "Student")
        check(STUDY, "💻 1 Hour Coding Practice", "Engineer")
        check(OTHER, "📝 Write Daily Journal", "Other")
    }

    @Test
    fun customCategory_winsOverName() {
        check(READING, "Before sleep", "Reading")
        check(WATER, "Bottle", " water ")
    }

    @Test
    fun name_winsOverBuiltInCategory() {
        check(RUNNING, "Evening run", "Fitness")
        check(READING, "Read 20 pages", "Productivity")
    }

    @Test
    fun builtInCategory_isTheFallback() {
        check(GYM, "Leg day", "Fitness")
        check(MEDITATION, "Gratitude", "Mindfulness")
        check(STUDY, "Inbox zero", "Productivity")
        check(OTHER, "Vitamins", "Health")
        check(OTHER, "Call Grandma", "General")
    }

    @Test
    fun onlyWholeWordsCount() {
        check(OTHER, "Eat brunch")
        check(OTHER, "Bake bread")
        check(OTHER, "Reduce screentime")
    }

    @Test
    fun firstTellingWordWins() {
        check(READING, "Read before sleep")
        check(RUNNING, "Walk to work")
        check(MEDITATION, "Breathing exercise")
    }

    @Test
    fun tricksOfLanguage() {
        check(GYM, "Work out")
        check(GYM, "50 push-ups")
        check(OTHER, "Water the plants")
    }
}

package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.HabitRepository
import com.example.data.ScoringEngine
import com.example.widget.WidgetDataProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 37])
class HabitToggleTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: HabitRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = HabitRepository(db.habitDao(), db)
    }

    @After
    fun tearDown() = db.close()

    private fun day(offset: Int): String {
        val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    private suspend fun add(name: String, frequency: String = "Daily", vararg dates: String): Int {
        val id = repository.insertHabit(Habit(name = name, frequency = frequency)).toInt()
        dates.forEach { db.habitDao().insertLog(HabitLog(habitId = id, date = it)) }
        return id
    }

    @Test
    fun completing_extendsTheStreakAndSavesIt() = runBlocking {
        val id = add("Drink water", "Daily", day(-3), day(-2), day(-1))

        val toggle = repository.toggleHabitCompletion(id, day(0))!!

        assertTrue(toggle.isCompleted)
        assertEquals(3, toggle.previousStreak)
        assertEquals(4, toggle.habit.streak)
        val saved = db.habitDao().getHabitByIdSuspend(id)!!
        assertEquals(4, saved.streak)
        assertEquals(4, saved.bestStreak)
        assertEquals(day(0), saved.lastCompletedDate)
    }

    @Test
    fun aWidgetThatIsAlreadyShown_seesTheToggle() = runBlocking {
        val id = add("Drink water")
        var hasToggled = false

        val shown = withTimeout(10_000) {
            WidgetDataProvider.today(db.habitDao(), day(0)).onEach {
                if (!hasToggled) {
                    hasToggled = true
                    assertEquals(0, it.completedCount)
                    repository.toggleHabitCompletion(id, day(0))
                }
            }.first { it.completedCount == 1 }
        }

        assertTrue(shown.isHabitCompletedToday(id))
    }

    @Test
    fun fillingInAPastDay_countsTheStreakFromToday() = runBlocking {
        val id = add("Drink water", "Daily", day(-2), day(0))

        val toggle = repository.toggleHabitCompletion(id, day(-1))!!

        assertEquals(1, toggle.previousStreak)
        assertEquals(3, toggle.habit.streak)
    }

    @Test
    fun undoing_takesTheDayBack() = runBlocking {
        val id = add("Drink water", "Daily", day(-1))
        repository.toggleHabitCompletion(id, day(0))

        val toggle = repository.toggleHabitCompletion(id, day(0))!!

        assertFalse(toggle.isCompleted)
        assertFalse(toggle.isPerfectDay)
        assertEquals(1, db.habitDao().getHabitByIdSuspend(id)!!.streak)
    }

    @Test
    fun perfectDay_onlyWithTheLastHabit() = runBlocking {
        val first = add("Read")
        val second = add("Run")

        assertFalse(repository.toggleHabitCompletion(first, day(0))!!.isPerfectDay)
        assertTrue(repository.toggleHabitCompletion(second, day(0))!!.isPerfectDay)
    }

    @Test
    fun missingHabit_changesNothing() = runBlocking {
        assertNull(repository.toggleHabitCompletion(99, day(0)))
    }

    @Test
    fun points_matchTheScore() {
        assertEquals(10, ScoringEngine.pointsPerCompletion(Habit(frequency = "daily")))
        assertEquals(30, ScoringEngine.pointsPerCompletion(Habit(frequency = "Weekly")))
    }
}

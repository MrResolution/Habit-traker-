package com.example

import com.example.data.CloudBackup
import com.example.data.GuestData
import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.HabitProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestDataTest {

    private val backup = CloudBackup(
        habits = listOf(Habit(id = 1, name = "Read", bestStreak = 40), Habit(id = 7, name = "Gym")),
        logs = listOf(HabitLog(id = 1, habitId = 1, date = "2026-12-01"), HabitLog(id = 2, habitId = 7, date = "2026-12-27")),
        avatarConfig = "v1:h2"
    )

    /** The guest's first habit has the same id as one in the backup. */
    private val guest = GuestData(
        habits = listOf(Habit(id = 1, name = "Drink water")),
        logs = listOf(HabitLog(id = 1, habitId = 1, date = "2026-12-27")),
        progress = listOf(HabitProgress(habitId = 1, date = "2026-12-27", amount = 1))
    )

    @Test
    fun theAccountsHistoryStaysAndTheGuestsHabitIsAdded() {
        val merged = guest.mergedInto(backup)
        assertEquals(backup.habits, merged.habits.take(2))
        assertEquals(backup.logs, merged.logs.take(2))
        assertEquals("Drink water", merged.habits[2].name)
        assertEquals(8, merged.habits[2].id)
        assertEquals(HabitLog(id = 0, habitId = 8, date = "2026-12-27", timestamp = guest.logs[0].timestamp), merged.logs[2])
        assertEquals(8, merged.progress.single().habitId)
        assertEquals("v1:h2", merged.avatarConfig)
    }

    @Test
    fun aHabitTheAccountAlreadyHasOnlyGainsItsMissingDays() {
        val same = GuestData(
            habits = listOf(Habit(id = 3, name = " read ")),
            logs = listOf(HabitLog(habitId = 3, date = "2026-12-01"), HabitLog(habitId = 3, date = "2026-12-27"))
        )
        val merged = same.mergedInto(backup)
        assertEquals(backup.habits, merged.habits)
        assertEquals(listOf("2026-12-01", "2026-12-27"), merged.logs.filter { it.habitId == 1 }.map { it.date })
    }

    @Test
    fun mergingAgainAfterAnInterruptionChangesNothing() {
        val once = guest.mergedInto(backup)
        val again = GuestData(once.habits, once.logs, once.progress).mergedInto(once)
        assertEquals(once, again)
    }

    @Test
    fun anEmptyBackupTakesEverything() {
        val merged = guest.mergedInto(CloudBackup())
        assertEquals(1, merged.habits.size)
        assertTrue(merged.logs.all { log -> merged.habits.any { it.id == log.habitId } })
    }
}

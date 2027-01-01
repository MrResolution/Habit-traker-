package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.Habit
import com.example.data.HabitProgress
import com.example.data.HabitRepository
import com.example.data.SleepRating
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 37])
class HabitProgressTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: AppDatabase
    private lateinit var repository: HabitRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = HabitRepository(db.habitDao(), db)
    }

    @After
    fun tearDown() = db.close()

    private fun day(offset: Int): String {
        val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    private suspend fun add(name: String) = repository.insertHabit(Habit(name = name)).toInt()
    private suspend fun amount(id: Int, date: String = day(0)) = db.habitDao().getProgress(id, date)?.amount
    private suspend fun isDone(id: Int, date: String = day(0)) =
        db.habitDao().getLogsForHabitSuspend(id).any { it.date == date }

    @Test
    fun onlyTheLastGlassCompletesTheHabit() = runBlocking {
        val id = add("Drink water")
        repeat(4) { assertNull(repository.addProgress(id, day(0), 1, goal = 5)) }
        assertFalse(isDone(id))

        val toggle = repository.addProgress(id, day(0), 1, goal = 5)!!

        assertTrue(toggle.isCompleted)
        assertEquals(1, toggle.habit.streak)
        assertTrue(isDone(id))
    }

    @Test
    fun puttingOneBackOpensItAgain() = runBlocking {
        val id = add("Drink water")
        repository.addProgress(id, day(0), 5, goal = 5)

        val toggle = repository.addProgress(id, day(0), -1, goal = 5)!!

        assertFalse(toggle.isCompleted)
        assertEquals(4, amount(id))
        assertEquals(0, db.habitDao().getHabitByIdSuspend(id)!!.streak)
        repository.addProgress(id, day(0), -9, goal = 5)
        assertEquals(0, amount(id))
    }

    @Test
    fun aHabitDoneFromTheWidgetCountsAsFull() = runBlocking {
        val id = add("Drink water")
        repository.toggleHabitCompletion(id, day(0))

        repository.addProgress(id, day(0), -1, goal = 5)

        assertEquals(4, amount(id))
        assertFalse(isDone(id))
        // and undone from the widget it starts over
        repository.toggleHabitCompletion(id, day(0))
        repository.toggleHabitCompletion(id, day(0))
        assertNull(amount(id))
    }

    @Test
    fun aTimerKeepsItsTimeThroughAPause() = runBlocking {
        val id = add("Meditate")
        repository.startTimer(id, day(0), now = 1_000_000)
        repository.pauseTimer(id, day(0), now = 1_090_000)
        assertEquals(90, amount(id))

        val running = repository.startTimer(id, day(0), now = 2_000_000)!!

        assertEquals(100, running.amountAt(2_010_000))
        assertEquals(running, repository.startTimer(id, day(0), now = 2_005_000)) // a second start changes nothing
        assertEquals(1, repository.getRunningTimers().size)
    }

    @Test
    fun finishingStopsTheTimerAndCompletesOnce() = runBlocking {
        val id = add("Meditate")
        repository.startTimer(id, day(0))

        assertNotNull(repository.finish(id, day(0), 600))
        assertNull(repository.finish(id, day(0), 600))

        assertTrue(repository.getRunningTimers().isEmpty())
        assertTrue(isDone(id))
    }

    @Test
    fun aNightBelongsToTheMorningAfter() = runBlocking {
        val id = add("Sleep 8 hours")
        repository.startTimer(id, day(-1), now = 1_000)

        repository.wakeUp(id, day(0), now = 1_000 + 7 * 3_600_000L)

        assertEquals(7 * 3600, amount(id))
        assertFalse("It is rated first", isDone(id))
        assertTrue(repository.getRunningTimers().isEmpty())
        repository.saveNight(id, day(0), 7 * 3600, SleepRating.SHORT)
        assertEquals(SleepRating.SHORT, db.habitDao().getProgress(id, day(0))!!.rating)
        repository.finish(id, day(0), 7 * 3600, SleepRating.GOOD)
        assertTrue(isDone(id))
        assertFalse(isDone(id, day(-1)))
    }

    @Test
    fun goingToBedOnAFinishedDayKeepsItFinished() = runBlocking {
        val id = add("Sleep 8 hours")
        repository.finish(id, day(0), 28_800, SleepRating.GOOD)
        repository.startTimer(id, day(0), now = 1_000)

        repository.wakeUp(id, day(0), now = 60_000)

        assertTrue(isDone(id))
        assertEquals(28_800, amount(id))
    }

    @Test
    fun deletingAHabitTakesItsProgressAlong() = runBlocking {
        val id = add("Drink water")
        repository.addProgress(id, day(0), 2, goal = 5)

        repository.deleteHabit(db.habitDao().getHabitByIdSuspend(id)!!)

        assertNull(amount(id))
    }

    @Test
    fun aForgottenClockCannotOverflow() {
        assertEquals(86_400, HabitProgress(runningSince = 0).amountAt(Long.MAX_VALUE))
        assertEquals(5, HabitProgress(amount = 5, runningSince = 10_000).amountAt(0))
    }

    /** The tables exactly as version 5 of the app made them on people's phones. */
    @Test
    fun updatingTheAppKeepsEverything() = runBlocking {
        val name = "migration_test"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL("CREATE TABLE `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, `frequency` TEXT NOT NULL, `targetCount` INTEGER NOT NULL, `streak` INTEGER NOT NULL, `bestStreak` INTEGER NOT NULL, `createdTimestamp` INTEGER NOT NULL, `reminderTime` TEXT, `isNotificationEnabled` INTEGER NOT NULL, `lastCompletedDate` TEXT)")
            old.execSQL("CREATE TABLE `habit_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `date` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL)")
            old.execSQL("CREATE UNIQUE INDEX `index_habit_logs_habitId_date` ON `habit_logs` (`habitId`, `date`)")
            old.execSQL("CREATE INDEX `index_habit_logs_date` ON `habit_logs` (`date`)")
            otherTables().forEach(old::execSQL)
            old.execSQL("INSERT INTO habits VALUES (7, 'Drink water', '', 'Health', 'Daily', 1, 12, 30, 1, '08:00', 1, '2026-12-25')")
            old.execSQL("INSERT INTO habit_logs VALUES (1, 7, '2026-12-25', 1, 1), (2, 7, '2026-12-24', 1, 1)")
            old.version = 5
        }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_5_6).allowMainThreadQueries().build()
        try {
            val habit = migrated.habitDao().getAllHabitsList().single()
            assertEquals("Drink water", habit.name)
            assertEquals(12, habit.streak)
            assertEquals(30, habit.bestStreak)
            assertEquals(0, habit.goalAmount)
            assertEquals(2, migrated.habitDao().getAllLogsList().size)
            migrated.habitDao().saveProgress(HabitProgress(7, "2026-12-26", 3))
            assertEquals(3, migrated.habitDao().getProgress(7, "2026-12-26")!!.amount)
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }

    /** The tables this update does not touch, copied from what Room makes of them today. */
    private fun otherTables(): List<String> {
        val statements = mutableListOf<String>()
        db.openHelper.readableDatabase.query(
            "SELECT sql FROM sqlite_master WHERE sql IS NOT NULL AND tbl_name NOT IN " +
                "('habits', 'habit_logs', 'habit_progress', 'room_master_table', 'sqlite_sequence', 'android_metadata')"
        ).use { while (it.moveToNext()) statements += it.getString(0) }
        return statements
    }
}

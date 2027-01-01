package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Habit::class, HabitLog::class, HabitProgress::class, StreakMilestone::class, User::class], version = 6, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun streakMilestoneDao(): StreakMilestoneDao
    abstract fun userDao(): UserDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Adds a day's partial progress and a goal per habit. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN goalAmount INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS habit_progress (habitId INTEGER NOT NULL, date TEXT NOT NULL, " +
                        "amount INTEGER NOT NULL, runningSince INTEGER, rating INTEGER NOT NULL, PRIMARY KEY(habitId, date))"
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "habit_tracker_database"
                )
                .addMigrations(MIGRATION_5_6)
                // Only versions that were never published may be thrown away. Every later change needs a migration:
                // without one the app must fail in testing, not silently erase people's habits.
                .fallbackToDestructiveMigrationFrom(true, 1, 2, 3, 4)
                .build()
                .also { INSTANCE = it }
            }
        }
    }
}

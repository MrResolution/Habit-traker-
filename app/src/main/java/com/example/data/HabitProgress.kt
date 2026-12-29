package com.example.data

import androidx.room.Entity
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * How far a habit has got on one day: glasses, pages, metres, or seconds on its timer.
 * Whether the day counts as done is still decided by [HabitLog] alone.
 */
@IgnoreExtraProperties
@Entity(tableName = "habit_progress", primaryKeys = ["habitId", "date"])
data class HabitProgress(
    val habitId: Int = 0,
    val date: String = "", // "yyyy-MM-dd"
    val amount: Int = 0, // in the unit of the habit's HabitGoal
    val runningSince: Long? = null, // when the timer was last started, or null while it stands still
    val rating: Int = 0 // how the night was: 0 not asked yet, or one of SleepRating
) {
    /** The amount including the time that a running timer has added since it was started. */
    fun amountAt(now: Long): Int =
        amount + (runningSince?.let { ((now - it) / 1000).coerceIn(0L, MAX_SECONDS) } ?: 0L).toInt()

    private companion object {
        const val MAX_SECONDS = 24L * 60 * 60 // a forgotten timer, or a clock that was changed
    }
}

object SleepRating {
    const val SHORT = 1
    const val OK = 2
    const val GOOD = 3
}

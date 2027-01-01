package com.example.widget

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.Habit
import com.example.data.HabitDao
import com.example.data.HabitLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Lightweight data layer for widgets.
 * Reads directly from Room to avoid depending on the ViewModel lifecycle.
 */
object WidgetDataProvider {

    data class TodaySnapshot(
        val habits: List<Habit>,
        val todayLogs: List<HabitLog>,
        val todayStr: String
    ) {
        val completedCount: Int get() = todayLogs.distinctBy { it.habitId }.size
        val totalCount: Int get() = habits.size
        val progressFraction: Float
            get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount

        fun isHabitCompletedToday(habitId: Int): Boolean =
            todayLogs.any { it.habitId == habitId }
    }

    /**
     * Today, and again after every change. A widget has to collect this inside its content: for a while after it was
     * drawn, Glance answers an update by drawing the same content again, without running provideGlance.
     */
    fun today(context: Context): Flow<TodaySnapshot> = today(
        AppDatabase.getDatabase(context).habitDao(),
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
    )

    internal fun today(dao: HabitDao, todayStr: String): Flow<TodaySnapshot> =
        combine(dao.getAllHabits(), dao.getLogsForDate(todayStr)) { habits, logs -> TodaySnapshot(habits, logs, todayStr) }
}

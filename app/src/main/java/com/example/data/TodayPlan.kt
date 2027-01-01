package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One day of the week strip. */
data class DayProgress(val date: String, val done: Int, val total: Int, val isFuture: Boolean) {
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
    val isFull: Boolean get() = total > 0 && done >= total
}

/** The habits of one day in the order the Today screen shows them. */
data class TodayPlan(val open: List<Habit>, val done: List<Habit>) {
    val total: Int get() = open.size + done.size

    companion object {
        /**
         * Open habits come by the time of their first reminder, then the ones without a reminder in their own order.
         * Sleep without a reminder is last: it ends the day.
         *
         * @param completed ids of the habits that are done on [date]
         */
        fun of(habits: List<Habit>, completed: Set<Int>, date: String): TodayPlan {
            val (done, open) = habits.filter { it.existedOn(date) || it.id in completed }.partition { it.id in completed }
            return TodayPlan(open.sortedWith(compareBy(::part, ::firstReminder)), done) // the sort is stable
        }

        /** How far each of these days got. */
        fun week(dates: List<String>, habits: List<Habit>, logs: List<HabitLog>, today: String): List<DayProgress> {
            val ids = habits.mapTo(HashSet()) { it.id }
            val doneByDate = logs.filter { it.isCompleted && it.habitId in ids }
                .groupBy({ it.date }, { it.habitId }).mapValues { it.value.toSet() }
            return dates.map { date ->
                val done = doneByDate[date].orEmpty()
                DayProgress(date, done.size, habits.count { it.existedOn(date) || it.id in done }, isFuture = date > today)
            }
        }

        private fun Habit.existedOn(date: String) =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdTimestamp)) <= date

        private fun firstReminder(habit: Habit): String =
            if (habit.isNotificationEnabled) habit.reminderTime?.split(",")?.minOf { it.trim() }.orEmpty() else ""

        private fun part(habit: Habit): Int = when {
            firstReminder(habit).isNotEmpty() -> 0
            HabitActivity.of(habit) == HabitActivity.SLEEP -> 2
            else -> 1
        }
    }
}

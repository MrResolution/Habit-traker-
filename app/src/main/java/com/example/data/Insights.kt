package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Counting with dates as they are stored, "yyyy-MM-dd". */
object Days {
    private fun format() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun parse(date: String): Date = runCatching { format().parse(date) }.getOrNull() ?: Date()

    fun of(timestamp: Long): String = format().format(Date(timestamp))

    fun plus(date: String, days: Int): String = change(date) { add(Calendar.DAY_OF_YEAR, days) }

    fun plusMonths(date: String, months: Int): String = change(date) { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, months) }

    /** Monday to Sunday around [date]. */
    fun week(date: String): List<String> {
        val monday = change(date) { add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7)) }
        return List(7) { plus(monday, it) }
    }

    fun month(date: String): List<String> {
        val calendar = Calendar.getInstance().apply { time = parse(date) }
        return List(calendar.getActualMaximum(Calendar.DAY_OF_MONTH)) { date.take(8) + (it + 1).toString().padStart(2, '0') }
    }

    private fun change(date: String, how: Calendar.() -> Unit): String {
        val format = format()
        return format.format(Calendar.getInstance().apply { time = parse(date); how() }.time)
    }
}

/** OPEN is today, still to be done. NONE is a day that asks for nothing: before the habit was made, or still to come. */
enum class Mark { DONE, MISSED, OPEN, NONE }

/** One habit over some days. A weekly habit misses no single day. */
data class HabitMarks(val habit: Habit, val marks: List<Mark>) {
    private val isWeekly = habit.frequency.equals("Weekly", ignoreCase = true)
    val done: Int = marks.count { it == Mark.DONE }
    val missed: Int = marks.count { it == Mark.MISSED }
    val possible: Int = if (isWeekly) done else marks.count { it != Mark.NONE }

    companion object {
        fun of(habit: Habit, dates: List<String>, logs: List<HabitLog>, today: String): HabitMarks {
            val done = logs.filter { it.habitId == habit.id && it.isCompleted }.mapTo(HashSet()) { it.date }
            val since = Days.of(habit.createdTimestamp)
            val isWeekly = habit.frequency.equals("Weekly", ignoreCase = true)
            return HabitMarks(habit, dates.map { date ->
                when {
                    date in done -> Mark.DONE
                    isWeekly || date < since || date > today -> Mark.NONE
                    date == today -> Mark.OPEN
                    else -> Mark.MISSED
                }
            })
        }
    }
}

/** What came together of one kind: glasses, pages, metres, or seconds. */
data class Amount(val activity: HabitActivity, val unit: GoalUnit, val amount: Int)

data class WeekInsights(
    val dates: List<String>,
    val days: List<DayProgress>,
    val habits: List<HabitMarks>,
    /** Done in the week before, up to the same weekday if this week is not over. */
    val before: Int,
    val bestBefore: Int,
    val isCurrent: Boolean,
    /** Less than seven days since the first habit: too early for patterns. */
    val isFirstWeek: Boolean,
    val amounts: List<Amount>
) {
    val done: Int = habits.sumOf { it.done }
    val possible: Int = habits.sumOf { it.possible }

    /** The habit that slipped most, if one stands out. */
    val slipping: HabitMarks? = habits.filter { it.missed >= 2 }.sortedByDescending { it.missed }
        .let { list -> list.firstOrNull()?.takeIf { list.size == 1 || it.missed > list[1].missed } }

    fun headline(): Pair<String, String> {
        val count = "$done of $possible done"
        if (isFirstWeek) return when {
            done == 0 -> "A fresh start" to "Tick one habit and your week begins."
            days.count { it.done > 0 } == 1 -> "Day one is in the books" to "I’ll find your patterns once I know you for a week."
            else -> "$done done so far" to "I’ll find your patterns once I know you for a week."
        }
        if (done == 0) return if (isCurrent) "A fresh week" to "Tick one habit and it begins." else "A quiet week" to "Nothing was ticked here."
        val then = if (isCurrent) "than last week by now" else "than the week before"
        return when {
            done > bestBefore && bestBefore > 0 -> "Your best week yet" to "$count, ${done - bestBefore} more than ever before."
            before == 0 -> "Off to a good start" to "$count."
            done > before -> "A stronger week" to "$count, ${done - before} more $then."
            done == before -> "Steady as she goes" to "$count, the same as the week before."
            else -> "A slower week" to "$count, ${before - done} fewer $then."
        }
    }

    companion object {
        fun of(date: String, habits: List<Habit>, logs: List<HabitLog>, progress: List<HabitProgress>, today: String): WeekInsights {
            val dates = Days.week(date)
            val isCurrent = today in dates
            val ids = habits.mapTo(HashSet()) { it.id }
            val ticks = logs.filter { it.isCompleted && it.habitId in ids }.distinctBy { it.habitId to it.date }
            val passed = if (isCurrent) dates.indexOf(today) + 1 else 7
            val lastWeek = dates.take(passed).mapTo(HashSet()) { Days.plus(it, -7) }
            val mondays = HashMap<String, String>()
            val byWeek = ticks.filter { it.date < dates.first() }.groupingBy { log -> mondays.getOrPut(log.date) { Days.week(log.date).first() } }.eachCount()
            val first = habits.minOfOrNull { Days.of(it.createdTimestamp) } ?: today
            return WeekInsights(
                dates = dates,
                days = TodayPlan.week(dates, habits, logs, today),
                habits = habits.map { HabitMarks.of(it, dates, logs, today) }.filter { row -> row.marks.any { it != Mark.NONE } || row.habit.frequency.equals("Weekly", true) },
                before = ticks.count { it.date in lastWeek },
                bestBefore = byWeek.values.maxOrNull() ?: 0,
                isCurrent = isCurrent,
                isFirstWeek = isCurrent && Days.plus(first, 6) >= today,
                amounts = amounts(dates, habits, logs, progress)
            )
        }

        private fun amounts(dates: List<String>, habits: List<Habit>, logs: List<HabitLog>, progress: List<HabitProgress>): List<Amount> =
            habits.mapNotNull { habit ->
                val goal = HabitGoal.of(habit) ?: return@mapNotNull null
                Amount(goal.activity, goal.unit, dailyAmounts(habit, goal, dates, logs, progress).sum()).takeIf { it.amount > 0 }
            }.groupBy { it.activity to it.unit }.map { (_, same) -> same.first().copy(amount = same.sumOf { it.amount }) }
    }
}

/** How much of a habit was done on each of these days. A day that was only ticked off counts as its whole goal. */
fun dailyAmounts(habit: Habit, goal: HabitGoal, dates: List<String>, logs: List<HabitLog>, progress: List<HabitProgress>): List<Int> {
    val done = logs.filter { it.habitId == habit.id && it.isCompleted }.mapTo(HashSet()) { it.date }
    val amounts = progress.filter { it.habitId == habit.id }.associate { it.date to it.amount }
    return dates.map { date -> amounts[date]?.takeIf { it > 0 } ?: if (date in done) goal.amount else 0 }
}

data class MonthInsights(
    /** Monday to Sunday, with null outside of the month. */
    val weeks: List<List<DayProgress?>>,
    /** Every habit with the number of days it was done, the most first. */
    val habits: List<HabitMarks>,
    /** Habits done on an average Monday to Sunday, or null for a weekday without a counted day. */
    val weekdays: List<Double?>,
    val isCurrent: Boolean
) {
    private val days = weeks.flatten().filterNotNull()
    val done: Int = habits.sumOf { it.done }
    val possible: Int = habits.sumOf { it.possible }
    val perfectDays: Int = days.count { it.isFull }
    val countedDays: Int = days.count { !it.isFuture && it.total > 0 }

    /** Index of the best and the hardest weekday, once every weekday has come at least once and one stands out. */
    val strongest: Int? = weekdays.takeIf { null !in it }?.let { all -> all.indices.maxBy { all[it]!! }.takeIf { best -> all.count { it == all[best] } == 1 } }
    val hardest: Int? = weekdays.takeIf { null !in it }?.let { all -> all.indices.minBy { all[it]!! }.takeIf { worst -> all.count { it == all[worst] } == 1 } }

    /** Whole weeks that each beat the one before. */
    private val isImproving: Boolean = weeks.filter { week -> week.all { it != null && !it.isFuture && it.total > 0 } }
        .map { week -> week.sumOf { it!!.done } }.let { sums -> sums.size >= 2 && sums.zipWithNext().all { (a, b) -> b > a } }

    fun headline(): Pair<String, String> {
        val count = "$done of $possible done" + if (isCurrent) " so far this month." else " this month."
        return when {
            done == 0 -> (if (isCurrent) "A fresh month" else "A quiet month") to if (isCurrent) "Tick one habit and it begins." else "Nothing was ticked here."
            isImproving -> "Every week beat the last" to count
            perfectDays == 1 -> "1 perfect day" to count
            perfectDays > 1 -> "$perfectDays perfect days" to count
            else -> "Your month so far".takeIf { isCurrent }.orEmpty().ifEmpty { "How it went" } to count
        }
    }

    companion object {
        fun of(date: String, habits: List<Habit>, logs: List<HabitLog>, today: String): MonthInsights {
            val dates = Days.month(date)
            val days = TodayPlan.week(dates, habits, logs, today)
            val before = Days.week(dates.first()).indexOf(dates.first())
            val cells = List<DayProgress?>(before) { null } + days
            val weeks = (cells + List((7 - cells.size % 7) % 7) { null }).chunked(7)
            return MonthInsights(
                weeks = weeks,
                habits = habits.map { HabitMarks.of(it, dates, logs, today) }.sortedByDescending { it.done },
                weekdays = List(7) { weekday ->
                    weeks.mapNotNull { it[weekday] }.filter { !it.isFuture && it.total > 0 && it.date != today }.takeIf { it.isNotEmpty() }?.map { it.done }?.average()
                },
                isCurrent = today in dates
            )
        }
    }
}

/** What is still open today, and how many points finishing all of it would really add. */
data class OpenToday(val habits: Int, val points: Int) {
    companion object {
        suspend fun of(habits: List<Habit>, logs: List<HabitLog>, milestones: List<StreakMilestone>, today: String): OpenToday {
            val done = logs.filter { it.date == today }.mapTo(HashSet()) { it.habitId }
            val open = habits.filter { it.id !in done && !it.frequency.equals("Weekly", ignoreCase = true) }
            if (open.isEmpty()) return OpenToday(0, 0)
            val allLogs = logs + open.map { HabitLog(habitId = it.id, date = today) }
            val finished = habits.map { habit ->
                if (habit !in open) return@map habit
                val (streak, best) = HabitRepository.calculateStreaks(allLogs.filter { it.habitId == habit.id }, today, habit.frequency)
                habit.copy(streak = streak, bestStreak = maxOf(best, habit.bestStreak))
            }
            val gain = ScoringEngine.calculateScore(finished, allLogs, milestones, today).totalScore -
                ScoringEngine.calculateScore(habits, logs, milestones, today).totalScore
            return OpenToday(open.size, gain.coerceAtLeast(0))
        }
    }
}

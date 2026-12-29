package com.example.data

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class GoalUnit { GLASS, SET, PAGE, METER, STEP, SECOND }

/**
 * What a habit asks for on one day, and in which portions a tap adds to it.
 * Habits without a goal of this kind keep the ordinary card with a tick.
 */
data class HabitGoal(val activity: HabitActivity, val unit: GoalUnit, val amount: Int) {

    val isTimer: Boolean get() = unit == GoalUnit.SECOND

    /** What one tap adds. */
    val step: Int = when (unit) {
        GoalUnit.GLASS, GoalUnit.SET -> 1
        GoalUnit.PAGE -> if (amount < 10) 1 else if (amount < 60) 5 else 10
        GoalUnit.METER -> if (amount <= 5_000) 500 else 1_000
        GoalUnit.STEP -> (ceil(amount / 4.0 / 500) * 500).toInt().coerceAtLeast(500)
        GoalUnit.SECOND -> 60
    }

    /** In how many parts the card shows the goal: taps, or the blocks of a longer timer. */
    val parts: Int = when {
        !isTimer -> ceil(amount.toDouble() / step).toInt().coerceAtLeast(1)
        activity == HabitActivity.STUDY -> if (amount < 40 * 60) 1 else (amount / (20.0 * 60)).roundToInt().coerceIn(2, 3)
        activity == HabitActivity.SLEEP || activity == HabitActivity.MEDITATION -> 1
        else -> 4
    }

    /** "5 glasses", "2 km", "1 h 30 min" */
    fun total(): String = if (isTimer) duration(amount) else "${number(amount)} ${unitName(amount)}"

    /** "3 of 5 glasses" */
    fun progress(done: Int): String =
        if (done <= 0) "${total()} today" else "${number(done.coerceAtMost(amount))} of ${total()}"

    /** What the little button takes back: "1 glass", "0.5 km" */
    fun stepName(): String = "${number(step)} ${unitName(step)}"

    fun number(value: Int): String = when (unit) {
        GoalUnit.METER -> (value / 1000.0).let {
            if (value % 1000 == 0) "${value / 1000}" else String.format(Locale.US, "%.2f", it).trimEnd('0').trimEnd('.')
        }
        GoalUnit.STEP -> String.format(Locale.US, "%,d", value)
        else -> "$value"
    }

    private fun unitName(count: Int): String = when (unit) {
        GoalUnit.GLASS -> if (count == 1) "glass" else "glasses"
        GoalUnit.SET -> if (count == 1) "set" else "sets"
        GoalUnit.PAGE -> if (count == 1) "page" else "pages"
        GoalUnit.METER -> "km"
        GoalUnit.STEP -> "steps"
        GoalUnit.SECOND -> "seconds"
    }

    /** The next goal when someone taps plus or minus while choosing one. */
    fun changedBy(direction: Int): HabitGoal {
        val size = when (unit) {
            GoalUnit.GLASS, GoalUnit.SET -> 1
            GoalUnit.PAGE -> if (amount + direction < 10) 1 else 5
            GoalUnit.METER -> 500
            GoalUnit.STEP -> 1_000
            GoalUnit.SECOND -> when {
                activity == HabitActivity.SLEEP -> 30 * 60
                amount + direction < 15 * 60 -> 60
                else -> 5 * 60
            }
        }
        // from an odd value (12 pages) go to the next round one (15, 10)
        val next = if (direction > 0) (amount / size + 1) * size else ((amount + size - 1) / size - 1) * size
        return copy(amount = next.coerceIn(limits(unit)))
    }

    companion object {
        /** Stored in [Habit.goalAmount] when the user prefers the ordinary card. */
        const val PLAIN = -1

        private const val HOUR = 60 * 60

        private fun limits(unit: GoalUnit): IntRange = when (unit) {
            GoalUnit.GLASS -> 1..12
            GoalUnit.SET -> 1..10
            GoalUnit.PAGE -> 1..500
            GoalUnit.METER -> 500..100_000
            GoalUnit.STEP -> 1_000..50_000
            GoalUnit.SECOND -> 60..14 * HOUR
        }

        fun of(habit: Habit): HabitGoal? = if (habit.goalAmount == PLAIN) null else suggestedFor(habit)?.let {
            if (habit.goalAmount > 0) it.copy(amount = habit.goalAmount.coerceIn(limits(it.unit))) else it
        }

        /** The goal the habit's own words ask for ("Read 20 pages"), or a usual one. */
        fun suggestedFor(habit: Habit): HabitGoal? {
            // Only when the habit says so itself: its built-in category alone is too rough a guess to hand out a timer.
            val activity = HabitActivity.named(habit)?.takeIf { it != HabitActivity.OTHER } ?: return null
            val texts = listOf(habit.name, habit.description).map { it.lowercase() }
            fun <T : Any> find(read: (String) -> T?): T? = texts.firstNotNullOfOrNull(read)

            val seconds = find(::readDuration)
            if (activity == HabitActivity.SLEEP) return goal(activity, GoalUnit.SECOND, seconds ?: (8 * HOUR))
            val counted = when (activity) {
                HabitActivity.WATER -> find(::readGlasses)?.let { GoalUnit.GLASS to it }
                HabitActivity.GYM -> find { read(it, "sets?") }?.let { GoalUnit.SET to it.roundToInt() }
                HabitActivity.READING -> find { read(it, "pages?") }?.let { GoalUnit.PAGE to it.roundToInt() }
                HabitActivity.RUNNING -> find(::readDistance)
                else -> null
            }
            if (counted != null) return goal(activity, counted.first, counted.second)
            if (seconds != null && activity != HabitActivity.WATER) return goal(activity, GoalUnit.SECOND, seconds)
            return when (activity) {
                HabitActivity.WATER -> goal(activity, GoalUnit.GLASS, 5)
                HabitActivity.GYM -> goal(activity, GoalUnit.SET, 4)
                HabitActivity.READING -> goal(activity, GoalUnit.PAGE, 20)
                HabitActivity.RUNNING -> goal(activity, GoalUnit.METER, 2_000)
                HabitActivity.MEDITATION -> goal(activity, GoalUnit.SECOND, 10 * 60)
                else -> goal(activity, GoalUnit.SECOND, HOUR)
            }
        }

        private fun goal(activity: HabitActivity, unit: GoalUnit, amount: Int) =
            HabitGoal(activity, unit, amount.coerceIn(limits(unit)))

        private const val NUMBER = "(\\d{1,3}(?:[,.]\\d{3})+|\\d+(?:[.,]\\d+)?)"

        private fun parse(number: String): Double =
            if (Regex("\\d{1,3}([,.]\\d{3})+").matches(number)) number.replace(Regex("[,.]"), "").toDouble()
            else number.replace(',', '.').toDouble()

        /** The number in front of a word: "20 pages", "4-sets", "5k" */
        private fun read(text: String, word: String): Double? =
            Regex("$NUMBER[\\s-]*(?:$word)\\b").find(text)?.let { parse(it.groupValues[1]) }?.takeIf { it > 0 }

        private fun readDuration(text: String): Int? {
            val hours = read(text, "h|hrs?|hours?") ?: 0.0
            val minutes = read(text, "m|mins?|minutes?") ?: 0.0
            return (hours * HOUR + minutes * 60).roundToInt().takeIf { it > 0 }
        }

        private fun readGlasses(text: String): Int? =
            read(text, "glass|glasses|cups?|bottles?")?.roundToInt()
                ?: read(text, "l|litres?|liters?")?.let { (it * 4).roundToInt() } // a glass holds 250 ml

        private fun readDistance(text: String): Pair<GoalUnit, Int>? =
            read(text, "steps?")?.let { GoalUnit.STEP to it.roundToInt() }
                ?: read(text, "k|kms?|kilomet(?:er|re)s?")?.let { GoalUnit.METER to (it * 1000).roundToInt() }
                ?: read(text, "mi|miles?")?.let { GoalUnit.METER to (it * 1.609 * 2).roundToInt() * 500 }

        /** "45 min", "1 hour", "7 h 40 min" */
        fun duration(seconds: Int): String {
            val hours = seconds / HOUR
            val minutes = seconds % HOUR / 60
            return when {
                hours == 0 && minutes == 1 -> "1 minute"
                hours == 0 -> "$minutes minutes"
                minutes == 0 -> if (hours == 1) "1 hour" else "$hours hours"
                else -> "$hours h $minutes min"
            }
        }

        /** "9:24", "1:05:00" */
        fun clock(seconds: Int): String {
            val left = seconds.coerceAtLeast(0)
            val minutesAndSeconds = String.format(Locale.US, "%02d:%02d", left % HOUR / 60, left % 60)
            return if (left >= HOUR) "${left / HOUR}:$minutesAndSeconds" else minutesAndSeconds.removePrefix("0")
        }
    }
}

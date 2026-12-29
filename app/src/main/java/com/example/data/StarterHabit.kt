package com.example.data

/** The habits the onboarding offers: small enough to do on the spot. */
enum class StarterHabit(
    val habitName: String,
    /** How the first time is described: "1 glass". Also read by [HabitGoal] where [goalAmount] is 0. */
    val amount: String,
    private val category: String,
    private val goalAmount: Int,
    /** Reminder times to choose from, as in [Habit.reminderTime]. */
    val reminderTimes: List<String> = listOf("08:00", "12:30", "19:00")
) {
    WATER("Drink water", "1 glass", "Health", 1),
    READ("Read", "5 pages", "Productivity", 5),
    MOVE("Walk", "10 minutes", "Fitness", 0),
    MEDITATE("Meditate", "3 minutes", "Mindfulness", 3 * 60),
    SLEEP("Sleep", "8 hours", "Health", 0, listOf("21:00", "22:00", "23:00")),
    STUDY("Study", "25 minutes", "Productivity", 25 * 60);

    /** A night cannot be done on the spot. */
    val isForTonight: Boolean get() = this == SLEEP

    fun toHabit() = Habit(name = habitName, description = amount, category = category, goalAmount = goalAmount)
}

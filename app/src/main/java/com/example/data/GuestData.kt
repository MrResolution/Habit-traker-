package com.example.data

/**
 * What someone did before they had an account. It must never replace the backup of the account
 * they sign in to, so it is added to that backup instead.
 */
data class GuestData(
    val habits: List<Habit>,
    val logs: List<HabitLog>,
    val progress: List<HabitProgress> = emptyList()
) {
    /**
     * [backup] with these habits added. A habit the account already has (same name) keeps its settings
     * and only gains the days it was missing, so merging twice changes nothing.
     */
    fun mergedInto(backup: CloudBackup): CloudBackup {
        var nextId = (backup.habits.maxOfOrNull { it.id } ?: 0) + 1
        val idsByName = backup.habits.associateTo(HashMap()) { it.name.key() to it.id }
        val added = mutableListOf<Habit>()
        val newIds = habits.associate { habit ->
            habit.id to idsByName.getOrPut(habit.name.key()) {
                nextId++.also { added += habit.copy(id = it) }
            }
        }

        val loggedDays = backup.logs.mapTo(HashSet()) { it.habitId to it.date }
        val addedLogs = logs.mapNotNull { log ->
            val habitId = newIds[log.habitId] ?: return@mapNotNull null
            // id 0: the database gives it a new one, so it cannot collide with a log of the backup
            if (loggedDays.add(habitId to log.date)) log.copy(id = 0, habitId = habitId) else null
        }
        val progressDays = backup.progress.mapTo(HashSet()) { it.habitId to it.date }
        val addedProgress = progress.mapNotNull { day ->
            val habitId = newIds[day.habitId] ?: return@mapNotNull null
            if (progressDays.add(habitId to day.date)) day.copy(habitId = habitId) else null
        }
        return backup.copy(
            habits = backup.habits + added,
            logs = backup.logs + addedLogs,
            progress = backup.progress + addedProgress
        )
    }

    private fun String.key() = trim().lowercase()

    companion object {
        /** Owner of the local data while nobody is signed in; see [ThemePreferences.localDataOwnerUid]. */
        const val OWNER = "guest"
    }
}

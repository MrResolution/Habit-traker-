package com.example.data

import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction

/** What a tap on a habit changed. */
data class HabitToggle(
    val habit: Habit, // as saved after the toggle
    val isCompleted: Boolean,
    val previousStreak: Int,
    val isPerfectDay: Boolean // every habit is now done for that date
)

class HabitRepository(private val habitDao: HabitDao, private val database: AppDatabase? = null) {

    val allHabits: Flow<List<Habit>> = habitDao.getAllHabits()
    val allLogs: Flow<List<HabitLog>> = habitDao.getAllLogs()
    val allProgress: Flow<List<HabitProgress>> = habitDao.getAllProgress()

    fun getLogsForHabit(habitId: Int): Flow<List<HabitLog>> = habitDao.getLogsForHabit(habitId)

    suspend fun insertHabit(habit: Habit): Long {
        return habitDao.insertHabit(habit)
    }

    suspend fun updateHabit(habit: Habit) {
        habitDao.updateHabit(habit)
    }

    suspend fun deleteHabit(habit: Habit) {
        if (database != null) {
            database.withTransaction {
                habitDao.deleteProgressForHabit(habit.id)
                habitDao.deleteLogsForHabit(habit.id)
                habitDao.deleteHabit(habit)
            }
        } else {
            habitDao.deleteProgressForHabit(habit.id)
            habitDao.deleteLogsForHabit(habit.id)
            habitDao.deleteHabit(habit)
        }
    }

    /** Wipes all local habits and logs (used when a different account signs in). */
    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            if (database != null) {
                database.withTransaction {
                    habitDao.clearAllProgress()
                    habitDao.clearAllLogs()
                    habitDao.clearAllHabits()
                }
            } else {
                habitDao.clearAllProgress()
                habitDao.clearAllLogs()
                habitDao.clearAllHabits()
            }
        }
    }

    suspend fun restoreData(
        habits: List<Habit>,
        logs: List<HabitLog>,
        progress: List<HabitProgress> = emptyList()
    ) = withContext(Dispatchers.IO) {
        if (database != null) {
            database.withTransaction {
                habitDao.clearAllProgress()
                habitDao.insertProgress(progress)
                habitDao.clearAllLogs()
                habitDao.clearAllHabits()
                habitDao.insertHabits(habits)
                habitDao.insertLogs(logs)
            }
        } else {
            habitDao.clearAllProgress()
            habitDao.insertProgress(progress)
            habitDao.clearAllLogs()
            habitDao.clearAllHabits()
            habitDao.insertHabits(habits)
            habitDao.insertLogs(logs)
        }
    }

    suspend fun toggleHabitCompletion(habitId: Int, dateStr: String, context: android.content.Context? = null): HabitToggle? = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            val habit = habitDao.getHabitByIdSuspend(habitId) ?: return@withLock null
            val isCompleted = isCompleted(habitId, dateStr)
            if (isCompleted) {
                habitDao.deleteProgress(habitId, dateStr)
            } else {
                // done is done: a timer that was still running stops
                habitDao.getProgress(habitId, dateStr)?.let { habitDao.saveProgress(it.copy(runningSince = null)) }
            }
            setCompleted(habit, dateStr, !isCompleted, context)
        }
    }

    /**
     * Adds to (or with a negative [delta] takes back from) a day's progress.
     * Reaching the goal completes the habit, dropping below it opens the habit again.
     *
     * @return what changed if the habit was completed or opened again by this, else null
     */
    suspend fun addProgress(
        habitId: Int,
        dateStr: String,
        delta: Int,
        goal: Int,
        context: android.content.Context? = null
    ): HabitToggle? = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            val habit = habitDao.getHabitByIdSuspend(habitId) ?: return@withLock null
            val isCompleted = isCompleted(habitId, dateStr)
            val saved = habitDao.getProgress(habitId, dateStr) ?: HabitProgress(habitId, dateStr)
            // A habit ticked off elsewhere (widget, reminder) is complete whatever its count says
            val before = if (isCompleted) goal else saved.amount
            val after = (before + delta).coerceIn(0, goal)
            habitDao.saveProgress(saved.copy(amount = after, runningSince = null))
            if ((after >= goal) == isCompleted) null else setCompleted(habit, dateStr, after >= goal, context)
        }
    }

    /** Starts the day's timer, or lets it go on. */
    suspend fun startTimer(habitId: Int, dateStr: String, now: Long = System.currentTimeMillis()): HabitProgress? =
        withContext(Dispatchers.IO) {
            toggleMutex.withLock {
                habitDao.getHabitByIdSuspend(habitId) ?: return@withLock null
                val saved = habitDao.getProgress(habitId, dateStr) ?: HabitProgress(habitId, dateStr)
                if (saved.runningSince != null) saved else saved.copy(runningSince = now).also { habitDao.saveProgress(it) }
            }
        }

    /** Stops the timer and keeps the time it has counted. */
    suspend fun pauseTimer(habitId: Int, dateStr: String, now: Long = System.currentTimeMillis()): Unit =
        withContext(Dispatchers.IO) {
            toggleMutex.withLock {
                val saved = habitDao.getProgress(habitId, dateStr) ?: return@withLock
                habitDao.saveProgress(saved.copy(amount = saved.amountAt(now), runningSince = null))
            }
        }

    /** Completes the habit with this much done. Null if it already was complete. */
    suspend fun finish(
        habitId: Int,
        dateStr: String,
        amount: Int,
        rating: Int = 0,
        context: android.content.Context? = null
    ): HabitToggle? = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            val habit = habitDao.getHabitByIdSuspend(habitId) ?: return@withLock null
            if (isCompleted(habitId, dateStr)) return@withLock null
            habitDao.saveProgress(HabitProgress(habitId, dateStr, amount, null, rating))
            setCompleted(habit, dateStr, true, context)
        }
    }

    /**
     * Ends the night. It belongs to the day of waking up, not to the evening it began in,
     * and waits there to be rated. Waking up on a day that is already done changes nothing.
     */
    suspend fun wakeUp(habitId: Int, todayStr: String, now: Long = System.currentTimeMillis()): Unit =
        withContext(Dispatchers.IO) {
            toggleMutex.withLock {
                val night = habitDao.getRunningProgress().firstOrNull { it.habitId == habitId } ?: return@withLock
                val slept = night.copy(amount = 0).amountAt(now)
                habitDao.saveProgress(night.copy(runningSince = null))
                if (!isCompleted(habitId, todayStr)) {
                    habitDao.saveProgress(HabitProgress(habitId, todayStr, slept.coerceAtLeast(1)))
                }
            }
        }

    /** Notes a night without completing the habit. */
    suspend fun saveNight(habitId: Int, dateStr: String, amount: Int, rating: Int): Unit = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            if (!isCompleted(habitId, dateStr)) habitDao.saveProgress(HabitProgress(habitId, dateStr, amount, null, rating))
        }
    }

    suspend fun getHabit(habitId: Int): Habit? = habitDao.getHabitByIdSuspend(habitId)

    suspend fun getTimer(habitId: Int, dateStr: String): HabitProgress? = habitDao.getProgress(habitId, dateStr)

    suspend fun isDone(habitId: Int, dateStr: String): Boolean = isCompleted(habitId, dateStr)

    suspend fun getRunningTimers(): List<HabitProgress> = habitDao.getRunningProgress()

    private suspend fun isCompleted(habitId: Int, dateStr: String) =
        habitDao.getLogsForHabitSuspend(habitId).any { it.date == dateStr }

    /** Writes or removes the day's log and brings the streaks up to date. Call with the mutex held. */
    private suspend fun setCompleted(
        habit: Habit,
        dateStr: String,
        isCompleted: Boolean,
        context: android.content.Context?
    ): HabitToggle {
        val existingLogs = habitDao.getLogsForHabitSuspend(habit.id)
        if (isCompleted) {
            habitDao.insertLog(HabitLog(habitId = habit.id, date = dateStr))
        } else {
            habitDao.deleteLog(habit.id, dateStr)
        }

        // Recalculate streak and best streak relative to the real current day,
        // not the toggled date (which may be in the past).
        val updatedLogs = habitDao.getLogsForHabitSuspend(habit.id)
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
        val (previousStreak, _) = calculateStreaks(existingLogs, todayStr, habit.frequency)
        val (currentStreak, bestStreak) = calculateStreaks(updatedLogs, todayStr, habit.frequency)

        val updatedHabit = habit.copy(
            streak = currentStreak,
            bestStreak = maxOf(habit.bestStreak, bestStreak),
            lastCompletedDate = if (isCompleted) {
                if (dateStr > (habit.lastCompletedDate ?: "")) dateStr else habit.lastCompletedDate
            } else {
                // Find latest completion date in remaining logs
                updatedLogs.firstOrNull()?.date
            }
        )
        habitDao.updateHabit(updatedHabit)
        if (isCompleted && context != null) {
            checkAndNotifyDoAll(context, dateStr)
        }

        return HabitToggle(
            habit = updatedHabit,
            isCompleted = isCompleted,
            previousStreak = previousStreak,
            isPerfectDay = isCompleted && isEveryHabitDone(dateStr)
        )
    }

    private suspend fun isEveryHabitDone(dateStr: String): Boolean {
        val habits = habitDao.getAllHabitsList()
        val completedIds = habitDao.getAllLogsList()
            .filter { it.date == dateStr && it.isCompleted }
            .map { it.habitId }
            .toSet()
        return habits.isNotEmpty() && habits.all { it.id in completedIds }
    }

    suspend fun checkAndNotifyDoAll(context: android.content.Context, dateStr: String) = withContext(Dispatchers.IO) {
        if (isEveryHabitDone(dateStr)) {
            val prefs = context.getSharedPreferences("notif_prefs", android.content.Context.MODE_PRIVATE)
            val lastNotifiedDate = prefs.getString("do_all_last_notified_date", "")
            if (lastNotifiedDate != dateStr) {
                prefs.edit().putString("do_all_last_notified_date", dateStr).apply()
                com.example.util.NotificationHelper.showDoAllNotification(context, habitDao.getAllHabitsList().size)
            }
        }
    }

    suspend fun refreshAllHabitStreaks(todayStr: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())): Unit = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            val habits = habitDao.getAllHabitsList()
            if (habits.isEmpty()) return@withLock
            for (habit in habits) {
                val logs = habitDao.getLogsForHabitSuspend(habit.id)
                val (currentStreak, bestStreak) = calculateStreaks(logs, todayStr, habit.frequency)
                val maxBest = maxOf(habit.bestStreak, bestStreak)
                if (habit.streak != currentStreak || habit.bestStreak != maxBest) {
                    val updatedHabit = habit.copy(
                        streak = currentStreak,
                        bestStreak = maxBest
                    )
                    habitDao.updateHabit(updatedHabit)
                }
            }
        }
    }

    companion object {
        // Shared across all repository instances (app, widgets, notification actions)
        // so concurrent toggles from different entry points are serialized.
        private val toggleMutex = Mutex()

        /**
         * Calculates the current streak and longest (best) streak based on list of logs.
         * Logs are expected to be ordered by date desc.
         */
        suspend fun calculateStreaks(logs: List<HabitLog>, todayStr: String, frequency: String = "Daily"): Pair<Int, Int> = withContext(Dispatchers.Default) {
            val completedDates = logs.map { it.date }.distinct().sortedDescending()
            if (completedDates.isEmpty()) return@withContext Pair(0, 0)

            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val today = try { sdf.parse(todayStr) } catch (e: Exception) { null } ?: return@withContext Pair(0, 0)

            // Calculate current streak
            var currentStreak = 0
            val cal = Calendar.getInstance()
            cal.time = today

            val todayFormatted = sdf.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayFormatted = sdf.format(cal.time)
            val stepDays = if (frequency.equals("Weekly", ignoreCase = true)) 7 else 1

            val hasCompletedToday = completedDates.contains(todayFormatted)
            val hasCompletedPreviousPeriod = if (stepDays == 7) {
                val prevCal = Calendar.getInstance()
                prevCal.time = today
                (1..7).any { offset ->
                    prevCal.time = today
                    prevCal.add(Calendar.DAY_OF_YEAR, -offset)
                    completedDates.contains(sdf.format(prevCal.time))
                }
            } else {
                completedDates.contains(yesterdayFormatted)
            }

            if (hasCompletedToday || hasCompletedPreviousPeriod) {
                var checkCal = Calendar.getInstance()
                if (hasCompletedToday) {
                    checkCal.time = today
                } else {
                    checkCal.time = today
                    checkCal.add(Calendar.DAY_OF_YEAR, -1)
                }

                while (true) {
                    if (stepDays == 7) {
                        // For weekly habits, check if any completion exists within this 7-day window
                        val windowHasCompletion = (0 until 7).any { offset ->
                            val windowCal = Calendar.getInstance()
                            windowCal.time = checkCal.time
                            windowCal.add(Calendar.DAY_OF_YEAR, -offset)
                            completedDates.contains(sdf.format(windowCal.time))
                        }
                        if (windowHasCompletion) {
                            currentStreak++
                            checkCal.add(Calendar.DAY_OF_YEAR, -7)
                        } else {
                            break
                        }
                    } else {
                        val checkStr = sdf.format(checkCal.time)
                        if (completedDates.contains(checkStr)) {
                            currentStreak++
                            checkCal.add(Calendar.DAY_OF_YEAR, -stepDays)
                        } else {
                            break
                        }
                    }
                }
            }

            var bestStreak = 0
            var tempStreak = 0
            var prevDate: Calendar? = null

            val chronologicalDates = completedDates.sorted()
            for (dateStr in chronologicalDates) {
                val currDate = Calendar.getInstance()
                currDate.time = try { sdf.parse(dateStr) ?: continue } catch (e: Exception) { continue }

                if (prevDate == null) {
                    tempStreak = 1
                } else {
                    val diffDays = getDaysDifference(prevDate, currDate)
                    if (diffDays in 1..stepDays) {
                        tempStreak++
                    } else if (diffDays > stepDays) {
                        bestStreak = maxOf(bestStreak, tempStreak)
                        tempStreak = 1
                    }
                }
                prevDate = currDate
            }
            bestStreak = maxOf(bestStreak, tempStreak)

            Pair(currentStreak, maxOf(bestStreak, currentStreak))
        }

        /**
         * Calculates the overall Master Daily Streak based on the > 60% task completion rule.
         * A day qualifies if the user completes > 60% of their daily active tasks.
         * Returns Pair(currentOverallStreak, bestOverallStreak).
         */
        suspend fun calculateOverallDailyStreak(
            habits: List<Habit>,
            allLogs: List<HabitLog>,
            todayStr: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time),
            thresholdRatio: Double = 0.40
        ): Pair<Int, Int> = withContext(Dispatchers.Default) {
            val dailyHabits = habits.filter { !it.frequency.equals("Weekly", ignoreCase = true) }
            if (dailyHabits.isEmpty()) return@withContext Pair(0, 0)
            val totalDailyHabits = dailyHabits.size
            val dailyHabitIds = dailyHabits.map { it.id }.toSet()

            val dailyLogsByDate = allLogs.filter { it.habitId in dailyHabitIds }
                .groupBy { it.date }

            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val today = try { sdf.parse(todayStr) } catch (e: Exception) { null } ?: return@withContext Pair(0, 0)

            fun isDayValid(dateFormatted: String): Boolean {
                val completedLogs = dailyLogsByDate[dateFormatted] ?: return false
                val uniqueCompletedHabits = completedLogs.map { it.habitId }.distinct().size
                val ratio = uniqueCompletedHabits.toDouble() / totalDailyHabits.toDouble()
                return ratio >= thresholdRatio
            }

            val cal = Calendar.getInstance()
            cal.time = today

            val todayFormatted = sdf.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayFormatted = sdf.format(cal.time)

            val isValidToday = isDayValid(todayFormatted)
            val isValidYesterday = isDayValid(yesterdayFormatted)

            var currentStreak = 0
            if (isValidToday || isValidYesterday) {
                val checkCal = Calendar.getInstance()
                if (isValidToday) {
                    checkCal.time = today
                } else {
                    checkCal.time = today
                    checkCal.add(Calendar.DAY_OF_YEAR, -1)
                }

                while (true) {
                    val checkStr = sdf.format(checkCal.time)
                    if (isDayValid(checkStr)) {
                        currentStreak++
                        checkCal.add(Calendar.DAY_OF_YEAR, -1)
                    } else {
                        break
                    }
                }
            }

            var bestStreak = 0
            var tempStreak = 0
            var prevDate: Calendar? = null

            val validDates = dailyLogsByDate.keys.filter { isDayValid(it) }.sorted()
            for (dateStr in validDates) {
                val currDate = Calendar.getInstance()
                currDate.time = try { sdf.parse(dateStr) ?: continue } catch (e: Exception) { continue }

                if (prevDate == null) {
                    tempStreak = 1
                } else {
                    val diffDays = getDaysDifference(prevDate, currDate)
                    if (diffDays == 1) {
                        tempStreak++
                    } else if (diffDays > 1) {
                        bestStreak = maxOf(bestStreak, tempStreak)
                        tempStreak = 1
                    }
                }
                prevDate = currDate
            }
            bestStreak = maxOf(bestStreak, tempStreak)

            Pair(currentStreak, maxOf(bestStreak, currentStreak))
        }

        private fun getDaysDifference(cal1: Calendar, cal2: Calendar): Int {
            val ms1 = cal1.timeInMillis
            val ms2 = cal2.timeInMillis
            val diffMs = ms2 - ms1
            return ((diffMs + 1000 * 60 * 60 * 2) / (1000 * 60 * 60 * 24)).toInt()
        }
    }
}

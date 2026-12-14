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

class HabitRepository(private val habitDao: HabitDao, private val database: AppDatabase? = null) {

    val allHabits: Flow<List<Habit>> = habitDao.getAllHabits()
    val allLogs: Flow<List<HabitLog>> = habitDao.getAllLogs()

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
                habitDao.deleteLogsForHabit(habit.id)
                habitDao.deleteHabit(habit)
            }
        } else {
            habitDao.deleteLogsForHabit(habit.id)
            habitDao.deleteHabit(habit)
        }
    }

    /** Wipes all local habits and logs (used when a different account signs in). */
    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        toggleMutex.withLock {
            if (database != null) {
                database.withTransaction {
                    habitDao.clearAllLogs()
                    habitDao.clearAllHabits()
                }
            } else {
                habitDao.clearAllLogs()
                habitDao.clearAllHabits()
            }
        }
    }

    suspend fun restoreData(habits: List<Habit>, logs: List<HabitLog>) = withContext(Dispatchers.IO) {
        if (database != null) {
            database.withTransaction {
                habitDao.clearAllLogs()
                habitDao.clearAllHabits()
                habitDao.insertHabits(habits)
                habitDao.insertLogs(logs)
            }
        } else {
            habitDao.clearAllLogs()
            habitDao.clearAllHabits()
            habitDao.insertHabits(habits)
            habitDao.insertLogs(logs)
        }
    }

    suspend fun toggleHabitCompletion(habitId: Int, dateStr: String, context: android.content.Context? = null): Boolean = withContext(Dispatchers.IO) {
        return@withContext toggleMutex.withLock {
            // Fetch habit
            val habit = habitDao.getHabitByIdSuspend(habitId) ?: return@withLock false
    
            // Fetch logs for this habit
            val existingLogs = habitDao.getLogsForHabitSuspend(habitId)
            val isAlreadyCompleted = existingLogs.any { it.date == dateStr }
    
            if (isAlreadyCompleted) {
                habitDao.deleteLog(habitId, dateStr)
            } else {
                habitDao.insertLog(HabitLog(habitId = habitId, date = dateStr))
            }
    
            // Recalculate streak and best streak relative to the real current day,
            // not the toggled date (which may be in the past).
            val updatedLogs = habitDao.getLogsForHabitSuspend(habitId)
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
            val (currentStreak, bestStreak) = calculateStreaks(updatedLogs, todayStr, habit.frequency)
    
            val updatedHabit = habit.copy(
                streak = currentStreak,
                bestStreak = maxOf(habit.bestStreak, bestStreak),
                lastCompletedDate = if (!isAlreadyCompleted) {
                    if (dateStr > (habit.lastCompletedDate ?: "")) dateStr else habit.lastCompletedDate
                } else {
                    // Find latest completion date in remaining logs
                    updatedLogs.firstOrNull()?.date
                }
            )
            habitDao.updateHabit(updatedHabit)
            val wasCompleted = !isAlreadyCompleted
            if (wasCompleted && context != null) {
                checkAndNotifyDoAll(context, dateStr)
            }

            wasCompleted
        }
    }

    suspend fun checkAndNotifyDoAll(context: android.content.Context, dateStr: String) = withContext(Dispatchers.IO) {
        val habits = habitDao.getAllHabitsList()
        if (habits.isEmpty()) return@withContext
        val logsToday = habitDao.getAllLogsList().filter { it.date == dateStr && it.isCompleted }
        val completedHabitIds = logsToday.map { it.habitId }.toSet()

        val allCompleted = habits.all { it.id in completedHabitIds }
        if (allCompleted) {
            val prefs = context.getSharedPreferences("notif_prefs", android.content.Context.MODE_PRIVATE)
            val lastNotifiedDate = prefs.getString("do_all_last_notified_date", "")
            if (lastNotifiedDate != dateStr) {
                prefs.edit().putString("do_all_last_notified_date", dateStr).apply()
                com.example.util.NotificationHelper.showDoAllNotification(context, habits.size)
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

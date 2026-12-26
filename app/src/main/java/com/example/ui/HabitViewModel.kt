package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.FirestoreRepository
import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.HabitRepository
import com.example.data.LeaderboardEntry
import com.example.data.StreakMilestone
import com.example.data.StreakMilestoneService
import com.example.receiver.NotificationReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class RankPromotion(
    val oldRank: Int,
    val newRank: Int,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * @property switchedAccount local data from another account was cleared.
 * @property dataReady false if the account's backup could not be loaded; the dashboard must not be
 *   shown then, because habits added there would later replace that backup.
 */
data class SignInPreparation(val switchedAccount: Boolean, val dataReady: Boolean)

class HabitViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: HabitRepository
    private val milestoneService: StreakMilestoneService
    private val firestoreRepository: FirestoreRepository
    private val themePreferences: com.example.data.ThemePreferences
    private val backupGuard = com.example.data.CloudBackupGuard()
    val habits: StateFlow<List<Habit>>
    val logs: StateFlow<List<HabitLog>>
    val milestones: StateFlow<List<StreakMilestone>>

    private val _selectedDate = MutableStateFlow("")
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Leaderboard & Fair Scoring state
    val leaderboardEntries: StateFlow<List<LeaderboardEntry>>
    val scoreBreakdown: StateFlow<com.example.data.ScoreBreakdown>
    val overallDailyStreak: StateFlow<Pair<Int, Int>>

    private val _pendingRankPromotion = MutableStateFlow<RankPromotion?>(null)
    val pendingRankPromotion: StateFlow<RankPromotion?> = _pendingRankPromotion.asStateFlow()

    fun clearRankPromotion() {
        _pendingRankPromotion.value = null
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = HabitRepository(database.habitDao(), database)
        milestoneService = StreakMilestoneService(database.streakMilestoneDao())
        firestoreRepository = FirestoreRepository()
        themePreferences = com.example.data.ThemePreferences.getInstance(application)
        
        habits = repository.allHabits.distinctUntilChanged().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        logs = repository.allLogs.distinctUntilChanged().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        milestones = milestoneService.allMilestones.distinctUntilChanged().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        leaderboardEntries = firestoreRepository.getLeaderboard()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        scoreBreakdown = combine(habits, logs, milestones) { hList, lList, mList ->
            com.example.data.ScoringEngine.calculateScore(hList, lList, mList)
        }.flowOn(Dispatchers.Default).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = com.example.data.ScoreBreakdown()
        )

        overallDailyStreak = combine(habits, logs) { hList, lList ->
            HabitRepository.calculateOverallDailyStreak(hList, lList)
        }.flowOn(Dispatchers.Default).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = Pair(0, 0)
        )

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = sdf.format(Calendar.getInstance().time)
        _selectedDate.value = todayStr

        // Automatically recalculate habit streaks for today on app initialization
        viewModelScope.launch {
            repository.refreshAllHabitStreaks(todayStr)
        }

        var previousRank = -1
        var previousUid: String? = null
        viewModelScope.launch {
            leaderboardEntries.collect { entries ->
                val uid = firestoreRepository.getCurrentUserId() ?: return@collect
                if (uid != previousUid) {
                    // Different account signed in: don't compare against the old account's rank.
                    previousUid = uid
                    previousRank = -1
                }
                val index = entries.indexOfFirst { it.userId == uid }
                if (index != -1) {
                    val currentRank = index + 1
                    val currentScore = entries[index].score
                    if (previousRank != -1 && currentRank < previousRank) {
                        _pendingRankPromotion.value = RankPromotion(oldRank = previousRank, newRank = currentRank)
                        com.example.util.NotificationHelper.showLeaderboardRankChangeNotification(
                            getApplication<Application>(),
                            previousRank,
                            currentRank,
                            currentScore
                        )
                    }
                    previousRank = currentRank
                }
            }
        }

        // The cloud backup itself is loaded in onUserSignedIn, before the dashboard is shown.
        viewModelScope.launch {
            try {
                milestoneService.seedMilestonesIfEmpty()
                repository.refreshAllHabitStreaks(todayStr)
            } catch (e: Exception) {
                android.util.Log.e("HabitViewModel", "Failed to restore or seed data on launch", e)
                try {
                    milestoneService.seedMilestonesIfEmpty()
                } catch (_: Exception) {}
            } finally {
                kotlinx.coroutines.delay(600)
                _isLoading.value = false
            }

            try {
                combine(repository.allHabits, repository.allLogs) { list, logsList ->
                    val overallPair = HabitRepository.calculateOverallDailyStreak(list, logsList)
                    milestoneService.checkAndUpdateMilestones(list, overallPair.second)
                }.collect {}
            } catch (e: Exception) {
                android.util.Log.e("HabitViewModel", "Failed collecting habits for milestones", e)
            }
        }

        // Reactive automatic cloud backup whenever habits, logs, or milestones change locally
        viewModelScope.launch {
            combine(
                repository.allHabits,
                repository.allLogs,
                milestoneService.allMilestones
            ) { habitsList, logsList, milestonesList ->
                Triple(habitsList, logsList, milestonesList)
            }
            .drop(1)
            .debounce(1000)
            .flowOn(Dispatchers.IO)
            .collect { (h, l, m) ->
                try {
                    val uid = firestoreRepository.getCurrentUserId()
                    // Never upload data that belongs to a different (previously signed-in) account.
                    if (uid != null && h.isNotEmpty() && themePreferences.localDataOwnerUid == uid &&
                        backupGuard.canBackUp(uid)
                    ) {
                        val currentAvatar = themePreferences.selectedAvatarIndex.value
                        val currentConfig = themePreferences.avatarConfig.value
                        firestoreRepository.backupUserData(h, l, m, currentAvatar, currentConfig)
                        firestoreRepository.syncLeaderboard(h, l, m, currentAvatar, currentConfig)
                        android.util.Log.d("HabitViewModel", "Reactive auto-backup completed successfully!")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("HabitViewModel", "Reactive auto-backup failed", e)
                }
            }
        }
    }

    private suspend fun refreshWidgets() {
        try {
            val app = getApplication<Application>()
            com.example.widget.HabitProgressWidget().updateAll(app)
            com.example.widget.QuickCheckInWidget().updateAll(app)
        } catch (e: Exception) {
            android.util.Log.e("HabitViewModel", "Failed to refresh widgets", e)
        }
    }

    fun updateAvatarIndex(avatarIndex: Int) {
        themePreferences.setAvatarIndex(avatarIndex)
        pushAvatarToCloud()
    }

    /** Saves a layered avatar locally and syncs it to the user doc, backup and leaderboard. */
    fun updateAvatarConfig(config: com.example.data.AvatarConfig) {
        themePreferences.setAvatarConfig(config.encode())
        pushAvatarToCloud()
    }

    private fun pushAvatarToCloud() {
        viewModelScope.launch {
            try {
                val avatarIndex = themePreferences.selectedAvatarIndex.value
                val avatarConfig = themePreferences.avatarConfig.value
                firestoreRepository.updateUserAvatar(avatarIndex, avatarConfig)
                if (!backupGuard.canBackUp(firestoreRepository.getCurrentUserId())) return@launch
                val h = repository.allHabits.firstOrNull() ?: emptyList()
                val l = repository.allLogs.firstOrNull() ?: emptyList()
                val m = milestoneService.allMilestones.firstOrNull() ?: emptyList()
                firestoreRepository.backupUserData(h, l, m, avatarIndex, avatarConfig)
                firestoreRepository.syncLeaderboard(h, l, m, avatarIndex, avatarConfig)
            } catch (e: Exception) {
                android.util.Log.e("HabitViewModel", "Failed to update user avatar", e)
            }
        }
    }

    fun setSelectedDate(dateStr: String) {
        _selectedDate.value = dateStr
    }

    fun refreshTodayDate() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = sdf.format(Calendar.getInstance().time)
        if (_selectedDate.value != today) {
            _selectedDate.value = today
        }
        viewModelScope.launch {
            repository.refreshAllHabitStreaks(today)
        }
    }

    fun addHabit(
        name: String,
        description: String,
        category: String,
        frequency: String,
        targetCount: Int,
        reminderTime: String?,
        isNotificationEnabled: Boolean
    ) {
        viewModelScope.launch {
            val habit = Habit(
                name = name,
                description = description,
                category = category,
                frequency = frequency,
                targetCount = targetCount,
                reminderTime = reminderTime,
                isNotificationEnabled = isNotificationEnabled
            )
            val id = repository.insertHabit(habit)
            if (isNotificationEnabled && reminderTime != null) {
                NotificationReceiver.scheduleNotification(
                    getApplication<Application>(),
                    id.toInt(),
                    name,
                    description.ifEmpty { "Keep going with your habit!" },
                    reminderTime
                )
            }
            refreshWidgets()
        }
    }

    fun updateHabit(habit: Habit) {
        viewModelScope.launch {
            repository.updateHabit(habit)
            // Always cancel existing alarms first to clear phantom times
            NotificationReceiver.cancelNotification(getApplication<Application>(), habit.id)
            if (habit.isNotificationEnabled && habit.reminderTime != null) {
                NotificationReceiver.scheduleNotification(
                    getApplication<Application>(),
                    habit.id,
                    habit.name,
                    habit.description.ifEmpty { "Keep going with your habit!" },
                    habit.reminderTime
                )
            }
            refreshWidgets()
        }
    }

    fun toggleHabitCompletion(habitId: Int, dateStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleHabitCompletion(habitId, dateStr, getApplication<Application>())
            refreshWidgets()
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            NotificationReceiver.cancelNotification(getApplication<Application>(), habit.id)
            repository.deleteHabit(habit)
            refreshWidgets()
        }
    }

    /**
     * Called whenever an account is signed in. If the local database holds data that
     * belongs to a different account, it is wiped (and its alarms cancelled) so it is
     * neither shown to nor uploaded into the new account. Then the cloud backup is restored.
     *
     * Safe to call again to retry after the backup could not be loaded.
     */
    suspend fun onUserSignedIn(uid: String): SignInPreparation {
        var switchedAccount = false
        var dataReady = false
        try {
            val owner = themePreferences.localDataOwnerUid
            if (owner != null && owner != uid) {
                val app = getApplication<Application>()
                repository.allHabits.firstOrNull().orEmpty().forEach { habit ->
                    NotificationReceiver.cancelNotification(app, habit.id)
                }
                repository.clearAllData()
                milestoneService.restoreData(emptyList())
                themePreferences.setAvatarIndex(1)
                themePreferences.setAvatarConfig("")
                switchedAccount = true
            }
            // Pre-existing installs have no owner recorded: adopt the signed-in account.
            themePreferences.localDataOwnerUid = uid
            dataReady = backupGuard.prepare(
                uid = uid,
                hasLocalHabits = { !repository.allHabits.firstOrNull().isNullOrEmpty() },
                load = { firestoreRepository.restoreUserData() },
                apply = { applyCloudBackup(it) }
            )
            milestoneService.seedMilestonesIfEmpty()
            repository.refreshAllHabitStreaks(
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
            )
            refreshWidgets()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.e("HabitViewModel", "Failed to prepare data for signed-in user", e)
        }
        return SignInPreparation(switchedAccount, dataReady)
    }

    private suspend fun applyCloudBackup(backup: com.example.data.CloudBackup) {
        if (backup.habits.isNotEmpty()) {
            repository.restoreData(backup.habits, backup.logs)
            milestoneService.restoreData(backup.milestones)
            // Reschedule notifications for all restored habits
            backup.habits.forEach { habit ->
                val reminderTime = habit.reminderTime
                if (habit.isNotificationEnabled && !reminderTime.isNullOrEmpty()) {
                    try {
                        NotificationReceiver.scheduleNotification(
                            getApplication<Application>(),
                            habit.id,
                            habit.name,
                            habit.description.ifEmpty { "Keep going with your habit!" },
                            reminderTime
                        )
                    } catch (e: Exception) {
                        android.util.Log.e("HabitViewModel", "Failed to reschedule a restored reminder", e)
                    }
                }
            }
        }
        if (backup.avatarIndex in 1..9) {
            themePreferences.setAvatarIndex(backup.avatarIndex)
        }
        if (com.example.data.AvatarConfig.decode(backup.avatarConfig) != null) {
            themePreferences.setAvatarConfig(backup.avatarConfig)
        }
        android.util.Log.d("HabitViewModel", "Successfully auto-restored cloud backup for user!")
    }
}

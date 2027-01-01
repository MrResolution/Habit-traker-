package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.FirestoreRepository
import com.example.data.GuestData
import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.HabitGoal
import com.example.data.HabitProgress
import com.example.data.HabitRepository
import com.example.data.HabitToggle
import com.example.data.SleepRating
import com.example.data.LeaderboardEntry
import com.example.data.StarterHabit
import com.example.data.StreakMilestone
import com.example.data.StreakMilestoneService
import com.example.receiver.HabitTimerReceiver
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
 * @property wasGuest the habits on this phone were made without an account and now belong to this one.
 */
data class SignInPreparation(val switchedAccount: Boolean, val dataReady: Boolean, val wasGuest: Boolean = false)

/** A habit was just completed: everything the full-screen fox needs to say about it. */
data class HabitCelebration(
    val habitId: Int,
    val activity: com.example.data.HabitActivity,
    val points: Int,
    val previousStreak: Int,
    val streak: Int,
    val isWeekly: Boolean,
    val isPerfectDay: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class HabitViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: HabitRepository
    private val milestoneService: StreakMilestoneService
    private val firestoreRepository: FirestoreRepository
    private val themePreferences: com.example.data.ThemePreferences
    private val backupGuard = com.example.data.CloudBackupGuard()
    val habits: StateFlow<List<Habit>>
    val logs: StateFlow<List<HabitLog>>
    val milestones: StateFlow<List<StreakMilestone>>
    val progress: StateFlow<List<HabitProgress>>

    private val _selectedDate = MutableStateFlow("")
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Leaderboard & Fair Scoring state
    val leaderboardEntries: StateFlow<List<LeaderboardEntry>>
    val scoreBreakdown: StateFlow<com.example.data.ScoreBreakdown>
    val overallDailyStreak: StateFlow<Pair<Int, Int>>

    /** While leaving, the own entry can still be in the list for a moment. */
    private var isLeavingLeaderboard = false

    private val _pendingRankPromotion = MutableStateFlow<RankPromotion?>(null)
    val pendingRankPromotion: StateFlow<RankPromotion?> = _pendingRankPromotion.asStateFlow()

    fun clearRankPromotion() {
        _pendingRankPromotion.value = null
    }

    private val _celebration = MutableStateFlow<HabitCelebration?>(null)
    val celebration: StateFlow<HabitCelebration?> = _celebration.asStateFlow()

    fun clearCelebration() {
        _celebration.value = null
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

        progress = repository.allProgress.distinctUntilChanged().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Only signed-in users may read it, and a refused listener never recovers: start a new one per user.
        leaderboardEntries = firestoreRepository.userIds().distinctUntilChanged()
            .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else firestoreRepository.getLeaderboard() }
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

        // A timer may have run out while the app was closed
        viewModelScope.launch(Dispatchers.IO) { finishElapsedTimers() }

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
                if (index != -1 && !isLeavingLeaderboard && !themePreferences.isOnLeaderboard.value) {
                    // Earlier versions put everybody on the leaderboard. Others see that entry, so the switch
                    // has to say so; from here it is kept up to date, or removed when the user turns it off.
                    themePreferences.setOnLeaderboard(true)
                    launch { firestoreRepository.saveLeaderboardChoice(true) }
                }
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
                milestoneService.allMilestones,
                repository.allProgress.distinctUntilChanged()
            ) { habitsList, logsList, milestonesList, _ ->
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
                        firestoreRepository.backupUserData(h, l, m, currentAvatar, currentConfig, recentProgress())
                        if (themePreferences.isOnLeaderboard.value) {
                            firestoreRepository.syncLeaderboard(h, l, m, currentAvatar, currentConfig)
                        }
                        android.util.Log.d("HabitViewModel", "Reactive auto-backup completed successfully!")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("HabitViewModel", "Reactive auto-backup failed", e)
                }
            }
        }
    }

    /** Partial progress only matters while its day is recent; the finished days are in the logs. */
    private suspend fun recentProgress(): List<HabitProgress> {
        val oldest = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -BACKED_UP_PROGRESS_DAYS) }
        val oldestDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(oldest.time)
        return repository.allProgress.firstOrNull().orEmpty().filter { it.date >= oldestDate }
    }

    private suspend fun finishElapsedTimers(show: Boolean = false) {
        try {
            HabitTimerReceiver.finishElapsed(getApplication<Application>(), notify = false, show = show)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.e("HabitViewModel", "Failed to finish elapsed timers", e)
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
                firestoreRepository.updateUserAvatar(avatarIndex, avatarConfig, themePreferences.isOnLeaderboard.value)
                if (!backupGuard.canBackUp(firestoreRepository.getCurrentUserId())) return@launch
                val h = repository.allHabits.firstOrNull() ?: emptyList()
                val l = repository.allLogs.firstOrNull() ?: emptyList()
                val m = milestoneService.allMilestones.firstOrNull() ?: emptyList()
                firestoreRepository.backupUserData(h, l, m, avatarIndex, avatarConfig, recentProgress())
                if (themePreferences.isOnLeaderboard.value) {
                    firestoreRepository.syncLeaderboard(h, l, m, avatarIndex, avatarConfig)
                }
            } catch (e: Exception) {
                android.util.Log.e("HabitViewModel", "Failed to update user avatar", e)
            }
        }
    }

    /**
     * Joins or leaves the leaderboard. Leaving removes the user's entry; if that fails (offline),
     * the switch goes back, because others would still see them.
     */
    fun setOnLeaderboard(joined: Boolean) {
        isLeavingLeaderboard = !joined
        themePreferences.setOnLeaderboard(joined)
        viewModelScope.launch {
            if (joined) {
                val h = repository.allHabits.firstOrNull().orEmpty()
                val l = repository.allLogs.firstOrNull().orEmpty()
                val m = milestoneService.allMilestones.firstOrNull().orEmpty()
                firestoreRepository.syncLeaderboard(
                    h, l, m, themePreferences.selectedAvatarIndex.value, themePreferences.avatarConfig.value
                )
            } else if (!firestoreRepository.leaveLeaderboard()) {
                isLeavingLeaderboard = false
                themePreferences.setOnLeaderboard(true)
                return@launch
            }
            firestoreRepository.saveLeaderboardChoice(joined)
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
            finishElapsedTimers()
        }
    }

    fun addHabit(
        name: String,
        description: String,
        category: String,
        frequency: String,
        targetCount: Int,
        reminderTime: String?,
        isNotificationEnabled: Boolean,
        goalAmount: Int = 0
    ) {
        viewModelScope.launch {
            val habit = Habit(
                name = name,
                description = description,
                category = category,
                frequency = frequency,
                targetCount = targetCount,
                reminderTime = reminderTime,
                isNotificationEnabled = isNotificationEnabled,
                goalAmount = goalAmount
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

    /**
     * The habit someone picks in the onboarding, before or after signing in. Picking another one
     * replaces a pick that was not done yet; picking the same one again does not add it twice.
     */
    suspend fun addStarterHabit(starter: StarterHabit, isDone: Boolean) = withContext(Dispatchers.IO) {
        if (firestoreRepository.getCurrentUserId() == null) themePreferences.localDataOwnerUid = GuestData.OWNER
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
        val existing = repository.allHabits.firstOrNull().orEmpty()
        val otherPicks = StarterHabit.entries.filter { it != starter }.map { it.habitName }
        existing.filter { it.name in otherPicks && it.lastCompletedDate == null }.forEach { repository.deleteHabit(it) }

        val habit = existing.firstOrNull { it.name == starter.habitName }
            ?: starter.toHabit().let { it.copy(id = repository.insertHabit(it).toInt()) }
        if (isDone) {
            // No context: the onboarding celebrates by itself, without a "you did it all" notification.
            repository.finish(habit.id, today, HabitGoal.of(habit)?.amount ?: 0)
        }
        refreshWidgets()
    }

    /** Sets the daily reminder of the onboarding habit, or none. The habit may have a new id after signing in. */
    suspend fun setStarterReminder(starter: StarterHabit, time: String?) {
        val habit = repository.allHabits.firstOrNull().orEmpty().firstOrNull { it.name == starter.habitName } ?: return
        updateHabit(habit.copy(reminderTime = time, isNotificationEnabled = time != null))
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

    /** Saves the page of a habit. Its goal may have changed, so a running timer starts from what it has now. */
    fun saveHabit(habit: Habit) {
        HabitTimerReceiver.cancel(getApplication<Application>(), habit.id)
        updateHabit(habit)
        viewModelScope.launch(Dispatchers.IO) { finishElapsedTimers(show = true) }
    }

    /** Notifications were allowed after a timer had been started. */
    fun showRunningTimers() {
        viewModelScope.launch(Dispatchers.IO) { finishElapsedTimers(show = true) }
    }

    fun toggleHabitCompletion(habitId: Int, dateStr: String, celebrate: Boolean = false) = changeProgress(habitId, celebrate) {
        repository.toggleHabitCompletion(habitId, dateStr, getApplication<Application>())
    }

    /** One tap on a counting card, or with a negative [delta] on its minus button. */
    fun addProgress(habit: Habit, dateStr: String, delta: Int, celebrate: Boolean) {
        val goal = HabitGoal.of(habit) ?: return
        changeProgress(habit.id, celebrate) {
            repository.addProgress(habit.id, dateStr, delta, goal.amount, getApplication<Application>())
        }
    }

    fun startTimer(habit: Habit, dateStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.startTimer(habit.id, dateStr)?.let {
                HabitTimerReceiver.start(getApplication<Application>(), habit, it)
            }
        }
    }

    fun pauseTimer(habit: Habit, dateStr: String) = changeProgress(habit.id, celebrate = false) {
        repository.pauseTimer(habit.id, dateStr)
        null
    }

    /** The timer ran out, or the user says that it is done. */
    fun finishHabit(habit: Habit, dateStr: String, celebrate: Boolean) {
        val goal = HabitGoal.of(habit) ?: return
        changeProgress(habit.id, celebrate) {
            repository.finish(habit.id, dateStr, goal.amount, context = getApplication<Application>())
        }
    }

    fun wakeUp(habit: Habit) = changeProgress(habit.id, celebrate = false) {
        repository.wakeUp(habit.id, SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time))
        null
    }

    /**
     * A night that felt too short is noted, but only counts if it reached the goal all the same.
     * With [rating] 0 the night is only noted, and the card asks how it was.
     */
    fun rateNight(habit: Habit, dateStr: String, slept: Int, rating: Int, celebrate: Boolean) {
        val goal = HabitGoal.of(habit) ?: return
        changeProgress(habit.id, celebrate) {
            if (rating == 0 || rating == SleepRating.SHORT && slept < goal.amount) {
                repository.saveNight(habit.id, dateStr, slept, rating)
                null
            } else {
                repository.finish(habit.id, dateStr, slept, rating, getApplication<Application>())
            }
        }
    }

    /** Changes what the habit asks for each day; see [Habit.goalAmount]. */
    fun setGoal(habit: Habit, goalAmount: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            HabitTimerReceiver.cancel(getApplication<Application>(), habit.id)
            repository.updateHabit(habit.copy(goalAmount = goalAmount))
            finishElapsedTimers(show = true)
        }
    }

    /** Runs a change that ends the habit's timer, and lets the fox out if it completed the habit. */
    private fun changeProgress(habitId: Int, celebrate: Boolean, change: suspend () -> HabitToggle?) {
        viewModelScope.launch(Dispatchers.IO) {
            HabitTimerReceiver.cancel(getApplication<Application>(), habitId)
            val toggle = change()
            // What changed may have been another day, and the timer runs on
            repository.getRunningTimers().firstOrNull { it.habitId == habitId }?.let { timer ->
                repository.getHabit(habitId)?.let { HabitTimerReceiver.start(getApplication<Application>(), it, timer) }
            }
            if (toggle == null) return@launch
            if (celebrate && toggle.isCompleted) {
                _celebration.value = HabitCelebration(
                    habitId = habitId,
                    activity = com.example.data.HabitActivity.of(toggle.habit),
                    points = com.example.data.ScoringEngine.pointsPerCompletion(toggle.habit),
                    previousStreak = toggle.previousStreak,
                    streak = toggle.habit.streak,
                    isWeekly = toggle.habit.frequency.equals("Weekly", ignoreCase = true),
                    isPerfectDay = toggle.isPerfectDay
                )
            }
            refreshWidgets()
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            NotificationReceiver.cancelNotification(getApplication<Application>(), habit.id)
            HabitTimerReceiver.cancel(getApplication<Application>(), habit.id)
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
        var wasGuest = false
        try {
            val owner = themePreferences.localDataOwnerUid
            val isGuestData = owner == GuestData.OWNER
            if (owner != null && owner != uid && !isGuestData) {
                val app = getApplication<Application>()
                repository.allHabits.firstOrNull().orEmpty().forEach { habit ->
                    NotificationReceiver.cancelNotification(app, habit.id)
                    HabitTimerReceiver.cancel(app, habit.id)
                }
                repository.clearAllData()
                milestoneService.restoreData(emptyList())
                themePreferences.setAvatarIndex(1)
                themePreferences.setAvatarConfig("")
                themePreferences.setDisplayName("")
                themePreferences.setOnLeaderboard(false)
                switchedAccount = true
            }
            // Pre-existing installs have no owner recorded: adopt the signed-in account.
            // A guest's habits only become the account's once its backup is in, or a retry would skip the backup.
            if (!isGuestData) themePreferences.localDataOwnerUid = uid
            dataReady = backupGuard.prepare(
                uid = uid,
                hasLocalHabits = { !isGuestData && !repository.allHabits.firstOrNull().isNullOrEmpty() },
                load = { firestoreRepository.restoreUserData() },
                apply = { applyCloudBackup(if (isGuestData) addGuestData(it) else it) }
            )
            if (isGuestData && dataReady) {
                themePreferences.localDataOwnerUid = uid
                wasGuest = true
                uploadBackup()
            }
            milestoneService.seedMilestonesIfEmpty()
            repository.refreshAllHabitStreaks(
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
            )
            refreshWidgets()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.e("HabitViewModel", "Failed to prepare data for signed-in user", e)
        }
        return SignInPreparation(switchedAccount, dataReady, wasGuest)
    }

    /** The guest's habits join the backup, possibly under new ids, so their alarms are set again from there. */
    private suspend fun addGuestData(backup: com.example.data.CloudBackup): com.example.data.CloudBackup {
        val app = getApplication<Application>()
        val habits = repository.allHabits.firstOrNull().orEmpty()
        habits.forEach { habit ->
            NotificationReceiver.cancelNotification(app, habit.id)
            HabitTimerReceiver.cancel(app, habit.id)
        }
        return GuestData(
            habits,
            repository.allLogs.firstOrNull().orEmpty(),
            repository.allProgress.firstOrNull().orEmpty()
        ).mergedInto(backup)
    }

    /** The automatic backup waits for a change, and what a guest did changed before there was an account. */
    private fun uploadBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            val h = repository.allHabits.firstOrNull().orEmpty()
            if (h.isEmpty()) return@launch
            firestoreRepository.backupUserData(
                h, repository.allLogs.firstOrNull().orEmpty(), milestoneService.allMilestones.firstOrNull().orEmpty(),
                themePreferences.selectedAvatarIndex.value, themePreferences.avatarConfig.value, recentProgress()
            )
        }
    }

    private suspend fun applyCloudBackup(backup: com.example.data.CloudBackup) {
        if (backup.habits.isNotEmpty()) {
            repository.restoreData(backup.habits, backup.logs, backup.progress)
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

    private companion object {
        const val BACKED_UP_PROGRESS_DAYS = 14
    }
}

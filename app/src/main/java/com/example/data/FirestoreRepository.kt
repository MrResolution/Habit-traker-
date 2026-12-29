package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Firestore data classes matching the cloud schema.
 * These are used for syncing local Room data to Firestore for leaderboard functionality.
 */
@IgnoreExtraProperties
data class FirestoreUser(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val totalHabits: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalCompletions: Int = 0,
    val joinedAt: Long = 0L
)

@IgnoreExtraProperties
data class LeaderboardEntry(
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    /** Encoded [AvatarConfig]; empty for users who haven't built a layered avatar. */
    val avatar: String = "",
    val totalCompletions: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val score: Int = 0,
    val level: Int = 1,
    val levelTitle: String = "Novice",
    val basePoints: Int = 0,
    val streakSynergyPoints: Int = 0,
    val consistencyMultiplier: Double = 1.0,
    val perfectDayBonus: Int = 0,
    val milestoneBonus: Int = 0,
    val lastUpdated: Long = 0L
)

@IgnoreExtraProperties
data class CloudBackup(
    val habits: List<Habit> = emptyList(),
    val logs: List<HabitLog> = emptyList(),
    val milestones: List<StreakMilestone> = emptyList(),
    val avatarIndex: Int = 1,
    val avatarConfig: String = "",
    val lastUpdated: Long = 0L,
    val progress: List<HabitProgress> = emptyList()
)

/**
 * Repository that handles Firestore operations for habits, leaderboard,
 * and user profile syncing.
 */
class FirestoreRepository {

    private val db = Firebase.firestore
    private val auth = Firebase.auth

    companion object {
        private const val TAG = "FirestoreRepository"
        private const val MAX_LEADERBOARD_SCORE = 100_000
        private const val RESTORE_TIMEOUT_MS = 15_000L
    }

    fun getCurrentUserId(): String? = auth.currentUser?.uid

    /** The signed-in user, now and whenever it changes. */
    fun userIds(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    // ─── Leaderboard ────────────────────────────────────────────────────

    /**
     * Returns a real-time Flow of leaderboard entries sorted by score descending.
     */
    fun getLeaderboard(): Flow<List<LeaderboardEntry>> = callbackFlow {
        val listener = db.collection("leaderboard")
            .orderBy("score", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Leaderboard listen failed", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val entries = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject<LeaderboardEntry>()
                } ?: emptyList()
                trySend(entries)
            }
        awaitClose { listener.remove() }
    }

    /** Takes the user off the leaderboard. False if that did not reach the server. */
    suspend fun leaveLeaderboard(): Boolean {
        val uid = getCurrentUserId() ?: return true
        return try {
            db.collection("leaderboard").document(uid).delete().await()
            true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to leave the leaderboard", e)
            false
        }
    }

    /** Remembers the choice with the account, for the next phone. */
    suspend fun saveLeaderboardChoice(joined: Boolean) {
        val uid = getCurrentUserId() ?: return
        try {
            db.collection("users").document(uid)
                .set(mapOf("onLeaderboard" to joined), com.google.firebase.firestore.SetOptions.merge()).await()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to save the leaderboard choice", e)
        }
    }

    suspend fun updateUserAvatar(avatarIndex: Int, avatarConfig: String = "", isOnLeaderboard: Boolean = true) {
        val uid = getCurrentUserId() ?: return
        try {
            // photoUrl keeps the legacy picture index so older app versions still show something.
            val updates = hashMapOf<String, Any>(
                "photoUrl" to avatarIndex.toString(),
                "avatar" to avatarConfig
            )
            db.collection("users").document(uid).update(updates).await()
            if (isOnLeaderboard) db.collection("leaderboard").document(uid).update(updates).await()
            db.collection("users").document(uid).collection("data").document("backup")
                .update(mapOf("avatarIndex" to avatarIndex, "avatarConfig" to avatarConfig)).await()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update user avatar in Firestore", e)
        }
    }

    /**
     * Update the current user's leaderboard entry based on local habit data.
     * Called after toggling completions so the leaderboard stays up-to-date.
     */
    suspend fun syncLeaderboard(
        habits: List<Habit>,
        logs: List<HabitLog> = emptyList(),
        milestones: List<StreakMilestone> = emptyList(),
        avatarIndex: Int = 1,
        avatarConfig: String = ""
    ) {
        val uid = getCurrentUserId() ?: return
        try {
            val userDoc = db.collection("users").document(uid).get().await()
            if (!userDoc.exists()) {
                Log.w(TAG, "User document not found for uid: $uid, skipping leaderboard sync")
                return
            }
            val displayName = userDoc.getString("displayName") ?: "Anonymous"
            val storedPhotoUrl = userDoc.getString("photoUrl") ?: ""
            val photoUrl = if (storedPhotoUrl.toIntOrNull() != null) storedPhotoUrl else avatarIndex.toString()

            val (overallCurrentStreak, overallBestStreak) = HabitRepository.calculateOverallDailyStreak(habits, logs)
            val currentStreak = if (habits.isNotEmpty()) overallCurrentStreak else 0
            val bestStreak = if (habits.isNotEmpty()) maxOf(overallBestStreak, habits.maxOfOrNull { it.bestStreak } ?: 0) else 0
            val totalCompletions = logs.size

            // Use ScoringEngine for multi-dimensional fair scoring calculation
            val breakdown = withContext(Dispatchers.Default) {
                ScoringEngine.calculateScore(habits, logs, milestones)
            }
            // firestore.rules rejects scores above 100000; clamp so the sync never fails silently.
            val score = breakdown.totalScore.coerceIn(0, MAX_LEADERBOARD_SCORE)

            val leaderboardData = hashMapOf(
                "userId" to uid,
                "displayName" to displayName,
                "photoUrl" to photoUrl,
                "avatar" to avatarConfig,
                "totalCompletions" to totalCompletions,
                "currentStreak" to currentStreak,
                "bestStreak" to bestStreak,
                "score" to score,
                "level" to breakdown.levelInfo.level,
                "levelTitle" to breakdown.levelInfo.title,
                "basePoints" to breakdown.basePoints,
                "streakSynergyPoints" to breakdown.streakSynergyPoints,
                "consistencyMultiplier" to breakdown.consistencyMultiplier,
                "perfectDayBonus" to breakdown.perfectDayBonus,
                "milestoneBonus" to breakdown.milestoneBonus,
                "lastUpdated" to System.currentTimeMillis()
            )
            db.collection("leaderboard").document(uid).set(leaderboardData).await()

            // Also update user profile stats
            val userUpdates = hashMapOf<String, Any>(
                "totalHabits" to habits.size,
                "currentStreak" to currentStreak,
                "bestStreak" to bestStreak,
                "totalCompletions" to totalCompletions,
                "score" to score,
                "level" to breakdown.levelInfo.level,
                "levelTitle" to breakdown.levelInfo.title
            )
            db.collection("users").document(uid).update(userUpdates).await()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to sync leaderboard", e)
        }
    }

    /**
     * Update the user's display name across user doc and leaderboard.
     */
    suspend fun updateDisplayName(newName: String) {
        val uid = getCurrentUserId() ?: return
        try {
            db.collection("users").document(uid)
                .update("displayName", newName).await()
            db.collection("leaderboard").document(uid)
                .update("displayName", newName).await()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to update display name", e)
        }
    }

    /**
     * Backups all user state (habits, logs, milestones, avatarIndex) to the cloud automatically.
     */
    suspend fun backupUserData(
        habits: List<Habit>,
        logs: List<HabitLog>,
        milestones: List<StreakMilestone>,
        avatarIndex: Int = 1,
        avatarConfig: String = "",
        progress: List<HabitProgress> = emptyList()
    ): Boolean {
        val uid = getCurrentUserId() ?: return false
        return try {
            val backup = CloudBackup(habits, logs, milestones, avatarIndex, avatarConfig, System.currentTimeMillis(), progress)
            db.collection("users").document(uid).collection("data").document("backup").set(backup).await()
            Log.d(TAG, "Successfully backed up user data")
            true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to backup user data", e)
            false
        }
    }

    /**
     * Asks the server (never the offline cache) for the user's backup, so that "there is no
     * backup" is not confused with "the backup could not be reached".
     */
    suspend fun restoreUserData(): CloudRestore {
        val uid = getCurrentUserId() ?: return CloudRestore.Failed
        return try {
            val doc = withTimeoutOrNull(RESTORE_TIMEOUT_MS) {
                db.collection("users").document(uid).collection("data").document("backup")
                    .get(Source.SERVER).await()
            }
            when {
                doc == null -> CloudRestore.Failed
                !doc.exists() -> CloudRestore.Missing
                else -> doc.toObject<CloudBackup>()?.let { CloudRestore.Found(it) } ?: CloudRestore.Failed
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to restore user data", e)
            CloudRestore.Failed
        }
    }
}

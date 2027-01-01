package com.example.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the cloud said when asked for the signed-in user's backup. */
sealed interface CloudRestore {
    data class Found(val backup: CloudBackup) : CloudRestore

    /** The server confirmed that this account has no backup yet. */
    data object Missing : CloudRestore

    /** No definite answer (offline, timeout, unreadable data). A backup may well exist. */
    data object Failed : CloudRestore
}

/**
 * Keeps an existing cloud backup from being overwritten by a phone that never loaded it.
 *
 * After a reinstall the local database is empty. Uploading from that state would replace the
 * user's whole history, so uploads stay blocked until the backup was loaded, the server
 * confirmed there is none, or this phone already holds the account's habits.
 */
class CloudBackupGuard {

    private val mutex = Mutex()

    @Volatile
    private var readyUid: String? = null

    fun canBackUp(uid: String?): Boolean = uid != null && uid == readyUid

    /** @return true once the account's data is on this phone and uploads are safe. */
    suspend fun prepare(
        uid: String,
        hasLocalHabits: suspend () -> Boolean,
        load: suspend () -> CloudRestore,
        apply: suspend (CloudBackup) -> Unit
    ): Boolean = mutex.withLock {
        if (readyUid == uid) return@withLock true
        readyUid = null
        if (!hasLocalHabits()) {
            when (val result = load()) {
                is CloudRestore.Found -> apply(result.backup)
                CloudRestore.Missing -> Unit
                CloudRestore.Failed -> return@withLock false
            }
        }
        readyUid = uid
        true
    }
}

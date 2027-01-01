package com.example

import com.example.data.CloudBackup
import com.example.data.CloudBackupGuard
import com.example.data.CloudRestore
import com.example.data.Habit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CloudBackupGuardTest {

    private val guard = CloudBackupGuard()
    private val oldBackup = CloudBackup(habits = listOf(habit("Read"), habit("Gym")))
    private val local = mutableListOf<Habit>()
    private var loads = 0

    private fun habit(name: String) =
        Habit(name = name, description = "", category = "Health", frequency = "daily", targetCount = 1)

    private suspend fun signIn(uid: String, answer: CloudRestore) = guard.prepare(
        uid = uid,
        hasLocalHabits = { local.isNotEmpty() },
        load = { loads++; answer },
        apply = { local.addAll(it.habits) }
    )

    @Test
    fun nothingCanBeUploadedBeforeSignInIsPrepared() {
        assertFalse(guard.canBackUp("a"))
        assertFalse(guard.canBackUp(null))
    }

    @Test
    fun failedLoadBlocksUploadsUntilARetrySucceeds() = runTest {
        assertFalse(signIn("a", CloudRestore.Failed))
        assertFalse(guard.canBackUp("a"))
        assertTrue(local.isEmpty())

        assertTrue(signIn("a", CloudRestore.Found(oldBackup)))
        assertTrue(guard.canBackUp("a"))
        assertEquals(oldBackup.habits, local)
    }

    @Test
    fun newAccountWithoutBackupCanUpload() = runTest {
        assertTrue(signIn("a", CloudRestore.Missing))
        assertTrue(guard.canBackUp("a"))
    }

    @Test
    fun existingLocalHabitsWorkOfflineWithoutAskingTheCloud() = runTest {
        local.add(habit("Read"))
        assertTrue(signIn("a", CloudRestore.Failed))
        assertTrue(guard.canBackUp("a"))
        assertEquals(0, loads)
    }

    @Test
    fun switchingAccountsBlocksBothUntilTheNewOneIsLoaded() = runTest {
        signIn("a", CloudRestore.Missing)
        assertFalse(signIn("b", CloudRestore.Failed))
        assertFalse(guard.canBackUp("a"))
        assertFalse(guard.canBackUp("b"))
    }

    @Test
    fun deletingEveryHabitDoesNotReloadTheOldBackupInTheSameSession() = runTest {
        signIn("a", CloudRestore.Found(oldBackup))
        local.clear()
        assertTrue(signIn("a", CloudRestore.Found(oldBackup)))
        assertTrue(local.isEmpty())
    }

    @Test
    fun failureWhileSavingTheBackupLocallyKeepsUploadsBlocked() = runTest {
        try {
            guard.prepare("a", { false }, { CloudRestore.Found(oldBackup) }, { error("disk full") })
            fail("expected the error to be passed on")
        } catch (_: IllegalStateException) {
        }
        assertFalse(guard.canBackUp("a"))
    }
}

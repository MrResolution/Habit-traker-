package com.example

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Without this permission Android 14 and newer deliver the reminders of a new installation up to an hour late. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 37], application = Application::class)
class ExactAlarmPermissionTest {

    @Test
    fun exactAlarmsComeWithTheInstallation() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()

        assertTrue(Manifest.permission.USE_EXACT_ALARM in permissions)
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.AppRoot
import com.example.ui.theme.MyApplicationTheme
import com.example.updater.UpdateDialog
import com.example.updater.UpdateInfo
import com.example.updater.UpdaterApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePreferences = remember { ThemePreferences.getInstance(context) }
            val currentThemeMode by themePreferences.themeMode.collectAsState()
            val isSystemDark = isSystemInDarkTheme()

            var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val retrofit = Retrofit.Builder()
                            .baseUrl("https://habit-tracker-8cb6b.web.app/")
                            .addConverterFactory(MoshiConverterFactory.create())
                            .build()
                        val updaterApi = retrofit.create(UpdaterApi::class.java)

                        val updateInfo = updaterApi.getUpdateInfo("https://habit-tracker-8cb6b.web.app/version.json")
                        if (updateInfo.versionCode > BuildConfig.VERSION_CODE) {
                            availableUpdate = updateInfo
                        }
                    }
                    com.example.receiver.IncompleteHabitsReceiver.scheduleEveningReminder(this@MainActivity)
                    com.example.receiver.LeaderboardReminderReceiver.scheduleWeeklyLeaderboardReminder(this@MainActivity)
                }
            }

            val darkTheme = when (currentThemeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.AUTO -> isSystemDark
            }

            MyApplicationTheme(darkTheme = darkTheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AppRoot(themePreferences)

                    availableUpdate?.let { updateInfo ->
                        UpdateDialog(
                            updateInfo = updateInfo,
                            onDismiss = { availableUpdate = null }
                        )
                    }
                }
            }
        }
    }
}

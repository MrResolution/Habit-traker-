package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.AuthState
import com.example.ui.AuthViewModel
import com.example.ui.HabitViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainDashboard
import com.example.ui.screens.OnboardingResult
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RestoreFailedScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.updater.UpdateDialog
import com.example.updater.UpdateInfo
import com.example.updater.UpdaterApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
                val authViewModel: AuthViewModel = viewModel()
                val habitViewModel: HabitViewModel = viewModel()

                val authState by authViewModel.authState.collectAsState()
                val isOnboardingComplete by themePreferences.isOnboardingComplete.collectAsState()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    when (authState) {
                        is AuthState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                        is AuthState.NeedsRegistration -> {
                            AuthScreen(viewModel = authViewModel, isRegistration = true)
                        }
                        is AuthState.NeedsLogin -> {
                            AuthScreen(viewModel = authViewModel, isRegistration = false)
                        }
                        is AuthState.Authenticated -> {
                            val user = (authState as AuthState.Authenticated).user

                            // Always wait for the account's local data to be prepared before showing
                            // the dashboard, so a previous account's habits are never displayed.
                            var preparing by remember(user.uid) { mutableStateOf(true) }
                            var restoreFailed by remember(user.uid) { mutableStateOf(false) }
                            var attempt by remember(user.uid) { mutableStateOf(0) }
                            val coroutineScope = rememberCoroutineScope()

                            LaunchedEffect(user.uid, attempt) {
                                val preparation = habitViewModel.onUserSignedIn(user.uid)
                                if (preparation.switchedAccount) {
                                    // Onboarding state belonged to the previous account.
                                    themePreferences.setOnboardingComplete(false)
                                }
                                if (preparation.dataReady && !themePreferences.isOnboardingComplete.value) {
                                    val isCompleteInCloud = authViewModel.checkIsOnboardingComplete()
                                    if (isCompleteInCloud) {
                                        themePreferences.setOnboardingComplete(true)
                                    }
                                }
                                restoreFailed = !preparation.dataReady
                                preparing = false
                            }

                            if (preparing) {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                            } else if (restoreFailed) {
                                // Never show an empty dashboard here: it looks like the habits are gone.
                                RestoreFailedScreen(
                                    onRetry = {
                                        preparing = true
                                        attempt++
                                    },
                                    onLogout = { authViewModel.logout() }
                                )
                            } else if (!isOnboardingComplete) {
                                val isGoogleUser = user.providerData.any { it.providerId == "google.com" }
                                OnboardingScreen(
                                    initialDisplayName = user.displayName ?: "",
                                    isGoogleUser = isGoogleUser,
                                    onComplete = { result: OnboardingResult ->
                                        themePreferences.setGender(result.gender)
                                        themePreferences.setProfession(result.profession)
                                        themePreferences.setAvatarIndex(result.avatarIndex)

                                        result.selectedHabits.forEach { habitName ->
                                            habitViewModel.addHabit(
                                                name = habitName,
                                                description = "Auto-created during onboarding",
                                                category = result.profession,
                                                frequency = "daily",
                                                targetCount = 1,
                                                reminderTime = null,
                                                isNotificationEnabled = false
                                            )
                                        }

                                        coroutineScope.launch {
                                            if (isGoogleUser && result.displayName.isNotBlank() && result.displayName != user.displayName) {
                                                authViewModel.updateDisplayName(result.displayName)
                                            }
                                            authViewModel.markOnboardingComplete()
                                            themePreferences.setOnboardingComplete(true)
                                        }
                                    }
                                )
                            } else {
                                MainDashboard(
                                    viewModel = habitViewModel,
                                    modifier = Modifier.fillMaxSize(),
                                    onLogout = { authViewModel.logout() },
                                    userName = user.displayName ?: "User",
                                    themePreferences = themePreferences
                                )
                            }
                        }
                    }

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

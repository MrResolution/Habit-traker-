package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.StarterHabit
import com.example.data.ThemePreferences
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainDashboard
import com.example.ui.screens.OnboardingResult
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OnboardingStep
import com.example.ui.screens.RestoreFailedScreen
import com.example.ui.screens.findActivity
import kotlinx.coroutines.launch

/** Decides between the onboarding, signing in and the dashboard. An account is never required. */
@Composable
fun AppRoot(themePreferences: ThemePreferences, modifier: Modifier = Modifier) {
    val authViewModel: AuthViewModel = viewModel()
    val habitViewModel: HabitViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val authState by authViewModel.authState.collectAsState()
    val isOnboardingComplete by themePreferences.isOnboardingComplete.collectAsState()
    val isGuest by themePreferences.isGuest.collectAsState()
    val chosenName by themePreferences.displayName.collectAsState()

    // Held here because signing in half-way through swaps the screens around the onboarding.
    var step by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }
    var starter by rememberSaveable { mutableStateOf(StarterHabit.WATER) }
    var isStarterDone by rememberSaveable { mutableStateOf(false) }
    var hasStarter by rememberSaveable { mutableStateOf(false) }
    var isAuthOpen by rememberSaveable { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun complete(result: OnboardingResult, isSignedIn: Boolean) {
        scope.launch {
            themePreferences.setDisplayName(result.displayName)
            habitViewModel.updateAvatarConfig(result.avatar)
            habitViewModel.setStarterReminder(result.starter, result.reminderTime)
            if (isSignedIn) {
                if (result.joinsLeaderboard) habitViewModel.setOnLeaderboard(true)
            } else {
                themePreferences.setGuest(true)
            }
            // Shows the dashboard, so it comes before anything that waits for the network.
            themePreferences.setOnboardingComplete(true)
            if (isSignedIn) {
                authViewModel.markOnboardingComplete()
                if (result.displayName.isNotBlank()) authViewModel.updateDisplayName(result.displayName)
            }
        }
    }

    @Composable
    fun Onboarding(isSignedIn: Boolean, accountName: String) {
        val isSigningIn by authViewModel.isLoading.collectAsState()
        val signInError by authViewModel.loginError.collectAsState()
        val leaders by habitViewModel.leaderboardEntries.collectAsState()
        val score by habitViewModel.scoreBreakdown.collectAsState()
        val isSoundEnabled by themePreferences.isSoundEnabled.collectAsState()
        OnboardingScreen(
            step = step,
            onStep = { step = it },
            starter = starter,
            onStarterPicked = { if (it != starter) { starter = it; isStarterDone = false } },
            isStarterDone = isStarterDone,
            onStarter = { habit, isDone ->
                hasStarter = true
                isStarterDone = isStarterDone || isDone
                scope.launch { habitViewModel.addStarterHabit(habit, isDone) }
            },
            isSignedIn = isSignedIn,
            initialName = accountName,
            isSigningIn = isSigningIn,
            signInError = signInError,
            onGoogle = { context.findActivity()?.let(authViewModel::signInWithGoogle) },
            onEmail = { authViewModel.switchToRegister(); isAuthOpen = true },
            onHaveAccount = { authViewModel.switchToLogin(); isAuthOpen = true },
            onAskForNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onComplete = { complete(it, isSignedIn) },
            leaders = leaders,
            score = score.totalScore,
            isSoundEnabled = isSoundEnabled
        )
    }

    Box(modifier.fillMaxSize()) {
        when (val state = authState) {
            AuthState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            AuthState.NeedsLogin, AuthState.NeedsRegistration -> when {
                isAuthOpen || (isOnboardingComplete && !isGuest) -> {
                    // Registered below the sign-up form's own handler, which leads back to the login first.
                    BackHandler(enabled = isAuthOpen) { isAuthOpen = false }
                    AuthScreen(viewModel = authViewModel, isRegistration = state is AuthState.NeedsRegistration)
                }
                isGuest && isOnboardingComplete -> MainDashboard(
                    viewModel = habitViewModel,
                    modifier = Modifier.fillMaxSize(),
                    userName = chosenName,
                    themePreferences = themePreferences,
                    onSignIn = { authViewModel.switchToRegister(); isAuthOpen = true }
                )
                else -> Onboarding(isSignedIn = false, accountName = "")
            }

            is AuthState.Authenticated -> {
                val user = state.user

                // Always wait for the account's local data to be prepared before showing
                // the dashboard, so a previous account's habits are never displayed.
                var isPreparing by remember(user.uid) { mutableStateOf(true) }
                var hasRestoreFailed by remember(user.uid) { mutableStateOf(false) }
                var attempt by remember(user.uid) { mutableIntStateOf(0) }

                LaunchedEffect(user.uid, attempt) {
                    isAuthOpen = false
                    val preparation = habitViewModel.onUserSignedIn(user.uid)
                    if (preparation.switchedAccount) {
                        // Onboarding state belonged to the previous account.
                        themePreferences.setOnboardingComplete(false)
                        hasStarter = false
                        isStarterDone = false
                    }
                    if (preparation.dataReady) {
                        themePreferences.setGuest(false)
                        val profile = if (!themePreferences.isOnboardingComplete.value || preparation.wasGuest) authViewModel.loadProfile() else null
                        if (profile?.isOnboardingComplete == true) {
                            // An account that was set up before, on this phone or another one
                            if (profile.displayName.isNotBlank()) themePreferences.setDisplayName(profile.displayName)
                            themePreferences.setOnLeaderboard(profile.isOnLeaderboard)
                            themePreferences.setOnboardingComplete(true)
                        } else if (themePreferences.isOnboardingComplete.value) {
                            // A guest who was set up here now has an account
                            if (profile != null) launch {
                                authViewModel.markOnboardingComplete()
                                themePreferences.displayName.value.takeIf { it.isNotBlank() }?.let { authViewModel.updateDisplayName(it) }
                            }
                        } else if (step < OnboardingStep.NAME) {
                            step = if (hasStarter) OnboardingStep.NAME else OnboardingStep.PICK
                        }
                    }
                    hasRestoreFailed = !preparation.dataReady
                    isPreparing = false
                }

                when {
                    isPreparing -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    // Never show an empty dashboard here: it looks like the habits are gone.
                    hasRestoreFailed -> RestoreFailedScreen(
                        onRetry = {
                            isPreparing = true
                            attempt++
                        },
                        onLogout = { authViewModel.logout() }
                    )
                    !isOnboardingComplete -> Onboarding(isSignedIn = true, accountName = user.displayName.orEmpty())
                    else -> MainDashboard(
                        viewModel = habitViewModel,
                        modifier = Modifier.fillMaxSize(),
                        onLogout = { authViewModel.logout() },
                        userName = chosenName.ifBlank { user.displayName.orEmpty() },
                        themePreferences = themePreferences
                    )
                }
            }
        }
    }
}

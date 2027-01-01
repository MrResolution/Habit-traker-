package com.example

import android.app.Application
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.StarterHabit
import com.example.ui.screens.OnboardingResult
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OnboardingStep
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 37], application = Application::class, qualifiers = "w400dp-h850dp")
class OnboardingScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var step by mutableStateOf(OnboardingStep.WELCOME)
    private var starter by mutableStateOf(StarterHabit.WATER)
    private var isDone by mutableStateOf(false)
    private var isSignedIn by mutableStateOf(false)
    private val saved = mutableListOf<Pair<StarterHabit, Boolean>>()
    private var result: OnboardingResult? = null
    private var notificationRequests = 0
    private var isShown by mutableStateOf(true)

    @Before
    fun setUp() {
        // Without animations there is no full-screen fox, which needs a real video player.
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Application>().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f
        )
        rule.setContent {
            MyApplicationTheme(darkTheme = true) { if (isShown) OnboardingScreen(
                step = step, onStep = { step = it },
                starter = starter, onStarterPicked = { starter = it },
                isStarterDone = isDone, onStarter = { habit, done -> saved += habit to done; isDone = done },
                isSignedIn = isSignedIn, initialName = "", isSigningIn = false, signInError = null,
                onGoogle = { isSignedIn = true; step = OnboardingStep.NAME }, onEmail = {}, onHaveAccount = {},
                onAskForNotifications = { notificationRequests++ }, onComplete = { result = it }
            ) }
        }
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()

    @Test
    fun withoutAnAccountTheLeaderboardIsNotOffered() {
        tap("Choose a habit")
        rule.onNodeWithTag("starter_read").performScrollTo().performClick()
        tap("Start with reading")
        rule.onNodeWithTag("starter_done").performScrollTo().performClick()
        tap("Keep my streak")
        tap("Not now")
        rule.onNodeWithTag("onboarding_name").performScrollTo().performTextInput("Maya")
        tap("Call me Maya")
        rule.onNodeWithTag("look_3").performScrollTo().performClick()
        tap("This is me")
        tap("No reminders")

        rule.waitForIdle()
        assertEquals(listOf(StarterHabit.READ to true), saved)
        with(result!!) {
            assertEquals("Maya", displayName)
            assertEquals(StarterHabit.READ, starter)
            assertEquals(1, avatar.accessory)
            assertNull(reminderTime)
            assertFalse(joinsLeaderboard)
        }
        assertEquals(0, notificationRequests)
    }

    @Test
    fun theStatusBarCanBeReadOnADarkPhoneToo() {
        fun areIconsDark(): Boolean {
            rule.waitForIdle()
            return with(rule.activity.window) { WindowCompat.getInsetsController(this, decorView) }.isAppearanceLightStatusBars
        }

        assertTrue(areIconsDark()) // on a light page
        step = OnboardingStep.WIN
        assertFalse(areIconsDark()) // on purple
        step = OnboardingStep.NAME
        assertTrue(areIconsDark())
        isShown = false
        assertFalse(areIconsDark()) // the dashboard's own, in the dark theme
    }

    @Test
    fun withAnAccountTheUserChoosesToJoinTheLeaderboard() {
        tap("Choose a habit")
        tap("Start with water")
        rule.onNodeWithTag("starter_done").performScrollTo().performClick()
        tap("Keep my streak")
        tap("Continue with Google")
        tap("Skip for now")
        tap("This is me")
        rule.onNodeWithText("At lunch").performScrollTo().performClick()
        rule.onNodeWithText("Remind me at", substring = true).performClick()
        assertNull(result)
        tap("Join the leaderboard")

        rule.waitForIdle()
        assertEquals("12:30", result!!.reminderTime)
        assertTrue(result!!.joinsLeaderboard)
        assertEquals(1, notificationRequests)
    }

    @Test
    fun sleepIsAddedForTonightInsteadOfDone() {
        tap("Choose a habit")
        rule.onNodeWithTag("starter_sleep").performScrollTo().performClick()
        tap("Start with sleep")
        tap("Add it for tonight")

        rule.onNodeWithText("Save your habit").assertExists()
        assertEquals(listOf(StarterHabit.SLEEP to false), saved)
    }
}

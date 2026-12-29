package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.Habit
import com.example.data.HabitGoal
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.avatar.AvatarView

/** The user, their habits, and how the app looks and sounds. A habit opens its own page. */
@Composable
fun SettingsTab(
    habits: ImmutableListWrapper<Habit>,
    themePreferences: ThemePreferences,
    userName: String,
    onOpenProfile: () -> Unit,
    onOpenHabit: (Habit) -> Unit,
    onAddHabit: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onSignIn: (() -> Unit)? = null, // set without an account
    isOnLeaderboard: Boolean = false,
    onLeaderboardChoice: ((Boolean) -> Unit)? = null // null without an account
) = LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("settings_list").padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
) {
    item(key = "profile") { Profile(themePreferences, userName, onOpenProfile, onSignIn) }

    item(key = "habits") {
        Titled("Your habits") {
            habits.forEach { habit ->
                HabitRow(habit) { onOpenHabit(habit) }
                RowDivider(6)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onAddHabit)
                    .testTag("settings_add_habit").heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
                Text("Add a habit", Modifier.padding(start = 13.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = accent())
            }
        }
    }

    item(key = "look") {
        val mode by themePreferences.themeMode.collectAsState()
        val isSoundEnabled by themePreferences.isSoundEnabled.collectAsState()
        val isCelebrationEnabled by themePreferences.isCelebrationEnabled.collectAsState()
        Titled("Look and sound") {
            Choice(
                listOf(ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark", ThemeMode.AUTO to "Automatic"), mode, "theme", themePreferences::setThemeMode
            )
            RowDivider()
            SwitchRow(
                Icons.AutoMirrored.Rounded.VolumeUp, "Sounds", "When you tick something off",
                isSoundEnabled, "sfx_toggle_switch", themePreferences::setSoundEnabled
            )
            RowDivider(6)
            SwitchRow(
                Icons.Rounded.Pets, "Fox celebrations", "The fox fills the screen when you finish",
                isCelebrationEnabled, "celebration_toggle_switch", themePreferences::setCelebrationEnabled
            )
        }
    }

    if (onLeaderboardChoice != null) item(key = "sharing") {
        Titled("Sharing") {
            SwitchRow(
                Icons.Rounded.EmojiEvents, "Show me on the board",
                "Others see your name, look, streak and points. Never your habits.",
                isOnLeaderboard, "leaderboard_toggle_switch", onLeaderboardChoice
            )
        }
    }

    item(key = "about") {
        Titled("About") {
            LinkRow(Icons.Rounded.Lock, "Privacy policy", null, "privacy_policy", onPrivacyPolicy)
            RowDivider(6)
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
                RowTexts("Version ${BuildConfig.VERSION_NAME}", "The app tells you when there is a new one", Modifier.padding(start = 13.dp))
            }
        }
    }
}

@Composable
private fun Profile(themePreferences: ThemePreferences, userName: String, onOpen: () -> Unit, onSignIn: (() -> Unit)?) = Column(
    Modifier.fillMaxWidth().clip(PanelShape).background(FoxPurple)
) {
    val avatar by themePreferences.avatarConfig.collectAsState()
    val avatarIndex by themePreferences.selectedAvatarIndex.collectAsState()
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).testTag("settings_profile").padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarView(encodedConfig = avatar, legacyIndex = avatarIndex, size = 64.dp, contentDescription = null)
        Column(Modifier.weight(1f).padding(horizontal = 15.dp)) {
            Text(userName.ifBlank { "You" }, style = PanelTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (onSignIn == null) "Your look and account" else "Your habits are only on this phone.", fontSize = 15.sp, lineHeight = 20.sp, color = OnFox)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = OnFox)
    }
    if (onSignIn != null) BigButton(
        "Keep them safe with an account", "settings_sign_in", onSignIn, Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp), ground = Color.White, ink = FoxPurple
    )
}

@Composable
private fun HabitRow(habit: Habit, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Change this habit", onClick = onClick)
        .testTag("edit_habit_${habit.id}").heightIn(min = 54.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    HabitIcon(habit)
    RowTexts(habit.name, habitSummary(habit), Modifier.weight(1f).padding(horizontal = 13.dp))
    Chevron()
}

/** "5 glasses, 8:00 AM" */
internal fun habitSummary(habit: Habit): String {
    val often = if (habit.frequency.equals("Weekly", ignoreCase = true)) "Once a week" else null
    val what = listOfNotNull(HabitGoal.of(habit)?.total(), often).joinToString(", ").ifEmpty { "Every day" }
    return "$what, " + (if (habit.isNotificationEnabled) reminderText(habit.reminderTime) else "").ifEmpty { "no reminder" }
}

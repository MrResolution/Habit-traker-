package com.example.ui.screens

import android.app.Activity
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.data.AvatarConfig
import com.example.data.HabitActivity
import com.example.data.LeaderboardEntry
import com.example.data.ScoringEngine
import com.example.data.StarterHabit
import com.example.ui.HabitCelebration
import com.example.ui.avatar.AvatarEditorScreen
import com.example.ui.avatar.AvatarView
import com.example.ui.celebration.FoxCelebrationOverlay
import com.example.ui.celebration.areAnimationsEnabled
import java.util.Calendar

/** WELCOME to SAVE happen before there is an account, the others after it (or after "Not now"). */
enum class OnboardingStep { WELCOME, PICK, DO, WIN, SAVE, NAME, AVATAR, REMINDER, LEADERBOARD }

data class OnboardingResult(
    val displayName: String,
    val avatar: AvatarConfig,
    val starter: StarterHabit,
    val reminderTime: String?, // as in Habit.reminderTime, null for none
    val joinsLeaderboard: Boolean
)

private val Ink = Color(0xFF1B1026)
private val Soft = Color(0xFF5B5068)
private val Violet = Color(0xFF7C3AED)
private val Lilac = Color(0xFFF1E8F6)
private val Peach = Color(0xFFF8E9DC)

// The file is a variable font that is thin unless told otherwise.
@OptIn(ExperimentalTextApi::class)
internal val HeadlineFont = FontFamily(
    Font(R.font.figtree_bold, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(800)))
)
private val Headline = TextStyle(
    fontFamily = HeadlineFont, fontWeight = FontWeight.Bold, fontSize = 31.sp, lineHeight = 37.sp, color = Ink
)
private val Body = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, color = Soft)

private class StarterLook(
    val icon: ImageVector,
    val ground: Color,
    val ink: Color,
    val label: String,
    val start: String,
    val instruction: String,
    @DrawableRes val fox: Int,
    val activity: HabitActivity
)

private fun lookOf(starter: StarterHabit) = when (starter) {
    StarterHabit.WATER -> StarterLook(
        Icons.Rounded.WaterDrop, Color(0xFFDDF1FD), Color(0xFF0B5F92), "Drink water", "Start with water",
        "Drink a glass of water, then tap this one", R.drawable.fox_large_drink, HabitActivity.WATER
    )
    StarterHabit.READ -> StarterLook(
        Icons.AutoMirrored.Rounded.MenuBook, Color(0xFFFDEBD3), Color(0xFF8F3F06), "Read", "Start with reading",
        "Read five pages, then tap the book", R.drawable.fox_large_read, HabitActivity.READING
    )
    StarterHabit.MOVE -> StarterLook(
        Icons.AutoMirrored.Rounded.DirectionsWalk, Color(0xFFD9F5EC), Color(0xFF0A6452), "Walk", "Start with a walk",
        "Walk for ten minutes, then tap here", R.drawable.fox_large_run, HabitActivity.RUNNING
    )
    StarterHabit.MEDITATE -> StarterLook(
        Icons.Rounded.SelfImprovement, Color(0xFFEBE3FD), Color(0xFF5B21B6), "Meditate", "Start with meditation",
        "Breathe calmly for three minutes, then tap here", R.drawable.fox_large_calm, HabitActivity.MEDITATION
    )
    StarterHabit.SLEEP -> StarterLook(
        Icons.Rounded.Bedtime, Color(0xFFE0E4F8), Color(0xFF3A4796), "Sleep well", "Start with sleep",
        "This one is for tonight", R.drawable.fox_large_calm, HabitActivity.SLEEP
    )
    StarterHabit.STUDY -> StarterLook(
        Icons.Rounded.Create, Color(0xFFFCE1E7), Color(0xFFA31A3E), "Study", "Start with studying",
        "Study for 25 minutes, then tap here", R.drawable.fox_large_wink, HabitActivity.STUDY
    )
}

/** Eight people to start from; the avatar editor can make any other. */
internal val StarterAvatars = listOf(
    AvatarConfig(head = 1, eyes = 1, brows = 1, mouth = 1, hair = 7, outfit = 1, skinTone = 2, outfitColor = 3, background = 4),
    AvatarConfig(head = 2, eyes = 2, brows = 2, mouth = 2, hair = 1, outfit = 2, skinTone = 5, outfitColor = 5, background = 3),
    AvatarConfig(head = 3, eyes = 1, brows = 1, mouth = 3, hair = 2, outfit = 3, accessory = 1, skinTone = 3, hairColor = 3, background = 1),
    AvatarConfig(head = 1, eyes = 2, brows = 1, mouth = 4, hair = 4, facialHair = 1, outfit = 4, skinTone = 6, outfitColor = 2, background = 2),
    AvatarConfig(head = 2, eyes = 1, brows = 2, mouth = 1, hair = 5, outfit = 5, skinTone = 1, hairColor = 1, outfitColor = 1, background = 5),
    AvatarConfig(head = 3, eyes = 2, brows = 2, mouth = 2, hair = 3, outfit = 6, skinTone = 4, hairColor = 3, outfitColor = 4, background = 0),
    AvatarConfig(head = 1, eyes = 1, brows = 2, mouth = 1, hair = 8, outfit = 1, accessory = 2, skinTone = 7, outfitColor = 6, background = 1),
    AvatarConfig(head = 2, eyes = 2, brows = 1, mouth = 3, hair = 6, outfit = 3, skinTone = 2, hairColor = 5, outfitColor = 7, background = 3)
)

/**
 * The first minutes: do one small habit, see the fox, then keep it (with an account or without one)
 * and make the app one's own.
 *
 * The caller holds [step], [starter] and [isStarterDone], because signing in happens half-way and
 * replaces everything around this screen.
 *
 * @param onStarter saves the habit; the flag says whether it was done just now
 */
@Composable
fun OnboardingScreen(
    step: OnboardingStep,
    onStep: (OnboardingStep) -> Unit,
    starter: StarterHabit,
    onStarterPicked: (StarterHabit) -> Unit,
    isStarterDone: Boolean,
    onStarter: (StarterHabit, Boolean) -> Unit,
    isSignedIn: Boolean,
    initialName: String,
    isSigningIn: Boolean,
    signInError: String?,
    onGoogle: () -> Unit,
    onEmail: () -> Unit,
    onHaveAccount: () -> Unit,
    onAskForNotifications: () -> Unit,
    onComplete: (OnboardingResult) -> Unit,
    leaders: List<LeaderboardEntry> = emptyList(),
    score: Int = 0,
    isSoundEnabled: Boolean = true
) {
    val context = LocalContext.current
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var avatar by rememberSaveable { mutableStateOf(StarterAvatars[1].encode()) }
    var isEditingAvatar by rememberSaveable { mutableStateOf(false) }
    var reminderTime by rememberSaveable { mutableStateOf<String?>(null) }
    var celebration by remember { mutableStateOf<HabitCelebration?>(null) }

    val config = AvatarConfig.decode(avatar) ?: StarterAvatars[1]
    val afterLogin = if (isSignedIn) 4 else 3
    val points = remember(starter) { ScoringEngine.pointsPerCompletion(starter.toHabit()) }

    fun finish(joins: Boolean, time: String? = reminderTime) =
        onComplete(OnboardingResult(name.trim(), config, starter, time, joins))

    fun afterReminder(time: String?) {
        reminderTime = time
        if (time != null) onAskForNotifications()
        if (isSignedIn) onStep(OnboardingStep.LEADERBOARD) else finish(joins = false, time = time)
    }

    val previous: OnboardingStep? = when (step) {
        OnboardingStep.WELCOME, OnboardingStep.WIN -> null
        OnboardingStep.PICK -> if (isSignedIn) null else OnboardingStep.WELCOME
        OnboardingStep.DO -> OnboardingStep.PICK
        OnboardingStep.SAVE -> if (isStarterDone) OnboardingStep.WIN else OnboardingStep.DO
        OnboardingStep.NAME -> if (isSignedIn) null else OnboardingStep.SAVE
        OnboardingStep.AVATAR -> OnboardingStep.NAME
        OnboardingStep.REMINDER -> OnboardingStep.AVATAR
        OnboardingStep.LEADERBOARD -> OnboardingStep.REMINDER
    }
    val goBack = { previous?.let(onStep); Unit }
    BackHandler(enabled = previous != null && !isEditingAvatar, onBack = goBack)

    // The onboarding is always light, whatever the app's theme is.
    MaterialTheme(colorScheme = lightColorScheme(primary = Violet)) {
        StatusBarIcons(areDark = step != OnboardingStep.WIN)
        KeyboardBelowContent()
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (fadeIn(tween(240)) + slideInHorizontally(tween(300)) { it / 8 * direction }) togetherWith
                    (fadeOut(tween(160)) + slideOutHorizontally(tween(240)) { -it / 8 * direction })
            },
            label = "onboarding"
        ) { shown ->
            when (shown) {
                OnboardingStep.WELCOME -> Welcome(onStart = { onStep(OnboardingStep.PICK) }, onHaveAccount = onHaveAccount)
                OnboardingStep.PICK -> Pick(starter, onStarterPicked, previous?.let { goBack }) { onStep(OnboardingStep.DO) }
                OnboardingStep.DO -> DoIt(
                    starter = starter,
                    onBack = goBack,
                    onDone = {
                        onStarter(starter, true)
                        if (areAnimationsEnabled(context)) {
                            celebration = HabitCelebration(
                                habitId = 0, activity = lookOf(starter).activity, points = points,
                                previousStreak = 0, streak = 1, isWeekly = false, isPerfectDay = false
                            )
                        }
                        onStep(OnboardingStep.WIN)
                    },
                    onLater = {
                        onStarter(starter, false)
                        onStep(if (isSignedIn) OnboardingStep.NAME else OnboardingStep.SAVE)
                    }
                )
                OnboardingStep.WIN -> Win(starter, points) {
                    onStep(if (isSignedIn) OnboardingStep.NAME else OnboardingStep.SAVE)
                }
                OnboardingStep.SAVE -> Save(
                    starter, isStarterDone, isSigningIn, signInError, goBack, onGoogle, onEmail,
                    onNotNow = { onStep(OnboardingStep.NAME) }
                )
                OnboardingStep.NAME -> Name(name, { name = it.take(MAX_NAME) }, afterLogin, previous?.let { goBack }) {
                    onStep(OnboardingStep.AVATAR)
                }
                OnboardingStep.AVATAR -> Avatar(
                    config, { avatar = it.encode() }, { isEditingAvatar = true }, afterLogin, goBack
                ) { onStep(OnboardingStep.REMINDER) }
                OnboardingStep.REMINDER -> Reminder(starter, afterLogin, goBack, ::afterReminder)
                OnboardingStep.LEADERBOARD -> Leaderboard(
                    name.trim(), avatar, score, leaders, afterLogin, goBack, onAnswer = { finish(joins = it) }
                )
            }
        }

        if (isEditingAvatar) {
            AvatarEditorScreen(
                initial = config,
                onSave = { avatar = it.encode(); isEditingAvatar = false },
                onDismiss = { isEditingAvatar = false }
            )
        }
        celebration?.let {
            FoxCelebrationOverlay(it, origin = null, isSoundEnabled = isSoundEnabled, onFinished = { celebration = null })
        }
    }
}

private const val MAX_NAME = 20

// ─── The steps ──────────────────────────────────────────────────────────

@Composable
private fun Welcome(onStart: () -> Unit, onHaveAccount: () -> Unit) = Page(
    ground = Lilac,
    actions = {
        MainButton("Choose a habit", onStart)
        QuietButton("I already have an account", onHaveAccount)
    }
) {
    Spacer(Modifier.weight(1f))
    Fox(R.drawable.fox_large_hello, 310.dp)
    Spacer(Modifier.weight(1f))
    Title("Start with one small habit", Headline.copy(fontSize = 37.sp, lineHeight = 43.sp))
    Spacer(Modifier.height(12.dp))
    Text("Try it right now. You can make an account after.", style = Body)
}

@Composable
private fun Pick(selected: StarterHabit, onPick: (StarterHabit) -> Unit, onBack: (() -> Unit)?, onNext: () -> Unit) = Page(
    ground = Color.White,
    onBack = onBack,
    bar = { Progress(1, 4) },
    actions = { MainButton(lookOf(selected).start, onNext) }
) {
    Title("Which one could you do today?")
    Spacer(Modifier.height(8.dp))
    Text("Just one for now. You can add more later.", style = Body)
    Spacer(Modifier.height(20.dp))
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StarterHabit.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { starter -> StarterTile(starter, starter == selected, Modifier.weight(1f)) { onPick(starter) } }
            }
        }
    }
}

@Composable
private fun StarterTile(starter: StarterHabit, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = lookOf(starter)
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .heightIn(min = 126.dp)
            .clip(shape)
            .background(look.ground)
            .border(3.dp, if (isSelected) Violet else Color.Transparent, shape)
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .testTag("starter_${starter.name.lowercase()}")
            .padding(16.dp)
    ) {
        Column {
            Icon(look.icon, contentDescription = null, tint = look.ink, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(18.dp))
            Text(look.label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(starter.amount, fontSize = 14.sp, color = Color(0xFF4A4057))
        }
        if (isSelected) CheckBadge(28.dp, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun DoIt(starter: StarterHabit, onBack: () -> Unit, onDone: () -> Unit, onLater: () -> Unit) {
    val look = lookOf(starter)
    Page(
        ground = look.ground,
        onBack = onBack,
        bar = { Progress(2, 4, look.ink) },
        actions = {
            if (starter.isForTonight) MainButton("Add it for tonight", onLater)
            else QuietButton("I’ll do it later", onLater, look.ink)
        }
    ) {
        Title(look.instruction)
        if (starter.isForTonight) {
            Spacer(Modifier.height(8.dp))
            Text("Tap Good night when you go to bed. The fox will be there in the morning.", style = Body, color = Ink)
        }
        Spacer(Modifier.weight(1f))
        when {
            starter.isForTonight -> Fox(R.drawable.fox_large_calm, 270.dp)
            starter == StarterHabit.WATER -> Glass(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(role = Role.Button, onClickLabel = "I drank it", onClick = onDone)
                    .testTag("starter_done")
                    .semantics { contentDescription = "Glass of water" }
            )
            else -> Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(220.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(role = Role.Button, onClickLabel = "I did it", onClick = onDone)
                    .testTag("starter_done"),
                contentAlignment = Alignment.Center
            ) {
                Icon(look.icon, contentDescription = look.label, tint = look.ink, modifier = Modifier.size(110.dp))
            }
        }
        if (!starter.isForTonight) {
            Spacer(Modifier.height(18.dp))
            Text(
                if (starter == StarterHabit.WATER) "Tap when it’s empty" else "Tap when you’re done",
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = look.ink
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun Win(starter: StarterHabit, points: Int, onNext: () -> Unit) = Page(
    ground = FoxPurple,
    actions = { MainButton("Keep my streak", onNext, Color.White, Color(0xFF4A1259)) }
) {
    Spacer(Modifier.weight(1f))
    Fox(lookOf(starter).fox, 290.dp)
    Spacer(Modifier.height(24.dp))
    Title("First one done!", Headline.copy(fontSize = 37.sp, lineHeight = 43.sp, color = Color.White), isCentred = true)
    Spacer(Modifier.height(8.dp))
    Text(
        "That’s all a habit is. Come back tomorrow for day two.", Modifier.fillMaxWidth(),
        style = Body, color = Color(0xFFF3E6F7), textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat("+$points", "points", Modifier.weight(1f))
        Stat("1", "day streak", Modifier.weight(1f))
    }
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(6) { day ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(if (day == 0) FoxOrange else FoxPurpleDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Pets, null, tint = if (day == 0) Color.White else Color(0xFF8E5A9C), modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.height(5.dp))
                Text(if (day == 0) "Today" else "Day ${day + 1}", fontSize = 13.sp, color = Color(0xFFEBD9F1))
            }
        }
    }
    Spacer(Modifier.weight(1f))
}

@Composable
private fun Stat(value: String, unit: String, modifier: Modifier) = Column(
    modifier.clip(RoundedCornerShape(20.dp)).background(FoxPurpleDark).padding(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Text(value, style = Headline, color = Color.White)
    Text(unit, fontSize = 14.sp, color = Color(0xFFEBD9F1))
}

@Composable
private fun Save(
    starter: StarterHabit,
    isDone: Boolean,
    isSigningIn: Boolean,
    error: String?,
    onBack: () -> Unit,
    onGoogle: () -> Unit,
    onEmail: () -> Unit,
    onNotNow: () -> Unit
) = Page(
    ground = Lilac,
    onBack = onBack,
    actions = {
        if (error != null) {
            Text(
                error, Modifier.fillMaxWidth().padding(bottom = 12.dp), textAlign = TextAlign.Center,
                fontSize = 15.sp, color = MaterialTheme.colorScheme.error
            )
        }
        OutlinedButton(
            onClick = onGoogle, enabled = !isSigningIn, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = ButtonShape, border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFFCFC6D8)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Ink)
        ) {
            if (isSigningIn) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
            else {
                Image(painterResource(R.drawable.ic_google), null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                ButtonText("Continue with Google")
            }
        }
        Spacer(Modifier.height(12.dp))
        MainButton("Use email", onEmail, icon = Icons.Rounded.Email, isEnabled = !isSigningIn)
        QuietButton("Not now", onNotNow, isEnabled = !isSigningIn)
    }
) {
    val look = lookOf(starter)
    Spacer(Modifier.weight(1f))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(look.ground), contentAlignment = Alignment.Center) {
            Icon(look.icon, contentDescription = null, tint = look.ink, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(starter.habitName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(
                if (isDone) "Done today, 1 day streak" else if (starter.isForTonight) "Starts tonight" else "${starter.amount} today",
                fontSize = 15.sp, color = Soft
            )
        }
        if (isDone) CheckBadge(32.dp)
    }
    Spacer(Modifier.height(28.dp))
    Title(if (isDone) "Save your streak" else "Save your habit", Headline.copy(fontSize = 37.sp, lineHeight = 43.sp))
    Spacer(Modifier.height(10.dp))
    Text("With an account, your habits come back if you change phones.", style = Body)
    Spacer(Modifier.weight(1f))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Name(name: String, onName: (String) -> Unit, steps: Int, onBack: (() -> Unit)?, onNext: () -> Unit) = Page(
    ground = Lilac,
    onBack = onBack,
    bar = { Progress(1, steps) },
    actions = { MainButton(if (name.isBlank()) "Skip for now" else "Call me ${name.trim()}", onNext) }
) {
    Bubble("Great start! What should I call you?")
    // The keyboard takes half the screen: the fox makes room for the field.
    if (!WindowInsets.isImeVisible) Fox(R.drawable.fox_large_hello, 250.dp)
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        label = { Text("Your name") },
        singleLine = true,
        shape = ButtonShape,
        textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onNext() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedTextColor = Ink, unfocusedTextColor = Ink
        ),
        modifier = Modifier.fillMaxWidth().testTag("onboarding_name")
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Avatar(
    config: AvatarConfig, onPick: (AvatarConfig) -> Unit, onEdit: () -> Unit, steps: Int, onBack: () -> Unit, onNext: () -> Unit
) = Page(
    ground = Lilac,
    onBack = onBack,
    bar = { Progress(2, steps) },
    actions = {
        OutlinedButton(
            onClick = onEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = ButtonShape,
            border = androidx.compose.foundation.BorderStroke(2.dp, Violet),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF5B21B6))
        ) {
            Icon(Icons.Rounded.Create, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            ButtonText("Make my own")
        }
        Spacer(Modifier.height(12.dp))
        MainButton("This is me", onNext)
    }
) {
    Title("Now pick your look")
    Spacer(Modifier.height(18.dp))
    AvatarView(
        encodedConfig = config.encode(), legacyIndex = null, size = 190.dp, contentDescription = "Your avatar",
        modifier = Modifier.align(Alignment.CenterHorizontally).border(7.dp, Color.White, CircleShape)
    )
    Spacer(Modifier.height(20.dp))
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StarterAvatars.withIndex().chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { (index, look) ->
                    val isSelected = look == config
                    Box(
                        Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .border(4.dp, if (isSelected) Violet else Color.Transparent, CircleShape)
                            .selectable(isSelected, role = Role.RadioButton) { onPick(look) }
                            .semantics { contentDescription = "Look ${index + 1}" }
                            .testTag("look_${index + 1}"),
                        contentAlignment = Alignment.Center
                    ) {
                        // The picture must not take the taps meant for the choice around it.
                        AvatarView(look.encode(), legacyIndex = null, size = 60.dp, animated = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun Reminder(starter: StarterHabit, steps: Int, onBack: () -> Unit, onAnswer: (String?) -> Unit) {
    var time by rememberSaveable(starter) { mutableStateOf(starter.reminderTimes.first()) }
    Page(
        ground = Lilac,
        onBack = onBack,
        bar = { Progress(3, steps) },
        actions = {
            MainButton("Remind me at ${clock(time)}", { onAnswer(time) })
            QuietButton("No reminders", { onAnswer(null) })
        }
    ) {
        Bubble("When should I remind you to ${starter.habitName.lowercase()}?")
        Fox(R.drawable.fox_large_calm, 215.dp)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(16.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val labels = if (starter.isForTonight) listOf("Early", "Usual", "Late") else listOf("After waking up", "At lunch", "In the evening")
            starter.reminderTimes.forEachIndexed { index, option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clip(ButtonShape)
                        .background(Color.White)
                        .border(3.dp, if (option == time) Violet else Color.White, ButtonShape)
                        .selectable(option == time, role = Role.RadioButton) { time = option }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(labels[index], Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(clock(option), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Soft)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Leaderboard(
    name: String, avatar: String, score: Int, leaders: List<LeaderboardEntry>, steps: Int, onBack: () -> Unit, onAnswer: (Boolean) -> Unit
) = Page(
    ground = Peach,
    onBack = onBack,
    bar = { Progress(4, steps) },
    actions = {
        MainButton("Join the leaderboard", { onAnswer(true) })
        QuietButton("Keep my progress private", { onAnswer(false) })
    }
) {
    Title("Want some friendly competition?")
    Spacer(Modifier.height(10.dp))
    Text(
        "Join the leaderboard to climb with other people. They see your name, avatar, streak and points, never your habits.",
        style = Body
    )
    Spacer(Modifier.height(22.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        leaders.take(3).forEachIndexed { index, entry ->
            Rank("${index + 1}", entry.avatar, entry.photoUrl.toIntOrNull(), entry.userId, entry.displayName, entry.score, Color.White)
        }
        val place = leaders.count { it.score > score } + 1
        Rank("$place", avatar, null, "", if (name.isEmpty()) "You" else "$name (you)", score, Color(0xFFEBE3FD))
    }
}

@Composable
private fun Rank(place: String, avatar: String, legacyAvatar: Int?, seed: String, name: String, score: Int, ground: Color) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ground).padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Text(place, Modifier.widthIn(min = 26.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Soft)
    AvatarView(avatar, legacyAvatar, size = 46.dp, animated = false, fallbackSeed = seed)
    Text(name, Modifier.weight(1f).padding(horizontal = 12.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1)
    Text("$score points", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Soft)
}

// ─── Shared parts ───────────────────────────────────────────────────────

private val ButtonShape = RoundedCornerShape(18.dp)

/** One step: a bar on top, the content (which scrolls when it has to), and the buttons, always in reach. */
@Composable
private fun Page(
    ground: Color,
    onBack: (() -> Unit)? = null,
    bar: @Composable () -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) = Box(Modifier.fillMaxSize().background(ground), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 520.dp).fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Ink) }
                Spacer(Modifier.width(8.dp))
            }
            bar()
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(vertical = 8.dp), content = {
                // Weights only work inside a bounded column: give the content at least the whole height.
                Column(Modifier.fillMaxWidth().heightIn(min = this@BoxWithConstraints.maxHeight - 16.dp), content = content)
            })
        }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp), content = actions)
    }
}

@Composable
private fun Progress(step: Int, steps: Int, color: Color = Violet) = Row(
    Modifier.fillMaxWidth().padding(end = 16.dp).clearAndSetSemantics { contentDescription = "Step $step of $steps" },
    horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
    repeat(steps) {
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (it < step) color else color.copy(alpha = 0.18f)))
    }
}

@Composable
private fun Title(text: String, style: TextStyle = Headline, isCentred: Boolean = false) = Text(
    text, Modifier.fillMaxWidth().semantics { heading() }, style = style, textAlign = if (isCentred) TextAlign.Center else TextAlign.Start
)

/** [pose] is a `fox_large_*` picture: those have the fox itself in the middle, not the fox with its tail. */
@Composable
private fun ColumnScope.Fox(@DrawableRes pose: Int, height: Dp) = Image(
    painterResource(pose), contentDescription = null, contentScale = ContentScale.Fit,
    modifier = Modifier.align(Alignment.CenterHorizontally).height(height)
)

private val Pointer = GenericShape { size, _ ->
    lineTo(size.width, 0f)
    lineTo(size.width / 2, size.height)
    close()
}

@Composable
private fun ColumnScope.Bubble(text: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White).padding(horizontal = 24.dp, vertical = 20.dp)) {
        Title(text, Headline.copy(fontSize = 25.sp, lineHeight = 32.sp))
    }
    Box(Modifier.align(Alignment.CenterHorizontally).size(34.dp, 18.dp).clip(Pointer).background(Color.White))
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun CheckBadge(size: Dp, modifier: Modifier = Modifier) = Box(
    modifier.size(size).clip(CircleShape).background(Violet), contentAlignment = Alignment.Center
) {
    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.65f))
}

@Composable
private fun ButtonText(text: String) = Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

@Composable
private fun MainButton(
    text: String, onClick: () -> Unit, ground: Color = Violet, ink: Color = Color.White, icon: ImageVector? = null, isEnabled: Boolean = true
) = Button(
    onClick = onClick, enabled = isEnabled, shape = ButtonShape, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    colors = ButtonDefaults.buttonColors(containerColor = ground, contentColor = ink)
) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
    }
    ButtonText(text)
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit, ink: Color = Soft, isEnabled: Boolean = true) = TextButton(
    onClick = onClick, enabled = isEnabled, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp),
    colors = ButtonDefaults.textButtonColors(contentColor = ink)
) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }

@Composable
private fun Glass(modifier: Modifier) = androidx.compose.foundation.Canvas(modifier.size(226.dp, 286.dp).padding(14.dp)) {
    val w = size.width
    val h = size.height
    fun outline(top: Float) = androidx.compose.ui.graphics.Path().apply {
        val inset = w * 0.115f
        moveTo(inset * top, h * top)
        lineTo(w - inset * top, h * top)
        lineTo(w - inset * 0.95f, h * 0.95f)
        quadraticTo(w - inset, h, w - inset * 1.6f, h)
        lineTo(inset * 1.6f, h)
        quadraticTo(inset, h, inset * 0.95f, h * 0.95f)
        close()
    }
    val line = 7.dp.toPx()
    drawPath(outline(0f), Color.White)
    drawPath(outline(0.32f), Color(0xFF4DBCF5))
    drawRect(
        Color(0xFFA5E0FC), topLeft = androidx.compose.ui.geometry.Offset(w * 0.04f, h * 0.32f),
        size = androidx.compose.ui.geometry.Size(w * 0.92f, 9.dp.toPx())
    )
    listOf(Triple(0.33f, 0.7f, 7), Triple(0.6f, 0.58f, 5), Triple(0.52f, 0.82f, 4)).forEach { (x, y, r) ->
        drawCircle(Color(0xFFA5E0FC), r.dp.toPx(), androidx.compose.ui.geometry.Offset(w * x, h * y))
    }
    drawPath(outline(0f), Color(0xFF0B6FA8), style = androidx.compose.ui.graphics.drawscope.Stroke(line, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

/** "8:00 AM" or "08:00", as the phone is set. */
@Composable
private fun clock(time: String): String {
    val context = LocalContext.current
    return remember(time) {
        val (hour, minute) = time.split(":").map { it.toInt() }
        val at = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute) }
        DateFormat.getTimeFormat(context).format(at.time)
    }
}

/** For screens that look the same in both themes. The theme's icons come back when they leave. */
@Composable
internal fun StatusBarIcons(areDark: Boolean, isNavigationDark: Boolean = areDark) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(areDark, isNavigationDark) {
        val window = (view.context.findActivity() as Activity?)?.window ?: return@DisposableEffect onDispose { }
        val bars = WindowCompat.getInsetsController(window, view)
        val wereDark = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = areDark
        bars.isAppearanceLightNavigationBars = isNavigationDark
        onDispose {
            bars.isAppearanceLightStatusBars = wereDark.first
            bars.isAppearanceLightNavigationBars = wereDark.second
        }
    }
}

/** The pages keep clear of the keyboard themselves; without this, Android would also push the whole window up. */
@Composable
private fun KeyboardBelowContent() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(Unit) {
        val window = view.context.findActivity()?.window ?: return@DisposableEffect onDispose { }
        val before = window.attributes.softInputMode
        @Suppress("DEPRECATION") // still what edge-to-edge windows need to receive the keyboard's insets
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose { window.setSoftInputMode(before) }
    }
}

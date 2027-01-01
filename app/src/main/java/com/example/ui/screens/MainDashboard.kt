package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.Habit
import com.example.ui.HabitViewModel
import com.example.data.LeaderboardEntry
import com.example.data.ThemePreferences
import androidx.compose.ui.geometry.Rect
import com.example.data.Days
import com.example.data.OpenToday
import com.example.receiver.HabitTimerReceiver
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.cards.CardActions
import com.example.ui.cards.GoalDialog
import com.example.ui.cards.WeekOfPaws
import com.example.ui.celebration.FoxCelebrationOverlay
import com.example.ui.celebration.areAnimationsEnabled
import androidx.compose.runtime.Immutable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.example.ui.components.AnimatedCheckmark
import com.example.ui.components.FloatingLabel
import com.example.ui.components.RingBurst
import com.example.ui.components.RollingNumberText
import com.example.ui.components.animatedCount
import com.example.ui.components.pressScale
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.CyberTeal
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StreakRose
import java.text.SimpleDateFormat
import java.util.*

private const val DOWNLOAD_PAGE = "https://github.com/MrResolution/Habit-traker-/releases/latest"
private const val PRIVACY_POLICY = "https://github.com/MrResolution/Habit-traker-/blob/main/PRIVACY_POLICY.md"

@Immutable
class ImmutableListWrapper<T>(private val delegate: List<T>) : List<T> by delegate

@Composable
fun rememberHapticTrigger(): (Long) -> Unit {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }
    }

    return remember(context, view, haptic, vibrator) {
        { durationMs ->
            try {
                view.isHapticFeedbackEnabled = true
                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                vibrator?.let { v ->
                    if (v.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            v.vibrate(android.os.VibrationEffect.createOneShot(durationMs, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            v.vibrate(durationMs)
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(
    viewModel: HabitViewModel,
    modifier: Modifier = Modifier,
    onLogout: () -> Unit = {},
    userName: String = "",
    themePreferences: ThemePreferences,
    /** Set while the app is used without an account; opens the sign-up. */
    onSignIn: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val triggerHaptic = rememberHapticTrigger()
    val habits by viewModel.habits.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val milestones by viewModel.milestones.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val leaderboardEntries by viewModel.leaderboardEntries.collectAsState()
    val scoreBreakdown by viewModel.scoreBreakdown.collectAsState()
    val overallDailyStreak by viewModel.overallDailyStreak.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val pendingRankPromotion by viewModel.pendingRankPromotion.collectAsState()
    val avatarIndex by themePreferences.selectedAvatarIndex.collectAsState()
    val avatarConfig by themePreferences.avatarConfig.collectAsState()

    // The header avatar celebrates whenever a new completion is logged (not on first load).
    var avatarCelebrateKey by remember { mutableIntStateOf(0) }
    var lastLogCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(logs.size, isLoading) {
        if (isLoading) return@LaunchedEffect
        val previous = lastLogCount
        if (previous != null && logs.size > previous) avatarCelebrateKey++
        lastLogCount = logs.size
    }
    val celebration by viewModel.celebration.collectAsState()
    val progress by viewModel.progress.collectAsState()
    var habitToSetGoal by remember { mutableStateOf<Habit?>(null) }
    val isSoundEnabled by themePreferences.isSoundEnabled.collectAsState()
    val isCelebrationEnabled by themePreferences.isCelebrationEnabled.collectAsState()
    // Where each card is on screen, so that the celebration can grow out of the one that was tapped
    val cardBounds = remember { mutableMapOf<Int, Rect>() }

    val stableHabits = remember(habits) { ImmutableListWrapper(habits) }
    val stableLogs = remember(logs) { ImmutableListWrapper(logs) }
    val stableProgress = remember(progress) { ImmutableListWrapper(progress) }
    val stableMilestones = remember(milestones) { ImmutableListWrapper(milestones) }
    val stableLeaderboardEntries = remember(leaderboardEntries) { ImmutableListWrapper(leaderboardEntries) }
    var activeTab by rememberSaveable { mutableStateOf("today") } // "today", "charts", "leaderboard", "manage"
    // Pages over the tabs, the last one on top: "new", "points", "habit:3" or "edit:3"
    var pages by rememberSaveable { mutableStateOf(listOf<String>()) }
    fun open(page: String) { pages = pages + page }
    fun back() { pages = pages.dropLast(1) }
    BackHandler(enabled = pages.isNotEmpty()) { back() }

    val userId = Firebase.auth.currentUser?.uid
    val isOnLeaderboard by themePreferences.isOnLeaderboard.collectAsState()
    val hasBoardEntry = userId != null && leaderboardEntries.any { it.userId == userId }
    val today = remember(selectedDate, logs) { Days.of(System.currentTimeMillis()) }
    val openToday by produceState(OpenToday(0, 0), habits, logs, milestones, today) {
        value = OpenToday.of(habits, logs, milestones, today)
    }
    val openLink = { url: String ->
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: ActivityNotFoundException) { }
    }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showAvatarEditor by rememberSaveable { mutableStateOf(false) }

    fun mayNotify() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var hasNotificationPermission by remember { mutableStateOf(mayNotify()) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTodayDate()
                // It may have been given at the end of the onboarding, or in the phone's settings
                hasNotificationPermission = mayNotify()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        if (isGranted) viewModel.showRunningTimers()
    }

    // Ask only when there is something to remind of: people who chose no reminders are left alone.
    val hasReminders = habits.any { it.isNotificationEnabled }
    LaunchedEffect(hasReminders) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hasReminders &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        // A screen reader must not read what a page covers
        modifier = Modifier.fillMaxSize().then(if (pages.isEmpty()) Modifier else Modifier.clearAndSetSemantics { }),
        topBar = {
            TopAppBar(
                title = {
                    // Settings starts with the user's own panel
                    if (activeTab == "manage") Text(
                        "Settings", fontWeight = FontWeight.Bold, fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurface
                    ) else Row(verticalAlignment = Alignment.CenterVertically) {
                        com.example.ui.avatar.AvatarView(
                            encodedConfig = avatarConfig,
                            legacyIndex = avatarIndex,
                            size = 40.dp,
                            celebrateKey = avatarCelebrateKey,
                            contentDescription = "User Avatar",
                            onClick = {
                                triggerHaptic(40L)
                                showProfileSheet = true
                            }
                        )

                        Spacer(modifier = Modifier.width(12.dp))
                        
                        Column {
                            Text(
                                text = if (userName.isBlank()) "Hi there" else "Hi, $userName",
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val displayedScore = animatedCount(scoreBreakdown.totalScore, durationMillis = 800)
                            Text(
                                text = if (activeTab == "today") formatLongDate(selectedDate)
                                else "Level ${scoreBreakdown.levelInfo.level}, $displayedScore points",
                                fontSize = 14.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (activeTab != "manage") StreakPill(animatedCount(overallDailyStreak.first), Modifier.padding(end = 12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = activeTab == "today",
                    onClick = {
                        if (activeTab != "today") triggerHaptic(40L)
                        activeTab = "today"
                    },
                    icon = { BouncyNavIcon(Icons.Default.Today, "Today", selected = activeTab == "today") },
                    label = { Text("Today") },
                    modifier = Modifier.testTag("tab_today")
                )
                NavigationBarItem(
                    selected = activeTab == "charts",
                    onClick = {
                        if (activeTab != "charts") triggerHaptic(40L)
                        activeTab = "charts"
                    },
                    icon = { BouncyNavIcon(Icons.Default.BarChart, "Charts", selected = activeTab == "charts") },
                    label = { Text("Insights") },
                    modifier = Modifier.testTag("tab_charts")
                )
                NavigationBarItem(
                    selected = activeTab == "leaderboard",
                    onClick = {
                        if (activeTab != "leaderboard") triggerHaptic(40L)
                        activeTab = "leaderboard"
                    },
                    icon = { BouncyNavIcon(Icons.Default.EmojiEvents, "Leaderboard", selected = activeTab == "leaderboard") },
                    label = { Text("Board") },
                    modifier = Modifier.testTag("tab_leaderboard")
                )
                NavigationBarItem(
                    selected = activeTab == "manage",
                    onClick = {
                        if (activeTab != "manage") triggerHaptic(40L)
                        activeTab = "manage"
                    },
                    icon = { BouncyNavIcon(Icons.Default.Settings, "Manage", selected = activeTab == "manage") },
                    label = { Text("Settings") },
                    modifier = Modifier.testTag("tab_manage")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    // Slide toward the tab that was picked, with a quick cross-fade.
                    val order = listOf("today", "charts", "leaderboard", "manage")
                    val forward = order.indexOf(targetState) > order.indexOf(initialState)
                    val distance = { width: Int -> (width * 0.08f).toInt() }
                    (fadeIn(tween(220, delayMillis = 60)) +
                        slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { w -> if (forward) distance(w) else -distance(w) }) togetherWith
                        (fadeOut(tween(140)) +
                            slideOutHorizontally(tween(200)) { w -> if (forward) -distance(w) else distance(w) })
                },
                label = "tabContent"
            ) { tab ->
            when (tab) {
                "today" -> {
                    val celebrate = isCelebrationEnabled && areAnimationsEnabled(context)
                    val onToggle = remember(viewModel, selectedDate, celebrate) {
                        { habitId: Int -> viewModel.toggleHabitCompletion(habitId, selectedDate, celebrate) }
                    }
                    val cardActions = remember(viewModel, selectedDate, celebrate) {
                        CardActions(
                            add = { habit, amount -> viewModel.addProgress(habit, selectedDate, amount, celebrate) },
                            startTimer = {
                                viewModel.startTimer(it, selectedDate)
                                // A countdown is shown on the lock screen, if it may be
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && HabitTimerReceiver.countdownOf(it) != null &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            pauseTimer = { viewModel.pauseTimer(it, selectedDate) },
                            finish = { viewModel.finishHabit(it, selectedDate, celebrate) },
                            undo = { viewModel.toggleHabitCompletion(it.id, selectedDate) },
                            wakeUp = { viewModel.wakeUp(it) },
                            rateNight = { habit, slept, rating -> viewModel.rateNight(habit, selectedDate, slept, rating, celebrate) },
                            editGoal = { habitToSetGoal = it }
                        )
                    }
                    val onCardPositioned = remember(cardBounds) {
                        { habitId: Int, bounds: Rect -> cardBounds[habitId] = bounds }
                    }
                    val onAddClick = remember { { open("new") } }
                    val onRequestPermission = remember(permissionLauncher) {
                        {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                    TodayTab(
                        habits = stableHabits,
                        logs = stableLogs,
                        selectedDate = selectedDate,
                        hasPermission = hasNotificationPermission || !hasReminders,
                        onRequestPermission = onRequestPermission,
                        onToggle = onToggle,
                        onAddClick = onAddClick,
                        onSelectDate = viewModel::setSelectedDate,
                        dayStreak = overallDailyStreak.first,
                        isLoading = isLoading,
                        isSoundEnabled = isSoundEnabled,
                        isCelebrating = celebrate,
                        isCelebrationShowing = celebration != null,
                        onCardPositioned = onCardPositioned,
                        progress = stableProgress,
                        cardActions = cardActions
                    )
                }
                "charts" -> InsightsTab(
                    habits = stableHabits,
                    logs = stableLogs,
                    progress = stableProgress,
                    milestones = stableMilestones,
                    dayStreak = overallDailyStreak.first,
                    onOpenHabit = { open("habit:${it.id}") },
                    onSetGoal = viewModel::setGoal,
                    isLoading = isLoading,
                    today = today
                )
                "leaderboard" -> if (onSignIn != null) LeaderboardSignIn(onSignIn) else LeaderboardTab(
                    leaderboardEntries = stableLeaderboardEntries,
                    isLoading = isLoading,
                    pendingRankPromotion = pendingRankPromotion,
                    currentSelectedAvatarIndex = avatarIndex,
                    onPromotionAnimationComplete = { viewModel.clearRankPromotion() },
                    currentUserId = userId,
                    isJoined = isOnLeaderboard,
                    userName = userName,
                    score = scoreBreakdown.totalScore,
                    dayStreak = overallDailyStreak.first,
                    openToday = openToday,
                    onJoin = { viewModel.setOnLeaderboard(true) },
                    onOpenPoints = { open("points") },
                    onSharing = { activeTab = "manage" },
                    onInvite = {
                        val invitation = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "Let’s keep our habits together. This is the app: $DOWNLOAD_PAGE")
                        context.startActivity(Intent.createChooser(invitation, "Invite a friend"))
                    }
                )
                "manage" -> SettingsTab(
                    habits = stableHabits,
                    themePreferences = themePreferences,
                    userName = userName,
                    onOpenProfile = { showProfileSheet = true },
                    onOpenHabit = { open("edit:${it.id}") },
                    onAddHabit = { open("new") },
                    onPrivacyPolicy = { openLink(PRIVACY_POLICY) },
                    onSignIn = onSignIn,
                    isOnLeaderboard = isOnLeaderboard || hasBoardEntry,
                    onLeaderboardChoice = if (onSignIn == null) viewModel::setOnLeaderboard else null
                )
            }
            }

            habitToSetGoal?.let { habit ->
                GoalDialog(
                    habit = habit,
                    onConfirm = { viewModel.setGoal(habit, it); habitToSetGoal = null },
                    onDismiss = { habitToSetGoal = null }
                )
            }

            if (showProfileSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showProfileSheet = false }
                ) {
                    ProfileMenuSheetContent(
                        themePreferences = themePreferences,
                        onAvatarSelected = { index ->
                            viewModel.updateAvatarIndex(index)
                        },
                        onCustomizeAvatar = {
                            showProfileSheet = false
                            showAvatarEditor = true
                        },
                        onSignIn = onSignIn?.let { { showProfileSheet = false; it() } },
                        onLogout = {
                            showProfileSheet = false
                            onLogout()
                        },
                        onDismiss = { showProfileSheet = false }
                    )
                }
            }
        }
    }

    // Drawn over the whole dashboard, in the app's own window: a full-screen Dialog is
    // placed below the status bar on some phones, which pushes its buttons off the bottom.
    AnimatedVisibility(
        visible = showAvatarEditor,
        enter = fadeIn(tween(200)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 12 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 12 }
    ) {
        com.example.ui.avatar.AvatarEditorScreen(
            initial = com.example.data.AvatarConfig.decode(avatarConfig),
            onSave = { config ->
                viewModel.updateAvatarConfig(config)
                showAvatarEditor = false
                avatarCelebrateKey++
            },
            onDismiss = { showAvatarEditor = false }
        )
    }

        AnimatedContent(
            targetState = pages.lastOrNull(),
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 14 }) togetherWith fadeOut(tween(150))
            },
            label = "page"
        ) { page ->
            val habit = page?.substringAfter(':', "")?.toIntOrNull()?.let { id -> habits.firstOrNull { it.id == id } }
            when {
                page == "new" -> NewHabitPage(
                    onAdd = { new ->
                        viewModel.addHabit(
                            new.name, "", new.category, new.frequency, 1, new.reminderTime, new.isNotificationEnabled, new.goalAmount
                        )
                    },
                    onDone = { pages = emptyList(); activeTab = "today" },
                    onClose = ::back
                )
                page == "points" -> PointsPage(scoreBreakdown, habits, logs.size, milestones, openToday, ::back)
                habit != null && page.startsWith("habit:") -> HabitInsightsPage(
                    habit, logs, progress, today, onEdit = { open("edit:${habit.id}") }, onBack = ::back
                )
                habit != null -> EditHabitPage(
                    habit = habit,
                    daysDone = logs.count { it.habitId == habit.id },
                    onSave = { viewModel.saveHabit(it); back() },
                    onDelete = { viewModel.deleteHabit(habit); pages = emptyList() },
                    onBack = ::back
                )
            }
        }

        celebration?.let { current ->
            FoxCelebrationOverlay(
                celebration = current,
                origin = cardBounds[current.habitId],
                isSoundEnabled = isSoundEnabled,
                onFinished = { viewModel.clearCelebration() }
            )
        }
    }
}

/** Navigation icon that gives a small spring "hop" when its tab becomes selected. */
@Composable
fun BouncyNavIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String, selected: Boolean) {
    val scale = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            scale.animateTo(1.22f, tween(110, easing = FastOutSlowInEasing))
            scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        }
        wasSelected = selected
    }
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    )
}

/** Monday to Sunday around this day. */
internal fun weekOf(dateStr: String): List<String> {
    val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    val day = java.util.Calendar.getInstance()
    try { format.parse(dateStr)?.let { day.time = it } } catch (_: java.text.ParseException) { }
    val sinceMonday = (day.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    day.add(java.util.Calendar.DAY_OF_YEAR, -sinceMonday)
    return List(7) { format.format(day.time).also { day.add(java.util.Calendar.DAY_OF_YEAR, 1) } }
}

/** "Sunday, 27 December" */
internal fun formatLongDate(dateStr: String): String {
    val date = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr)
    } catch (_: java.text.ParseException) {
        null
    } ?: return dateStr
    return SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(date)
}

@Composable
fun SmoothComplimentText(
    text: String,
    modifier: Modifier = Modifier
) {
    var startAnim by remember { mutableStateOf(false) }

    LaunchedEffect(text) {
        startAnim = true
    }

    val offsetY by animateFloatAsState(
        targetValue = if (startAnim) 0f else 60f,
        animationSpec = tween(
            durationMillis = 650,
            easing = FastOutSlowInEasing
        ),
        label = "smoothOffsetY"
    )

    val scale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.85f,
        animationSpec = tween(
            durationMillis = 650,
            easing = FastOutSlowInEasing
        ),
        label = "smoothScale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(
            durationMillis = 450,
            easing = LinearEasing
        ),
        label = "smoothAlpha"
    )

    Text(
        text = text,
        fontSize = 42.sp,
        fontWeight = FontWeight.Black,
        color = Color.White,
        textAlign = TextAlign.Center,
        letterSpacing = 2.sp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = offsetY
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderSection(
    completionPercent: Float,
    completedCount: Int,
    totalHabits: Int,
    selectedDate: String = "",
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 168.dp,
    /** A plain ground instead of the gradient, while nobody holds the panel. */
    ground: Color? = null,
    /** What the panel shows while nobody holds it; the day's progress if null. */
    resting: (@Composable () -> Unit)? = null
) {
    val is100Percent = completionPercent >= 1.0f && totalHabits > 0
    val view = LocalView.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val animatedCompletionPercent by animateFloatAsState(
        targetValue = completionPercent,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "animatedCompletionPercent"
    )

    val animatedProgressColor by animateColorAsState(
        targetValue = if (is100Percent) CyberTeal else NeonPurple,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "animatedProgressColor"
    )

    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }
    }

    val soundManager = remember(context) { com.example.util.SoundManager.getInstance(context) }

    fun startContinuousVibration() {
        try {
            view.isHapticFeedbackEnabled = true
            vibrator?.let { v ->
                if (v.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val timings = longArrayOf(0, 15, 15)
                        val amplitudes = intArrayOf(0, 140, 220)
                        val effect = android.os.VibrationEffect.createWaveform(timings, amplitudes, 0)
                        v.vibrate(effect)
                    } else {
                        @Suppress("DEPRECATION")
                        v.vibrate(longArrayOf(0, 100, 100), 0)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun stopVibration(isSuccess: Boolean) {
        try {
            vibrator?.cancel()
            if (isSuccess) {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                soundManager.playReward(true, view)
                vibrator?.let { v ->
                    if (v.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val effect = android.os.VibrationEffect.createOneShot(220L, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                            v.vibrate(effect)
                        } else {
                            @Suppress("DEPRECATION")
                            v.vibrate(220L)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    val dailyCompliment = remember(selectedDate) {
        val compliments = listOf(
            "UNSTOPPABLE",
            "LEGENDARY",
            "UNMATCHED",
            "FLAWLESS",
            "PURE GENIUS",
            "PHENOMENAL",
            "CHAMPION",
            "VICTORIOUS",
            "MASTERPIECE",
            "PERFECTION"
        )
        val dateKey = if (selectedDate.isNotEmpty()) {
            selectedDate
        } else {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
        val index = kotlin.math.abs(dateKey.hashCode()) % compliments.size
        compliments[index]
    }

    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(is100Percent) {
        if (!is100Percent) {
            isUnlocked = false
            isHolding = false
            holdProgress = 0f
        }
    }

    // The colour cycle is only visible while holding / after unlocking, so only run it then
    // (an always-running infinite animation redraws the header every frame and drains battery).
    val hueShift = if (isHolding || isUnlocked) {
        val infiniteTransition = rememberInfiniteTransition(label = "HeaderColorAnimation")
        val shift by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hueShift"
        )
        shift
    } else 0f

    val animColor1 = remember(hueShift) { Color.hsv(hueShift % 360f, 0.75f, 0.95f) }
    val animColor2 = remember(hueShift) { Color.hsv((hueShift + 120f) % 360f, 0.75f, 0.95f) }
    val animColor3 = remember(hueShift) { Color.hsv((hueShift + 240f) % 360f, 0.75f, 0.95f) }

    val cardBrush = if (isUnlocked || isHolding) {
        Brush.linearGradient(
            colors = listOf(
                animColor1.copy(alpha = 0.55f),
                animColor2.copy(alpha = 0.45f),
                animColor3.copy(alpha = 0.55f)
            )
        )
    } else if (ground != null) {
        androidx.compose.ui.graphics.SolidColor(ground)
    } else if (is100Percent) {
        Brush.linearGradient(
            colors = listOf(
                NeonPurple.copy(alpha = 0.35f),
                CyberTeal.copy(alpha = 0.25f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                NeonPurple.copy(alpha = 0.25f),
                CyberTeal.copy(alpha = 0.1f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(cardBrush)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(24.dp)
            )
            .then(
                if (is100Percent && !isUnlocked) {
                    Modifier.pointerInput(is100Percent, isUnlocked) {
                        detectTapGestures(
                            onPress = {
                                isHolding = true
                                holdProgress = 0f
                                val startTime = System.currentTimeMillis()
                                val holdDuration = 1500L
                                var completed = false

                                startContinuousVibration()
                                soundManager.startProcessSound(true, view)

                                val job = coroutineScope.launch {
                                    val step = 30L
                                    while (isActive) {
                                        delay(step)
                                        val elapsed = System.currentTimeMillis() - startTime
                                        holdProgress = (elapsed.toFloat() / holdDuration).coerceIn(0f, 1f)

                                        if (elapsed % 150L < step) {
                                            view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                                        }

                                        if (elapsed >= holdDuration) {
                                            completed = true
                                            holdProgress = 1f
                                            stopVibration(isSuccess = true)
                                            isUnlocked = true
                                            isHolding = false
                                            break
                                        }
                                    }
                                }

                                try {
                                    awaitRelease()
                                } finally {
                                    if (!completed) {
                                        job.cancel()
                                        soundManager.stopProcessSound()
                                        stopVibration(isSuccess = false)
                                        isHolding = false
                                        holdProgress = 0f
                                    }
                                }
                            }
                        )
                    }
                } else Modifier
            )
    ) {
        if (isHolding && !isUnlocked) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(24.dp))
            ) {
                val width = size.width
                val height = size.height
                val fogRadius = (width * 0.9f) * (0.35f + holdProgress * 0.65f)
                val alphaDensity = (0.35f + holdProgress * 0.6f).coerceIn(0f, 0.95f)

                val angleRad = Math.toRadians((hueShift * 2.5).toDouble())
                val offsetX1 = width * 0.35f + (Math.cos(angleRad) * width * 0.18f).toFloat()
                val offsetY1 = height * 0.45f + (Math.sin(angleRad) * height * 0.22f).toFloat()

                val offsetX2 = width * 0.65f - (Math.cos(angleRad) * width * 0.18f).toFloat()
                val offsetY2 = height * 0.55f - (Math.sin(angleRad) * height * 0.22f).toFloat()

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animColor1.copy(alpha = alphaDensity),
                            animColor2.copy(alpha = alphaDensity * 0.7f),
                            Color.Transparent
                        ),
                        center = Offset(offsetX1, offsetY1),
                        radius = fogRadius
                    )
                )

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animColor3.copy(alpha = alphaDensity * 0.85f),
                            animColor1.copy(alpha = alphaDensity * 0.5f),
                            Color.Transparent
                        ),
                        center = Offset(offsetX2, offsetY2),
                        radius = fogRadius * 0.9f
                    )
                )

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = alphaDensity * 0.45f),
                            animColor2.copy(alpha = alphaDensity * 0.65f),
                            Color.Transparent
                        ),
                        center = Offset(width * 0.5f, height * 0.5f),
                        radius = fogRadius * 1.15f
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            if (isUnlocked) {
                AnimatedVisibility(
                    visible = isUnlocked,
                    enter = slideInVertically(
                        initialOffsetY = { fullHeight -> fullHeight * 2 },
                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 500)),
                    exit = slideOutVertically(
                        targetOffsetY = { fullHeight -> -fullHeight }
                    ) + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .clickable {
                                soundManager.playReward(true, view)
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                            }
                            .testTag("unlocked_compliment_section"),
                        contentAlignment = Alignment.Center
                    ) {
                        SmoothComplimentText(
                            text = dailyCompliment,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compliment_rolling_text")
                        )
                    }
                }
            } else if (!isHolding && resting != null) {
                resting()
            } else if (!isHolding) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Progress",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (totalHabits > 0) {
                                    "You've completed $completedCount of $totalHabits habits today."
                                } else {
                                    "No habits setup yet. Create your first goal to get started!"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Box(
                            modifier = Modifier.size(84.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { animatedCompletionPercent },
                                modifier = Modifier.fillMaxSize(),
                                color = animatedProgressColor,
                                strokeWidth = 8.dp,
                                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                strokeCap = StrokeCap.Round
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${(animatedCompletionPercent * 100).toInt().coerceIn(0, 100)}%",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Done",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = if (is100Percent) "Hold to celebrate" else "Consistency beats intensity",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hold_me_dialog_badge")
                    )
                }
            }
        }
    }
}

@Composable
fun PermissionPromptCard(onRequestPermission: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StreakRose.copy(alpha = 0.15f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = "Notifications",
                tint = StreakRose,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Stay Consistent!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Enable notifications to receive smart daily reminders and maintain your streaks.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = StreakRose),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.testTag("grant_notification_permission_button")
            ) {
                Text("Allow", fontSize = 12.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun EmptyStateCard(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Slow, gentle bob so the empty screen feels alive without being distracting.
        val float = rememberInfiniteTransition(label = "emptyFloat")
        val bob by float.animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "emptyBob"
        )
        Icon(
            imageVector = Icons.Default.TrackChanges,
            contentDescription = "No habits",
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer { translationY = bob * density },
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Your journey starts here.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Track your daily hydration, zen meditation, workout or learning goals to build a reliable habit streak.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onAddClick,
            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
            modifier = Modifier.testTag("create_first_habit_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create First Habit")
        }
    }
}

@Composable
fun HabitItemCard(
    habit: Habit,
    isCompleted: Boolean,
    onToggle: (Int) -> Unit,
    isSoundEnabled: Boolean = true,
    isAllCompletedAfterThis: Boolean = false,
    week: List<Boolean>? = null,
    today: Int = -1
) {
    val context = LocalContext.current
    val soundManager = remember(context) { com.example.util.SoundManager.getInstance(context) }
    val haptic = LocalHapticFeedback.current

    val checkScale by animateFloatAsState(
        targetValue = if (isCompleted) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "checkScale"
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val slideProgress by animateFloatAsState(
        targetValue = if (isCompleted) 1f else 0f,
        animationSpec = tween(
            durationMillis = 500,
            easing = FastOutSlowInEasing
        ),
        label = "cardColorSlide"
    )

    val edgeStart = (slideProgress * 1.3f - 0.2f).coerceIn(0f, 1f)
    val edgeEnd = (slideProgress * 1.3f).coerceIn(0f, 1f)

    val cardBackgroundBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.0f to NeonPurple,
            edgeStart to NeonPurple,
            edgeEnd to surfaceColor,
            1.0f to surfaceColor
        )
    )

    val animatedBorderColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "cardBorderColor"
    )

    val animatedCheckboxBg by animateColorAsState(
        targetValue = if (isCompleted) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "checkboxBg"
    )

    val animatedCheckIconTint by animateColorAsState(
        targetValue = if (isCompleted) NeonPurple else Color.Transparent,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "checkIconTint"
    )

    val animatedTitleColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "titleColor"
    )

    val animatedDescColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "descColor"
    )

    val animatedTagBgColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "tagBgColor"
    )

    val animatedTagTextColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "tagTextColor"
    )

    val animatedStreakBgColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "streakBgColor"
    )

    val animatedStreakTextColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White else (if (habit.streak > 0) StreakRose else MaterialTheme.colorScheme.onSurfaceVariant),
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "streakTextColor"
    )

    // Completion feedback fires only on a real change, never on first composition
    // (e.g. when a completed card scrolls back into view).
    var burstTrigger by remember { mutableIntStateOf(0) }
    var previousCompleted by remember { mutableStateOf(isCompleted) }
    LaunchedEffect(isCompleted) {
        if (isCompleted && !previousCompleted) burstTrigger++
        previousCompleted = isCompleted
    }

    val checkProgress by animateFloatAsState(
        targetValue = if (isCompleted) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isCompleted) 260 else 120,
            delayMillis = if (isCompleted) 60 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "checkDraw"
    )
    val uncheckedRingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    val checkboxRingColor by animateColorAsState(
        targetValue = if (isCompleted) Color.White else uncheckedRingColor,
        animationSpec = tween(durationMillis = 250),
        label = "checkboxRing"
    )
    val pointsPerCompletion = com.example.data.ScoringEngine.pointsPerCompletion(habit)

    val interactionSource = remember { MutableInteractionSource() }
    val onCardToggle = {
        if (!isCompleted) {
            if (isAllCompletedAfterThis) {
                soundManager.playTaskCompleteAll(isSoundEnabled)
            } else {
                soundManager.playTaskCheck(isSoundEnabled)
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else {
            soundManager.playTaskUncheck(isSoundEnabled)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onToggle(habit.id)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        ),
        border = BorderStroke(
            width = 1.dp,
            color = animatedBorderColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .background(brush = cardBackgroundBrush, shape = RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            // The whole card is the tap target, not just the small circle.
            .toggleable(
                value = isCompleted,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Checkbox,
                onValueChange = { onCardToggle() }
            )
            .testTag("habit_card_${habit.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circle checkbox with a self-drawing checkmark, a ring burst and floating points
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                RingBurst(
                    trigger = burstTrigger,
                    color = Color.White,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                        .clip(CircleShape)
                        .background(animatedCheckboxBg)
                        .border(1.5.dp, checkboxRingColor, CircleShape)
                        .testTag("habit_checkbox_${habit.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedCheckmark(
                        progress = checkProgress,
                        color = NeonPurple,
                        modifier = Modifier.size(22.dp)
                    )
                }
                FloatingLabel(
                    trigger = burstTrigger,
                    text = "+$pointsPerCompletion pts",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier
                        .wrapContentSize(unbounded = true)
                        .offset(y = (-26).dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = animatedTitleColor
                )
                if (habit.description.isNotEmpty()) {
                    Text(
                        text = habit.description,
                        fontSize = 12.sp,
                        color = animatedDescColor,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Category Tag
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isCompleted) animatedTagBgColor else when (habit.category) {
                                    "Health" -> CyberTeal.copy(alpha = 0.15f)
                                    "Fitness" -> StreakRose.copy(alpha = 0.15f)
                                    "Mindfulness" -> NeonPurple.copy(alpha = 0.15f)
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = habit.category,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCompleted) animatedTagTextColor else when (habit.category) {
                                "Health" -> CyberTeal
                                "Fitness" -> StreakRose
                                "Mindfulness" -> NeonPurple
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    // Frequency Tag
                    Box(
                        modifier = Modifier
                            .background(animatedTagBgColor, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = habit.frequency,
                            fontSize = 10.sp,
                            color = animatedTagTextColor
                        )
                    }

                    // Notification status indicator
                    if (habit.isNotificationEnabled && habit.reminderTime != null) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications active",
                            tint = if (isCompleted) Color.White else CyberTeal,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (week != null) WeekOfPaws(week, today, isCompleted, Modifier.padding(top = 8.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Streak Fire Flame Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .background(animatedStreakBgColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                val flameScale = remember { Animatable(1f) }
                LaunchedEffect(burstTrigger) {
                    if (burstTrigger > 0) {
                        flameScale.animateTo(1.35f, tween(120))
                        flameScale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
                    }
                }
                Icon(
                    imageVector = Icons.Default.Whatshot,
                    contentDescription = "Streak",
                    tint = if (isCompleted) Color.White else (if (habit.streak > 0) StreakRose else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = flameScale.value
                            scaleY = flameScale.value
                        }
                )
                RollingNumberText(
                    value = habit.streak,
                    suffix = "d",
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = animatedStreakTextColor
                )
            }
        }
    }
}

@Composable
fun ProfileMenuSheetContent(
    themePreferences: ThemePreferences,
    onAvatarSelected: (Int) -> Unit = {},
    onCustomizeAvatar: () -> Unit = {},
    onSignIn: (() -> Unit)? = null,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Profile Menu",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(24.dp))

        val currentConfig by themePreferences.avatarConfig.collectAsState()
        val currentIndexForHeader by themePreferences.selectedAvatarIndex.collectAsState()
        com.example.ui.avatar.AvatarView(
            encodedConfig = currentConfig,
            legacyIndex = currentIndexForHeader,
            size = 96.dp,
            contentDescription = "Your avatar"
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onCustomizeAvatar,
            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
            modifier = Modifier.testTag("customize_avatar_button")
        ) {
            Icon(Icons.Filled.Face, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Customize avatar", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Or pick a classic avatar",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        val currentAvatarIndex by themePreferences.selectedAvatarIndex.collectAsState()
        val avatars = listOf(
            com.example.R.drawable.av1, com.example.R.drawable.av2, com.example.R.drawable.av3,
            com.example.R.drawable.av4, com.example.R.drawable.av5, com.example.R.drawable.av6,
            com.example.R.drawable.av7, com.example.R.drawable.av8, com.example.R.drawable.av9
        )
        
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            for (row in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (col in 0..2) {
                        val index = row * 3 + col + 1
                        val resId = avatars[index - 1]
                        val isSelected = currentConfig.isEmpty() && currentAvatarIndex == index
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) NeonPurple else Color.Transparent)
                                .padding(if (isSelected) 4.dp else 0.dp)
                                .clickable {
                                    themePreferences.setAvatarIndex(index)
                                    themePreferences.setAvatarConfig("")
                                    onAvatarSelected(index)
                                }
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = resId),
                                contentDescription = "Avatar $index",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        
        if (onSignIn != null) {
            Text(
                text = "Your habits are only on this phone. With an account, they come back if you change phones.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onSignIn,
                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_in_button")
            ) {
                Text("Create account or sign in", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        } else Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = StreakRose),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("logout_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout")
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(32.dp))
    }
}

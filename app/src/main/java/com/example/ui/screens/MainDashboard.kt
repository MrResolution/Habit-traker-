package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.Habit
import com.example.data.HabitLog
import com.example.data.StreakMilestone
import com.example.ui.HabitViewModel
import com.example.data.LeaderboardEntry
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.components.CategoryDonutChart
import androidx.compose.runtime.Immutable
import com.example.ui.components.MonthlyHeatmapGrid
import com.example.ui.components.WeeklyTrendChart
import com.example.ui.components.SkeletonChartCard
import com.example.ui.components.SkeletonHabitCard
import com.example.ui.components.SkeletonHeaderSection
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
import com.example.ui.components.AnimatedCheckmark
import com.example.ui.components.ConfettiBurst
import com.example.ui.components.FloatingLabel
import com.example.ui.components.RingBurst
import com.example.ui.components.RollingNumberText
import com.example.ui.components.animatedCount
import com.example.ui.components.pressScale
import com.example.ui.components.staggeredEntrance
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
    userName: String = "User",
    themePreferences: ThemePreferences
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

    val stableHabits = remember(habits) { ImmutableListWrapper(habits) }
    val stableLogs = remember(logs) { ImmutableListWrapper(logs) }
    val stableMilestones = remember(milestones) { ImmutableListWrapper(milestones) }
    val stableLeaderboardEntries = remember(leaderboardEntries) { ImmutableListWrapper(leaderboardEntries) }
    var activeTab by rememberSaveable { mutableStateOf("today") } // "today", "charts", "leaderboard", "manage"
    var showAddHabitDialog by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showAvatarEditor by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTodayDate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Check & Ask Notification Permission
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Hi, $userName",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Box(
                                    modifier = Modifier
                                        .background(NeonPurple.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Lvl ${scoreBreakdown.levelInfo.level}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeonPurple
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Default.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = StreakRose,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val totalStreak = animatedCount(overallDailyStreak.first)
                                val displayedScore = animatedCount(scoreBreakdown.totalScore, durationMillis = 800)
                                Text(
                                    text = "$totalStreak Day Streak • $displayedScore pts",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    AnimatedVisibility(
                        visible = activeTab == "today",
                        enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
                        exit = scaleOut(tween(120)) + fadeOut(tween(120))
                    ) {
                        val addInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(40.dp)
                                .pressScale(addInteraction, pressedScale = 0.88f)
                                .clip(CircleShape)
                                .background(NeonPurple.copy(alpha = 0.16f))
                                .clickable(
                                    interactionSource = addInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    triggerHaptic(40L)
                                    showAddHabitDialog = true
                                }
                                .testTag("add_habit_top_bar_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Habit",
                                tint = NeonPurple
                            )
                        }
                    }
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
            val isSoundEnabled by themePreferences.isSoundEnabled.collectAsState()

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
                    val onToggle = remember(viewModel, selectedDate) {
                        { habitId: Int -> viewModel.toggleHabitCompletion(habitId, selectedDate) }
                    }
                    val onAddClick = remember { { showAddHabitDialog = true } }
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
                        hasPermission = hasNotificationPermission,
                        onRequestPermission = onRequestPermission,
                        onToggle = onToggle,
                        onAddClick = onAddClick,
                        isLoading = isLoading,
                        isSoundEnabled = isSoundEnabled
                    )
                }
                "charts" -> ChartsTab(
                    habits = stableHabits,
                    logs = stableLogs,
                    milestones = stableMilestones,
                    isLoading = isLoading
                )
                "leaderboard" -> LeaderboardTab(
                    leaderboardEntries = stableLeaderboardEntries,
                    isLoading = isLoading,
                    pendingRankPromotion = pendingRankPromotion,
                    currentSelectedAvatarIndex = avatarIndex,
                    onPromotionAnimationComplete = { viewModel.clearRankPromotion() }
                )
                "manage" -> {
                    val onToggleNotification = remember(viewModel) {
                        { habit: Habit, isEnabled: Boolean -> viewModel.updateHabit(habit.copy(isNotificationEnabled = isEnabled)) }
                    }
                    val onUpdateHabit = remember(viewModel) {
                        { habit: Habit -> viewModel.updateHabit(habit) }
                    }
                    val onDelete = remember(viewModel) {
                        { habit: Habit -> viewModel.deleteHabit(habit) }
                    }
                    ManageTab(
                        habits = stableHabits,
                        onToggleNotification = onToggleNotification,
                        onUpdateHabit = onUpdateHabit,
                        onDelete = onDelete,
                        themePreferences = themePreferences
                    )
                }
            }
            }

            if (showAddHabitDialog) {
                val onDismiss = remember { { showAddHabitDialog = false } }
                val onConfirm = remember(viewModel) {
                    { name: String, desc: String, category: String, freq: String, target: Int, reminder: String?, notifEnabled: Boolean ->
                        viewModel.addHabit(name, desc, category, freq, target, reminder, notifEnabled)
                        showAddHabitDialog = false
                    }
                }
                AddHabitDialog(
                    onDismiss = onDismiss,
                    onConfirm = onConfirm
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

@Composable
fun TodayTab(
    habits: ImmutableListWrapper<Habit>,
    logs: ImmutableListWrapper<HabitLog>,
    selectedDate: String,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggle: (Int) -> Unit,
    onAddClick: () -> Unit,
    isLoading: Boolean = false,
    isSoundEnabled: Boolean = true
) {
    if (isLoading) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                SkeletonHeaderSection()
            }
            items(4) {
                SkeletonHabitCard()
            }
        }
        return
    }

    val logsToday = remember(logs, selectedDate) { logs.filter { it.date == selectedDate } }
    val completedIds = remember(logsToday) { logsToday.map { it.habitId }.toSet() }

    val totalHabits = habits.size
    val completedCount = remember(habits, completedIds) { habits.count { completedIds.contains(it.id) } }
    val completionPercent = if (totalHabits > 0) (completedCount.toFloat() / totalHabits) else 0f

    // Celebrate with confetti the moment the last habit of the day is checked off
    // (not when the screen simply opens on an already-finished day).
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var previousCompletedCount by remember(selectedDate) { mutableIntStateOf(completedCount) }
    LaunchedEffect(completedCount, totalHabits) {
        if (totalHabits > 0 && completedCount == totalHabits && previousCompletedCount < totalHabits) {
            confettiTrigger++
        }
        previousCompletedCount = completedCount
    }

    // Cards slide in one after another only when the tab first appears, not while scrolling.
    var playEntrance by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(900)
        playEntrance = false
    }

    val friendlyDate = remember(selectedDate) { formatFriendlyDate(selectedDate) }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Hero Header Panel (Custom-drawn vector-like look)
        item {
            HeaderSection(
                completionPercent = completionPercent,
                completedCount = completedCount,
                totalHabits = totalHabits,
                selectedDate = selectedDate,
                modifier = Modifier.staggeredEntrance(index = 0, enabled = playEntrance)
            )
        }

        // Notification Permission Prompt Card
        if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                PermissionPromptCard(onRequestPermission = onRequestPermission)
            }
        }

        // Habits List Section Title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Goals",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = friendlyDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // List of Habits
        if (habits.isEmpty()) {
            item {
                EmptyStateCard(onAddClick = onAddClick)
            }
        } else {
            itemsIndexed(habits, key = { _, habit -> habit.id }) { index, habit ->
                val isCompleted = completedIds.contains(habit.id)
                val isAllCompletedAfterThis = completedCount + 1 == totalHabits && !isCompleted
                Box(
                    modifier = Modifier
                        // Smoothly animates cards moving when a habit is added or removed.
                        .animateItem()
                        .staggeredEntrance(index = index + 1, enabled = playEntrance)
                ) {
                    HabitItemCard(
                        habit = habit,
                        isCompleted = isCompleted,
                        onToggle = onToggle,
                        isSoundEnabled = isSoundEnabled,
                        isAllCompletedAfterThis = isAllCompletedAfterThis
                    )
                }
            }
        }
    }

    ConfettiBurst(
        trigger = confettiTrigger,
        colors = listOf(NeonPurple, CyberTeal, StreakRose, Color(0xFFFFC857), Color.White)
    )
    }
}

/** "Today · Mon, 14 Dec", "Yesterday · Sun, 13 Dec", or "Fri, 11 Dec" for other days. */
fun formatFriendlyDate(dateStr: String): String {
    return try {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = keyFormat.parse(dateStr) ?: return dateStr
        val pretty = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(date)
        val today = keyFormat.format(Date())
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = keyFormat.format(cal.time)
        when (dateStr) {
            today -> "Today · $pretty"
            yesterday -> "Yesterday · $pretty"
            else -> pretty
        }
    } catch (_: Exception) {
        dateStr
    }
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
    modifier: Modifier = Modifier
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
            .height(168.dp)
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
                                    text = "${(animatedCompletionPercent * 100).toInt()}%",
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
    isAllCompletedAfterThis: Boolean = false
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
    val pointsPerCompletion = (if (habit.frequency.equals("Weekly", ignoreCase = true)) 30 else 10) *
        habit.targetCount.coerceAtLeast(1)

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
fun ChartsTab(
    habits: ImmutableListWrapper<Habit>,
    logs: ImmutableListWrapper<HabitLog>,
    milestones: ImmutableListWrapper<StreakMilestone>,
    isLoading: Boolean = false
) {
    if (isLoading) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(3) {
                SkeletonChartCard()
            }
        }
        return
    }
    val totalHabits = habits.size
    val totalLogs = logs.size
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current



    val categoryCounts = remember(habits) { habits.groupBy { it.category }.mapValues { it.value.size } }
    val maxStreak = remember(habits) { if (habits.isNotEmpty()) habits.maxOf { it.bestStreak } else 0 }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Habit Insights",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Unlock details of your consistency and milestones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }



        // Stats Row Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Default.Stars, contentDescription = null, tint = CyberTeal)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Total Logged", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$totalLogs times", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = StreakRose)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Best Streak", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$maxStreak Days", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // 1. Weekly performance trend cubic Bézier chart
        item {
            WeeklyTrendChart(logs = logs, habitCount = totalHabits)
        }

        // 2. Category Donut Chart
        item {
            CategoryDonutChart(categories = categoryCounts)
        }

        // 3. GitHub style consistency heatmap
        item {
            MonthlyHeatmapGrid(logs = logs)
        }

        // 4. Streak Milestones Section Title
        item {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Milestones",
                        tint = NeonPurple,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Streak Milestones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Celebrate your discipline by unlocking milestone achievements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 5. Streak Milestones List
        if (milestones.isEmpty()) {
            item {
                Text(
                    text = "Initializing milestones...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(milestones, key = { it.milestoneId }) { milestone ->
                MilestoneItemCard(milestone = milestone, currentBestStreak = maxStreak)
            }
        }
    }
}

@Composable
fun MilestoneItemCard(milestone: StreakMilestone, currentBestStreak: Int) {
    val isAchieved = milestone.isAchieved
    val target = milestone.targetStreak
    val progress = if (isAchieved) 1f else (currentBestStreak.toFloat() / target).coerceAtMost(1f)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAchieved) NeonPurple.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("milestone_card_${milestone.milestoneId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Trophy Badge Icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isAchieved) {
                            Brush.linearGradient(listOf(NeonPurple, CyberTeal))
                        } else {
                            Brush.linearGradient(listOf(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isAchieved) Icons.Default.EmojiEvents else Icons.Default.Lock,
                    contentDescription = if (isAchieved) "Unlocked" else "Locked",
                    tint = if (isAchieved) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = milestone.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    if (isAchieved) {
                        Box(
                            modifier = Modifier
                                .background(
                                    brush = Brush.linearGradient(listOf(CyberTeal.copy(alpha = 0.2f), NeonPurple.copy(alpha = 0.2f))),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "UNLOCKED",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberTeal
                            )
                        }
                    } else {
                        Text(
                            text = "$currentBestStreak/$target Days",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = milestone.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                if (!isAchieved) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = NeonPurple,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                    )
                } else if (!milestone.achievedDate.isNullOrEmpty()) {
                    Text(
                        text = "Unlocked on ${milestone.achievedDate}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageTab(
    habits: ImmutableListWrapper<Habit>,
    onToggleNotification: (Habit, Boolean) -> Unit,
    onUpdateHabit: (Habit) -> Unit,
    onDelete: (Habit) -> Unit,
    themePreferences: ThemePreferences
) {
    val triggerHaptic = rememberHapticTrigger()
    var habitToEditTime by remember { mutableStateOf<Habit?>(null) }
    var habitToDelete by remember { mutableStateOf<Habit?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "App Appearance",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Customize your visual experience.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                val currentTheme by themePreferences.themeMode.collectAsState()
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.values().forEach { mode ->
                        val isSelected = currentTheme == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) NeonPurple else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                )
                                .clickable {
                                    triggerHaptic(40L)
                                    themePreferences.setThemeMode(mode)
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(4.dp))
            val isSoundEnabled by themePreferences.isSoundEnabled.collectAsState()
            Column {
                Text(
                    text = "Audio & Feedback",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Sound effects and tactile feedback settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(NeonPurple.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Sound Effects",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Task Sound Effects (SFX)",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Play audio feedback when checking off tasks",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isSoundEnabled,
                            onCheckedChange = { enabled ->
                                triggerHaptic(40L)
                                themePreferences.setSoundEnabled(enabled)
                            },
                            modifier = Modifier.testTag("sfx_toggle_switch")
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(8.dp))
            Column {
                Text(
                    text = "Habit Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Configure your scheduled goals. Swipe left to delete, swipe right or tap time to edit reminder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (habits.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No active habits to manage.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(habits, key = { it.id }) { habit ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { dismissValue ->
                        if (dismissValue == SwipeToDismissBoxValue.EndToStart) {
                            triggerHaptic(80L)
                            habitToDelete = habit
                        } else if (dismissValue == SwipeToDismissBoxValue.StartToEnd) {
                            triggerHaptic(50L)
                            habitToEditTime = habit
                        }
                        false
                    }
                )

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = true,
                    enableDismissFromEndToStart = true,
                    modifier = Modifier.testTag("manage_swipe_${habit.id}"),
                    backgroundContent = {
                        val color = when (dismissState.dismissDirection) {
                            SwipeToDismissBoxValue.EndToStart -> StreakRose
                            SwipeToDismissBoxValue.StartToEnd -> CyberTeal
                            else -> Color.Transparent
                        }
                        val alignment = when (dismissState.dismissDirection) {
                            SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                            else -> Alignment.CenterEnd
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(color)
                                .padding(horizontal = 20.dp),
                            contentAlignment = alignment
                        ) {
                            if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Reminder",
                                        tint = Color.White
                                    )
                                    Text(
                                        text = "Swipe to edit time",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Swipe to delete",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = habit.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = habit.category,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            triggerHaptic(40L)
                                            habitToEditTime = habit
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = null,
                                        tint = CyberTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Daily Reminder",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        if (habit.reminderTime != null) {
                                            val parseFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                            val displayFormat = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                                            val formattedTimes = habit.reminderTime.split(",").map { t ->
                                                try {
                                                    parseFormat.parse(t)?.let { displayFormat.format(it) } ?: t
                                                } catch (e: Exception) { t }
                                            }.joinToString(", ")
                                            Text(
                                                text = "Set for $formattedTimes",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Text(
                                                text = "No reminder time set",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Switch(
                                    checked = habit.isNotificationEnabled,
                                    onCheckedChange = { enabled ->
                                        triggerHaptic(40L)
                                        onToggleNotification(habit, enabled)
                                    },
                                    modifier = Modifier.testTag("manage_switch_${habit.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (habitToEditTime != null) {
        EditReminderSheet(
            initialReminderTime = habitToEditTime!!.reminderTime,
            onDismiss = { habitToEditTime = null },
            onConfirm = { newTime ->
                onUpdateHabit(habitToEditTime!!.copy(reminderTime = newTime))
                habitToEditTime = null
            }
        )
    }

    if (habitToDelete != null) {
        DeleteHabitDialog(
            habitName = habitToDelete!!.name,
            onConfirm = {
                onDelete(habitToDelete!!)
                habitToDelete = null
            },
            onDismiss = { habitToDelete = null }
        )
    }
}

@Composable
fun DeleteHabitDialog(
    habitName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val isMatch = inputText.trim().equals(habitName, ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Habit") },
        text = {
            Column {
                Text("To confirm deletion, please type the habit name:")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = habitName,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = isMatch,
                colors = ButtonDefaults.buttonColors(containerColor = StreakRose)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddHabitDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, category: String, frequency: String, targetCount: Int, reminderTime: String?, isNotificationEnabled: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Health") }
    var customCategory by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("Daily") }
    var reminderTimes by remember { mutableStateOf(listOf<String>()) }
    var currentReminderHour by remember { mutableStateOf("08") }
    var currentReminderMinute by remember { mutableStateOf("00") }
    var currentAmPm by remember { mutableStateOf("AM") }
    var isNotificationEnabled by remember { mutableStateOf(false) }

    val categoriesWithIcons = listOf(
        Triple("Health", "", "Health"),
        Triple("Fitness", "", "Fitness"),
        Triple("Mindfulness", "", "Mindfulness"),
        Triple("Productivity", "", "Productivity"),
        Triple("Custom", "", "Custom")
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(NeonPurple.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "New Habit",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp).testTag("dialog_cancel_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Name field
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_habit_name")
                )

                // Goal/Description field
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Motivating Goal") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_habit_description")
                )

                // Minimalist Category Pills
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Category", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categoriesWithIcons.forEach { (catKey, emoji, label) ->
                            val isSelected = category == catKey
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) NeonPurple else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                border = if (isSelected) BorderStroke(1.dp, NeonPurple) else null,
                                modifier = Modifier.clickable { category = catKey }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (emoji.isNotEmpty()) {
                                        Text(emoji, fontSize = 13.sp)
                                    }
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = category == "Custom") {
                    OutlinedTextField(
                        value = customCategory,
                        onValueChange = { customCategory = it },
                        label = { Text("Custom Category Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Frequency segment
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Frequency", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            .padding(3.dp)
                    ) {
                        listOf("Daily", "Weekly").forEach { freq ->
                            val isSelected = frequency == freq
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSelected) NeonPurple else Color.Transparent)
                                    .clickable { frequency = freq }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = freq,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Daily Reminder Switch & Time Picker
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Daily Reminder", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Receive push notifications", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isNotificationEnabled,
                            onCheckedChange = { isNotificationEnabled = it },
                            modifier = Modifier.testTag("switch_dialog_notif")
                        )
                    }

                    if (isNotificationEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Quick Presets
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(Triple("08:00", "08:00 AM", "08"), Triple("13:00", "01:00 PM", "01"), Triple("20:00", "08:00 PM", "08")).forEach { (t24, label, hStr) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (t24 in reminderTimes) CyberTeal.copy(alpha = 0.2f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                if (t24 !in reminderTimes) reminderTimes = reminderTimes + t24
                                            }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // Added times chips
                            val parseFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                            val displayFormat = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                            reminderTimes.forEach { time ->
                                val displayTime = try {
                                    parseFormat.parse(time)?.let { displayFormat.format(it) } ?: time
                                } catch (e: Exception) { time }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(displayTime, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        IconButton(onClick = { reminderTimes = reminderTimes.filter { it != time } }, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            // Input fields matching test tags
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = currentReminderHour,
                                    onValueChange = { if (it.length <= 2 && (it.isEmpty() || (it.toIntOrNull() ?: 0) in 0..12)) currentReminderHour = it },
                                    label = { Text("HH") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.width(68.dp).testTag("input_reminder_hour"),
                                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                                )
                                Text(" : ", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                                OutlinedTextField(
                                    value = currentReminderMinute,
                                    onValueChange = { if (it.length <= 2 && (it.isEmpty() || (it.toIntOrNull() ?: 0) in 0..59)) currentReminderMinute = it },
                                    label = { Text("MM") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.width(68.dp).testTag("input_reminder_minute"),
                                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clickable { currentAmPm = "AM" }
                                            .background(if (currentAmPm == "AM") NeonPurple else Color.Transparent)
                                            .padding(horizontal = 6.dp, vertical = 10.dp)
                                    ) {
                                        Text("AM", color = if (currentAmPm == "AM") Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clickable { currentAmPm = "PM" }
                                            .background(if (currentAmPm == "PM") NeonPurple else Color.Transparent)
                                            .padding(horizontal = 6.dp, vertical = 10.dp)
                                    ) {
                                        Text("PM", color = if (currentAmPm == "PM") Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = { 
                                        if (currentReminderHour.isNotEmpty() && currentReminderMinute.isNotEmpty()) {
                                            var hInt = currentReminderHour.toIntOrNull() ?: 8
                                            if (hInt == 0) hInt = 12
                                            var h24 = hInt
                                            if (currentAmPm == "AM" && h24 == 12) h24 = 0
                                            if (currentAmPm == "PM" && h24 < 12) h24 += 12
                                            val h = h24.toString().padStart(2, '0')
                                            val m = currentReminderMinute.padStart(2, '0')
                                            val formattedTime = "$h:$m"
                                            if (formattedTime !in reminderTimes) {
                                                reminderTimes = reminderTimes + formattedTime
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = "Add Time", tint = NeonPurple)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            CommitButton(
                isEnabled = name.isNotBlank(),
                onCommit = {
                    if (name.isNotBlank()) {
                        val finalTimes = if (reminderTimes.isEmpty()) {
                            var hInt = currentReminderHour.toIntOrNull() ?: 8
                            if (hInt == 0) hInt = 12
                            var h24 = hInt
                            if (currentAmPm == "AM" && h24 == 12) h24 = 0
                            if (currentAmPm == "PM" && h24 < 12) h24 += 12
                            val h = h24.toString().padStart(2, '0')
                            val m = currentReminderMinute.padStart(2, '0')
                            listOf("$h:$m")
                        } else {
                            reminderTimes
                        }
                        val reminderTimeStr = if (isNotificationEnabled) finalTimes.joinToString(",") else null
                        val finalCategory = if (category == "Custom" && customCategory.isNotBlank()) customCategory.trim() else category
                        onConfirm(name.trim(), description.trim(), finalCategory, frequency, 1, reminderTimeStr, isNotificationEnabled)
                    }
                },
                modifier = Modifier.testTag("dialog_confirm_button")
            )
        }
    }
}

@Composable
fun CommitButton(
    isEnabled: Boolean,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isDark = isSystemInDarkTheme()
    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            context.getSystemService(android.os.Vibrator::class.java)
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }
    }

    val coroutineScope = rememberCoroutineScope()
    var isHolding by remember { mutableStateOf(false) }
    var isCommitted by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableStateOf(0f) }

    // Theme-aware colors
    val committedBg = if (isDark) Color.White else Color(0xFF1A1A1E)
    val committedFg = if (isDark) Color(0xFF121214) else Color.White
    val idleTextColor = Color.White
    val blobColor = Color.White

    val bgBrush: Brush = if (isCommitted) {
        SolidColor(committedBg)
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF24242A),
                Color(0xFF1B2320),
                Color(0xFF162F26)
            )
        )
    }

    val gestureModifier = if (isEnabled && !isCommitted) {
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    isHolding = true
                    holdProgress = 0f
                    val startTime = System.currentTimeMillis()
                    val holdDuration = 1200L
                    var completed = false

                    try {
                        view.isHapticFeedbackEnabled = true
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val timings = longArrayOf(0, 20, 20)
                            val amplitudes = intArrayOf(0, 140, 220)
                            val effect = android.os.VibrationEffect.createWaveform(timings, amplitudes, 0)
                            vibrator?.vibrate(effect)
                        }
                    } catch (_: Exception) {}

                    val job = coroutineScope.launch {
                        val step = 25L
                        while (isActive) {
                            delay(step)
                            val elapsed = System.currentTimeMillis() - startTime
                            holdProgress = (elapsed.toFloat() / holdDuration).coerceIn(0f, 1f)

                            if (elapsed % 100L < step) {
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                            }

                            if (elapsed >= holdDuration) {
                                completed = true
                                holdProgress = 1f
                                isCommitted = true
                                try {
                                    vibrator?.cancel()
                                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                                } catch (_: Exception) {}
                                isHolding = false
                                delay(350L)
                                onCommit()
                                break
                            }
                        }
                    }

                    try {
                        awaitRelease()
                    } finally {
                        if (!completed) {
                            job.cancel()
                            try { vibrator?.cancel() } catch (_: Exception) {}
                            isHolding = false
                            holdProgress = 0f
                        }
                    }
                }
            )
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(
                brush = if (!isEnabled) SolidColor(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)) else bgBrush
            )
            .then(gestureModifier),
        contentAlignment = Alignment.Center
    ) {
        if (isEnabled && !isCommitted) {
            // Soft, randomized blurry blobs that bloom and drift as hold progresses
            val infiniteTransition = rememberInfiniteTransition(label = "blobDrift")
            val drift by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 4000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "drift"
            )

            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
            ) {
                if (holdProgress > 0f) {
                    val w = size.width
                    val h = size.height
                    val driftRad = Math.toRadians(drift.toDouble())
                    val p = holdProgress

                    // Blob 1 — starts center-left, drifts gently
                    val b1x = w * 0.25f + (Math.sin(driftRad) * w * 0.08f).toFloat()
                    val b1y = h * 0.5f + (Math.cos(driftRad * 1.3) * h * 0.2f).toFloat()
                    val b1r = w * (0.15f + p * 0.35f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.7f * p).coerceAtMost(0.85f)),
                                Color.White.copy(alpha = (0.35f * p).coerceAtMost(0.5f)),
                                Color.White.copy(alpha = (0.1f * p).coerceAtMost(0.2f)),
                                Color.Transparent
                            ),
                            center = Offset(b1x, b1y),
                            radius = b1r
                        ),
                        radius = b1r,
                        center = Offset(b1x, b1y)
                    )

                    // Blob 2 — starts center, drifts opposite
                    val b2x = w * 0.5f - (Math.cos(driftRad * 0.7) * w * 0.1f).toFloat()
                    val b2y = h * 0.5f + (Math.sin(driftRad * 1.1) * h * 0.15f).toFloat()
                    val b2r = w * (0.1f + p * 0.3f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.55f * p).coerceAtMost(0.75f)),
                                Color.White.copy(alpha = (0.25f * p).coerceAtMost(0.4f)),
                                Color.Transparent
                            ),
                            center = Offset(b2x, b2y),
                            radius = b2r
                        ),
                        radius = b2r,
                        center = Offset(b2x, b2y)
                    )

                    // Blob 3 — right side, emerges later
                    val b3x = w * 0.72f + (Math.sin(driftRad * 1.5) * w * 0.06f).toFloat()
                    val b3y = h * 0.5f - (Math.cos(driftRad * 0.9) * h * 0.18f).toFloat()
                    val b3r = w * (0.05f + p * 0.28f)
                    val b3alpha = ((p - 0.15f) / 0.85f).coerceIn(0f, 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.6f * b3alpha).coerceAtMost(0.8f)),
                                Color.White.copy(alpha = (0.2f * b3alpha).coerceAtMost(0.35f)),
                                Color.Transparent
                            ),
                            center = Offset(b3x, b3y),
                            radius = b3r
                        ),
                        radius = b3r,
                        center = Offset(b3x, b3y)
                    )

                    // Blob 4 — small accent, top-left drift
                    val b4x = w * 0.38f + (Math.cos(driftRad * 2.0) * w * 0.07f).toFloat()
                    val b4y = h * 0.3f + (Math.sin(driftRad * 1.6) * h * 0.12f).toFloat()
                    val b4r = w * (0.08f + p * 0.18f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.45f * p).coerceAtMost(0.6f)),
                                Color.Transparent
                            ),
                            center = Offset(b4x, b4y),
                            radius = b4r
                        ),
                        radius = b4r,
                        center = Offset(b4x, b4y)
                    )

                    // Blob 5 — bottom-right, delayed bloom
                    val b5x = w * 0.62f + (Math.sin(driftRad * 1.2) * w * 0.05f).toFloat()
                    val b5y = h * 0.65f + (Math.cos(driftRad * 1.8) * h * 0.1f).toFloat()
                    val b5r = w * (0.04f + p * 0.22f)
                    val b5alpha = ((p - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.5f * b5alpha).coerceAtMost(0.7f)),
                                Color.White.copy(alpha = (0.15f * b5alpha).coerceAtMost(0.25f)),
                                Color.Transparent
                            ),
                            center = Offset(b5x, b5y),
                            radius = b5r
                        ),
                        radius = b5r,
                        center = Offset(b5x, b5y)
                    )

                    // Near completion: soft full-width veil
                    if (p > 0.7f) {
                        val veilAlpha = ((p - 0.7f) / 0.3f).coerceIn(0f, 1f) * 0.6f
                        drawRect(
                            color = Color.White.copy(alpha = veilAlpha),
                            topLeft = Offset.Zero,
                            size = size
                        )
                    }
                }
            }
        }

        // Single text layer — no overlay mask
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (!isEnabled) {
                Text(
                    text = "Enter habit name to commit",
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            } else if (isCommitted) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = committedFg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Committed",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = committedFg
                )
            } else if (isHolding) {
                Text(
                    text = "Keep Holding...",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (holdProgress > 0.65f) Color(0xFF121214) else idleTextColor
                )
            } else {
                Text(
                    text = "Hold to Commit",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = idleTextColor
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
        
        Button(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditReminderSheet(
    initialReminderTime: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    val triggerHaptic = rememberHapticTrigger()
    var reminderTimes by remember { mutableStateOf(initialReminderTime?.split(",")?.filter { it.isNotBlank() } ?: listOf<String>()) }
    var currentReminderHour by remember { mutableStateOf("08") }
    var currentReminderMinute by remember { mutableStateOf("00") }
    var currentAmPm by remember { mutableStateOf("AM") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(NeonPurple.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "Edit Reminder Time",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quick Presets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(Triple("08:00", "08:00 AM", "08"), Triple("13:00", "01:00 PM", "01"), Triple("20:00", "08:00 PM", "08")).forEach { (t24, label, hStr) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (t24 in reminderTimes) CyberTeal.copy(alpha = 0.2f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    triggerHaptic(40L)
                                    if (t24 !in reminderTimes) reminderTimes = reminderTimes + t24
                                }
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                // Added times list chips
                val parseFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                val displayFormat = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                reminderTimes.forEach { time ->
                    val displayTime = try {
                        parseFormat.parse(time)?.let { displayFormat.format(it) } ?: time
                    } catch (e: Exception) { time }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(displayTime, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            IconButton(onClick = {
                                triggerHaptic(40L)
                                reminderTimes = reminderTimes.filter { it != time }
                            }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Time picker inputs
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = currentReminderHour,
                        onValueChange = { if (it.length <= 2 && (it.isEmpty() || (it.toIntOrNull() ?: 0) in 0..12)) currentReminderHour = it },
                        label = { Text("HH", fontSize = 10.sp) },
                        modifier = Modifier.width(68.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    Text(" : ", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                    OutlinedTextField(
                        value = currentReminderMinute,
                        onValueChange = { if (it.length <= 2 && (it.isEmpty() || (it.toIntOrNull() ?: 0) in 0..59)) currentReminderMinute = it },
                        label = { Text("MM", fontSize = 10.sp) },
                        modifier = Modifier.width(68.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable {
                                    triggerHaptic(40L)
                                    currentAmPm = "AM"
                                }
                                .background(if (currentAmPm == "AM") NeonPurple else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 14.dp)
                        ) {
                            Text("AM", color = if (currentAmPm == "AM") Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clickable {
                                    triggerHaptic(40L)
                                    currentAmPm = "PM"
                                }
                                .background(if (currentAmPm == "PM") NeonPurple else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 14.dp)
                        ) {
                            Text("PM", color = if (currentAmPm == "PM") Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { 
                            if (currentReminderHour.isNotEmpty() && currentReminderMinute.isNotEmpty()) {
                                triggerHaptic(40L)
                                var hInt = currentReminderHour.toIntOrNull() ?: 8
                                if (hInt == 0) hInt = 12
                                var h24 = hInt
                                if (currentAmPm == "AM" && h24 == 12) h24 = 0
                                if (currentAmPm == "PM" && h24 < 12) h24 += 12
                                val h = h24.toString().padStart(2, '0')
                                val m = currentReminderMinute.padStart(2, '0')
                                val formattedTime = "$h:$m"
                                if (formattedTime !in reminderTimes) {
                                    reminderTimes = reminderTimes + formattedTime
                                }
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(NeonPurple)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Time", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                Button(
                    onClick = {
                        triggerHaptic(40L)
                        val finalTimes = if (reminderTimes.isEmpty() && currentReminderHour.isNotEmpty() && currentReminderMinute.isNotEmpty()) {
                            var hInt = currentReminderHour.toIntOrNull() ?: 8
                            if (hInt == 0) hInt = 12
                            var h24 = hInt
                            if (currentAmPm == "AM" && h24 == 12) h24 = 0
                            if (currentAmPm == "PM" && h24 < 12) h24 += 12
                            val h = h24.toString().padStart(2, '0')
                            val m = currentReminderMinute.padStart(2, '0')
                            listOf("$h:$m")
                        } else {
                            reminderTimes
                        }
                        onConfirm(if (finalTimes.isEmpty()) null else finalTimes.joinToString(","))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Save Reminder Time", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

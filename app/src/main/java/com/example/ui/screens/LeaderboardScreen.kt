package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.Habit
import com.example.data.LeaderboardEntry
import com.example.data.OpenToday
import com.example.data.ScoreBreakdown
import com.example.data.StreakMilestone
import com.example.ui.RankPromotion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

@Composable
fun ThreeDotsLoadingScreen(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "monochromeThreeDots")
    val dotColor = MaterialTheme.colorScheme.onBackground

    val dot1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1Alpha"
    )

    val dot2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2Alpha"
    )

    val dot3Alpha by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3Alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { alpha = dot1Alpha }
                    .background(dotColor, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { alpha = dot2Alpha }
                    .background(dotColor, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { alpha = dot3Alpha }
                    .background(dotColor, CircleShape)
            )
        }
    }
}


@Composable
fun UserAvatar(
    photoUrl: String,
    displayName: String,
    isCurrentUser: Boolean = false,
    currentSelectedAvatarIndex: Int = 1,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
    avatar: String = "",
    animated: Boolean = true
) {
    // The signed-in user's own avatar comes from local prefs so edits show up instantly.
    val prefs = com.example.data.ThemePreferences.getInstance(androidx.compose.ui.platform.LocalContext.current)
    val myConfig by prefs.avatarConfig.collectAsState()
    com.example.ui.avatar.AvatarView(
        encodedConfig = if (isCurrentUser) myConfig else avatar,
        legacyIndex = if (isCurrentUser) currentSelectedAvatarIndex else photoUrl.toIntOrNull(),
        fallbackSeed = displayName,
        size = size,
        animated = animated,
        contentDescription = displayName,
        modifier = modifier
    )
}

fun getAvatarDrawableRes(index: Int): Int {
    return when (index) {
        1 -> com.example.R.drawable.av1
        2 -> com.example.R.drawable.av2
        3 -> com.example.R.drawable.av3
        4 -> com.example.R.drawable.av4
        5 -> com.example.R.drawable.av5
        6 -> com.example.R.drawable.av6
        7 -> com.example.R.drawable.av7
        8 -> com.example.R.drawable.av8
        9 -> com.example.R.drawable.av9
        else -> com.example.R.drawable.av1
    }
}

/** The people in the order of points, or of streaks. */
internal fun ranked(entries: List<LeaderboardEntry>, byStreak: Boolean): List<LeaderboardEntry> =
    if (byStreak) entries.sortedWith(compareByDescending<LeaderboardEntry> { it.currentStreak }.thenByDescending { it.score }) else entries

/** How far it is to the person above, or how far ahead the first one is. */
internal fun standing(ranked: List<LeaderboardEntry>, userId: String?, byStreak: Boolean = false): String {
    val index = ranked.indexOfFirst { it.userId == userId }
    if (index < 0) return ""
    val isFirst = index == 0
    val other = ranked.getOrNull(if (isFirst) 1 else index - 1) ?: return "You’re the first one here"
    fun value(entry: LeaderboardEntry) = if (byStreak) entry.currentStreak else entry.score
    val gap = kotlin.math.abs(value(ranked[index]) - value(other))
    val name = nameOf(other)
    return when {
        gap == 0 -> "Level with $name"
        else -> "${if (byStreak) days(gap) else points(gap)} ${if (isFirst) "ahead of" else "behind"} $name"
    }
}

/** What finishing today's habits would do for the place. */
internal fun tip(ranked: List<LeaderboardEntry>, userId: String?, open: OpenToday, byStreak: Boolean): String {
    if (byStreak) return "A streak only grows a day at a time. Keep yours going."
    if (open.habits == 0) return "Everything is done for today."
    val index = ranked.indexOfFirst { it.userId == userId }
    val gap = if (index > 0) ranked[index - 1].score - ranked[index].score else 0
    val what = if (open.habits == 1) "Finish today’s habit" else "Finish today’s ${open.habits} habits"
    return "$what for ${points(open.points)}" + if (index > 0 && open.points > gap) " and you pass." else "."
}

private fun nameOf(entry: LeaderboardEntry) = entry.displayName.trim().ifEmpty { "Anonymous" }

internal fun ordinal(number: Int): String = "$number" + when {
    number % 100 in 11..13 -> "th"
    number % 10 == 1 -> "st"
    number % 10 == 2 -> "nd"
    number % 10 == 3 -> "rd"
    else -> "th"
}

/**
 * The leaderboard. People who have not joined see what joining would show about them.
 *
 * @param isJoined the user's choice; whoever has an entry is on the board, whatever the choice says
 */
@Composable
fun LeaderboardTab(
    leaderboardEntries: ImmutableListWrapper<LeaderboardEntry>,
    isLoading: Boolean = false,
    pendingRankPromotion: RankPromotion? = null,
    currentSelectedAvatarIndex: Int = 1,
    onPromotionAnimationComplete: () -> Unit = {},
    currentUserId: String? = Firebase.auth.currentUser?.uid,
    isJoined: Boolean = true,
    userName: String = "",
    score: Int = 0,
    dayStreak: Int = 0,
    openToday: OpenToday = OpenToday(0, 0),
    onJoin: () -> Unit = {},
    onOpenPoints: () -> Unit = {},
    onSharing: () -> Unit = {},
    onInvite: () -> Unit = {}
) {
    var byStreak by rememberSaveable { mutableStateOf(false) }
    val oldRank = pendingRankPromotion?.oldRank ?: 0
    val newRank = pendingRankPromotion?.newRank ?: 0
    val isPromotionValid = oldRank > newRank && newRank > 0
    var isPromotionLoading by remember(pendingRankPromotion) { mutableStateOf(isPromotionValid) }
    var isAnimatingPromotion by remember(pendingRankPromotion) { mutableStateOf(false) }
    val animProgress = remember(pendingRankPromotion) { androidx.compose.animation.core.Animatable(0f) }

    // A row and the space below it, which is how far a row moves for one rank
    val itemHeightPx = with(LocalDensity.current) { (RowHeight + RowSpace).toPx() }

    LaunchedEffect(pendingRankPromotion) {
        if (isPromotionValid) {
            isPromotionLoading = true
            // Enforce loading animation screen first
            kotlinx.coroutines.delay(600)
            isPromotionLoading = false

            // Brief frame pause for layout settling
            kotlinx.coroutines.delay(100)

            isAnimatingPromotion = true
            animProgress.snapTo(0f)
            animProgress.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing))

            kotlinx.coroutines.delay(300)
            isAnimatingPromotion = false
            onPromotionAnimationComplete()
        }
    }

    if (isLoading || isPromotionLoading) {
        ThreeDotsLoadingScreen()
        return
    }
    val list = remember(leaderboardEntries, byStreak) { ranked(leaderboardEntries, byStreak) }
    val place = list.indexOfFirst { it.userId == currentUserId } + 1
    val isOnBoard = place > 0

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("leaderboard_list").padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        if (!isOnBoard) {
            item(key = "join") {
                if (isJoined) FoxPanel(
                    R.drawable.fox_pose_run, "You’re joining", "Your place shows up in a moment.", Modifier.testTag("leaderboard_panel")
                ) else JoinPanel(leaderboardEntries.count { it.score > score } + 1, onJoin)
            }
            if (!isJoined) item(key = "preview") {
                Preview(leaderboardEntries.count { it.score > score } + 1, userName, score, dayStreak, currentSelectedAvatarIndex)
            }
            if (list.isNotEmpty()) item(key = "now") { SectionTitle("On the board now", modifier = Modifier.padding(start = 4.dp, top = 6.dp)) }
        } else {
            item(key = "panel") {
                PlacePanel(place, list.size, standing(list, currentUserId, byStreak), if (list.size == 1) "It’s more fun with someone to chase." else tip(list, currentUserId, openToday, byStreak))
            }
            if (list.size > 1) item(key = "by") {
                Choice(listOf(false to "Points", true to "Streak"), byStreak, "leaderboard_by") { byStreak = it }
            }
        }
        if (list.size >= 3 || isOnBoard) item(key = "podium") { Podium(list, currentUserId, currentSelectedAvatarIndex, byStreak) }
        val rest = if (list.size >= 3 || isOnBoard) list.drop(3) else list
        if (rest.isNotEmpty()) item(key = "rest") {
            Column(verticalArrangement = Arrangement.spacedBy(RowSpace)) {
                rest.forEachIndexed { index, entry ->
                    val rank = list.size - rest.size + index + 1
                    val isUser = entry.userId == currentUserId
                    var offsetPx = 0f
                    var shownRank = rank
                    if (isPromotionValid && isAnimatingPromotion && !byStreak) {
                        val progress = animProgress.value
                        if (isUser) {
                            offsetPx = (1f - progress) * ((oldRank - newRank) * itemHeightPx)
                            shownRank = (oldRank - (oldRank - newRank) * progress).roundToInt().coerceIn(newRank, oldRank)
                        } else if (rank in (newRank + 1)..oldRank) {
                            offsetPx = (progress - 1f) * itemHeightPx
                            shownRank = (rank - 1 + progress).roundToInt().coerceIn(rank - 1, rank)
                        }
                    }
                    LeaderboardRow(
                        rank = shownRank, entry = entry, isCurrentUser = isUser, currentSelectedAvatarIndex = currentSelectedAvatarIndex, byStreak = byStreak,
                        modifier = Modifier.zIndex(if (isUser && isAnimatingPromotion) 10f else 1f).graphicsLayer { translationY = offsetPx }
                    )
                }
            }
        }
        item(key = "actions") {
            TabCard {
                if (isOnBoard) {
                    LinkRow(Icons.Rounded.Star, "Where your points come from", points(score), "open_points", onOpenPoints)
                    RowDivider(6)
                }
                LinkRow(Icons.Rounded.PersonAdd, "Invite a friend", "Send them the app", "invite_friend", onInvite)
                RowDivider(6)
                LinkRow(Icons.Rounded.Lock, "Others never see your habits", "Change what you share", "open_sharing", onSharing)
            }
        }
    }
}

private val RowHeight = 66.dp
private val RowSpace = 4.dp

/** The leaderboard can only be read with an account. */
@Composable
internal fun LeaderboardSignIn(onSignIn: () -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)
) {
    FoxPage(R.drawable.fox_pose_hello, "The leaderboard needs an account", "Your habits and streaks come with you.") {
        BigButton("Create account or sign in", "leaderboard_sign_in", onSignIn, ground = Color.White, ink = FoxPurple)
    }
}

@Composable
private fun FoxPage(@DrawableRes pose: Int, title: String, detail: String, tag: String = "", action: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(PanelShape).background(FoxPurple).testTag(tag).padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Image(painterResource(pose), contentDescription = null, modifier = Modifier.height(150.dp))
    Spacer(Modifier.height(12.dp))
    Text(title, style = PanelTitle, textAlign = TextAlign.Center)
    Spacer(Modifier.height(5.dp))
    Text(detail, fontSize = 16.sp, lineHeight = 22.sp, color = OnFox, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    action()
}

@Composable
private fun JoinPanel(place: Int, onJoin: () -> Unit) = FoxPage(
    R.drawable.fox_pose_hello, "You would be ${ordinal(place)}", "Nobody can see you yet. Join when you feel like some company.", "leaderboard_panel"
) { BigButton("Join the board", "join_board", onJoin, ground = Color.White, ink = FoxPurple) }

@Composable
private fun Preview(place: Int, name: String, score: Int, dayStreak: Int, avatarIndex: Int) = TabCard {
    CardTitle("This is all they would see")
    Spacer(Modifier.height(10.dp))
    val me = LeaderboardEntry(userId = "me", displayName = name, score = score, currentStreak = dayStreak)
    LeaderboardRow(place, me, isCurrentUser = true, currentSelectedAvatarIndex = avatarIndex, byStreak = false, shownName = name.ifBlank { "Your name" })
    Spacer(Modifier.height(10.dp))
    Text("Never your habits or your email.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PlacePanel(place: Int, count: Int, gap: String, tip: String) = Row(
    Modifier.fillMaxWidth().clip(PanelShape).background(FoxPurple).testTag("leaderboard_panel").semantics(mergeDescendants = true) { }
) {
    Column(Modifier.weight(1f).padding(start = 20.dp, top = 14.dp, bottom = 18.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$place", style = PanelTitle.copy(fontSize = 44.sp, lineHeight = 48.sp))
            Text(" of $count", Modifier.padding(bottom = 7.dp), fontSize = 17.sp, color = OnFox)
        }
        Text(gap, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(3.dp))
        Text(tip, fontSize = 15.sp, lineHeight = 20.sp, color = OnFox)
    }
    Image(
        painterResource(if (place <= 3) R.drawable.fox_pose_wink else R.drawable.fox_pose_run), contentDescription = null,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp).width(108.dp).align(Alignment.Bottom).offset(y = 8.dp)
    )
}

/** The first three. A step without anybody on it is still free. */
@Composable
private fun Podium(entries: List<LeaderboardEntry>, currentUserId: String?, currentSelectedAvatarIndex: Int, byStreak: Boolean) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("podium"),
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom
) {
    val colors = MaterialTheme.colorScheme
    val pale = if (isDark()) Color(0xFF6E3A12) else Color(0xFFF9D3B4)
    for ((rank, height) in listOf(2 to 62.dp, 1 to 92.dp, 3 to 44.dp)) {
        val entry = entries.getOrNull(rank - 1)
        val isUser = entry != null && entry.userId == currentUserId
        val size = if (rank == 1) 86.dp else 68.dp
        val step = if (rank == 1) FoxOrange else pale
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) { stateDescription = "${ordinal(rank)} place" },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (entry == null) Box(Modifier.size(size).border(3.dp, colors.onSurface.copy(alpha = .16f), CircleShape))
            else Box(Modifier.size(size).clip(CircleShape).background(step).padding(4.dp)) {
                UserAvatar(
                    photoUrl = entry.photoUrl, displayName = nameOf(entry), isCurrentUser = isUser,
                    currentSelectedAvatarIndex = currentSelectedAvatarIndex, size = size - 8.dp, avatar = entry.avatar
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (entry == null) "Free" else if (isUser) "You" else nameOf(entry), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = if (isUser) accent() else if (entry == null) colors.onSurfaceVariant else colors.onSurface
            )
            Text(
                if (entry == null) "" else if (byStreak) days(entry.currentStreak) else points(entry.score),
                fontSize = 13.sp, color = colors.onSurfaceVariant, maxLines = 1
            )
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(step),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$rank",
                    style = PanelTitle.copy(fontSize = 29.sp, lineHeight = 33.sp, color = if (rank == 1) Color(0xFF2B0F00) else if (isDark()) Color(0xFFFFD9BC) else Color(0xFF6E2F05))
                )
            }
        }
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean,
    currentSelectedAvatarIndex: Int,
    byStreak: Boolean,
    modifier: Modifier = Modifier,
    shownName: String = if (isCurrentUser) "You" else nameOf(entry)
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isCurrentUser) accent().copy(alpha = .14f) else Color.Transparent)
            .then(if (isCurrentUser) Modifier.border(2.dp, accent(), RoundedCornerShape(20.dp)) else Modifier)
            .testTag("leaderboard_row_${entry.userId}")
            .semantics(mergeDescendants = true) { }
            .heightIn(min = RowHeight)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$rank", Modifier.width(30.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        UserAvatar(
            photoUrl = entry.photoUrl, displayName = nameOf(entry), isCurrentUser = isCurrentUser,
            currentSelectedAvatarIndex = currentSelectedAvatarIndex, size = 46.dp, avatar = entry.avatar
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(shownName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (byStreak) points(entry.score) else "${number(entry.currentStreak)} day streak", fontSize = 14.sp, color = colors.onSurfaceVariant, maxLines = 1)
        }
        Text(number(if (byStreak) entry.currentStreak else entry.score), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
    }
}

/** Every point the user has, and where it came from. */
@Composable
fun PointsPage(
    score: ScoreBreakdown,
    habits: List<Habit>,
    completions: Int,
    milestones: List<StreakMilestone>,
    openToday: OpenToday,
    onBack: () -> Unit
) = SubPage("Your points", onBack, "points_page") {
    val colors = MaterialTheme.colorScheme
    val level = score.levelInfo
    Column {
        Text(number(score.totalScore), fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold, color = colors.onBackground)
        Text("Level ${level.level}, ${level.title}", fontSize = 16.sp, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        FilledBar(level.progressPercent, 12, colors.primary)
        Spacer(Modifier.height(6.dp))
        val missing = level.nextLevelXp - level.currentLevelXp
        if (level.level < 15 && missing > 0) Text("${points(missing)} to level ${level.level + 1}", fontSize = 14.sp, color = colors.onSurfaceVariant)
    }
    val parts = listOf(score.basePoints, score.streakSynergyPoints, score.perfectDayBonus, score.milestoneBonus)
    val largest = parts.max().coerceAtLeast(1)
    val longest = habits.maxByOrNull { it.streak }?.takeIf { it.streak > 0 }
    val perfectDays = score.perfectDayBonus / 25
    val reached = milestones.filter { it.isAchieved }.map { it.targetStreak }
    TabCard {
        CardTitle("Where they come from")
        Spacer(Modifier.height(10.dp))
        PointsPart(Icons.Rounded.Check, "Habits done", if (completions == 1) "1 time" else "${number(completions)} times", parts[0], largest)
        RowDivider()
        PointsPart(Icons.Rounded.LocalFireDepartment, "Streaks", longest?.let { "Longest running: ${it.name}" } ?: "None running yet", parts[1], largest)
        RowDivider()
        PointsPart(Icons.Rounded.Pets, "Perfect days", "$perfectDays in the last 30 days, 25 points each", parts[2], largest)
        RowDivider()
        PointsPart(
            Icons.Rounded.Star, "Milestones", if (reached.isEmpty()) "The first one is at 3 days in a row" else "${reached.joinToString(" and ") { days(it) }} in a row", parts[3], largest
        )
        RowDivider()
        Row(Modifier.semantics(mergeDescendants = true) { }) {
            Text("Together", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(number(parts.sum()), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(accent().copy(alpha = .14f)).padding(16.dp)) {
        Row(Modifier.semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
            Text("Consistency bonus", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text("× ${String.format(java.util.Locale.getDefault(), "%.2f", score.consistencyMultiplier)}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        }
        val percent = ((score.consistencyMultiplier - 1) * 200).roundToInt()
        Text(
            "You did $percent% of your habits in the last 30 days." + if (percent < 100) " Doing all of them makes it × 1.5." else " It can’t get any better.",
            fontSize = 14.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant
        )
        RowDivider()
        Row(Modifier.semantics(mergeDescendants = true) { }) {
            Text("Your points", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(number(score.totalScore), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        }
    }
    FoxStrip(
        if (openToday.habits == 0) R.drawable.fox_pose_wink else R.drawable.fox_pose_run,
        when (openToday.habits) {
            0 -> "Everything is done for today."
            1 -> "Finish today’s habit and you gain ${points(openToday.points)}."
            else -> "Finish today’s ${openToday.habits} habits and you gain ${points(openToday.points)}."
        }
    )
}

@Composable
private fun PointsPart(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String, value: Int, largest: Int) =
    Column(Modifier.semantics(mergeDescendants = true) { }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent(), modifier = Modifier.size(23.dp))
            RowTexts(title, detail, Modifier.weight(1f).padding(horizontal = 11.dp))
            Text(number(value), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(8.dp))
        FilledBar(value.toFloat() / largest)
    }

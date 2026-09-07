package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaderboardEntry
import com.example.data.ScoringEngine
import com.example.ui.theme.CyberTeal
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StreakRose
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import androidx.compose.foundation.border
import com.example.ui.components.SkeletonLeaderboardCard
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.example.ui.RankPromotion
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.SubcomposeAsyncImage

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
    modifier: Modifier = Modifier
) {
    val parsedInt = photoUrl.toIntOrNull()
    val avatarRes = remember(photoUrl, isCurrentUser, currentSelectedAvatarIndex, displayName) {
        when {
            isCurrentUser -> getAvatarDrawableRes(currentSelectedAvatarIndex)
            parsedInt != null && parsedInt in 1..9 -> getAvatarDrawableRes(parsedInt)
            else -> {
                val seed = if (displayName.isNotEmpty()) displayName else "User"
                val hash = kotlin.math.abs(seed.hashCode())
                getAvatarDrawableRes((hash % 9) + 1)
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = avatarRes),
            contentDescription = displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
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

@Composable
fun LeaderboardTab(
    leaderboardEntries: ImmutableListWrapper<LeaderboardEntry>,
    isLoading: Boolean = false,
    pendingRankPromotion: RankPromotion? = null,
    currentSelectedAvatarIndex: Int = 1,
    onPromotionAnimationComplete: () -> Unit = {}
) {
    val currentUserId = Firebase.auth.currentUser?.uid
    var selectedEntryForBreakdown by remember { mutableStateOf<LeaderboardEntry?>(null) }
    val onListClick = remember { { entry: LeaderboardEntry -> selectedEntryForBreakdown = entry } }

    val listState = rememberLazyListState()

    val oldRank = pendingRankPromotion?.oldRank ?: 0
    val newRank = pendingRankPromotion?.newRank ?: 0
    val isPromotionValid = remember(pendingRankPromotion) {
        pendingRankPromotion != null && oldRank > newRank && oldRank > 0 && newRank > 0
    }

    var isPromotionLoading by remember(pendingRankPromotion) { mutableStateOf(isPromotionValid) }
    var isAnimatingPromotion by remember(pendingRankPromotion) { mutableStateOf(false) }
    val animProgress = remember(pendingRankPromotion) { androidx.compose.animation.core.Animatable(0f) }

    val density = LocalDensity.current
    val itemHeightPx = with(density) { 82.dp.toPx() }

    val effectiveLoading = isLoading || isPromotionLoading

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

            // Ultra-smooth glide animation
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing)
            )

            kotlinx.coroutines.delay(300)
            isAnimatingPromotion = false
            onPromotionAnimationComplete()
        }
    }

    if (effectiveLoading) {
        ThreeDotsLoadingScreen()
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Header
            item {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Leaderboard",
                            tint = NeonPurple,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Leaderboard",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Fair Scoring • Tap any member to view detailed score breakdown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Top 3 Podium
            if (leaderboardEntries.size >= 3) {
                item {
                    val top3 = remember(leaderboardEntries, isAnimatingPromotion, animProgress.value) {
                        val baseTop3 = leaderboardEntries.take(3).toMutableList()
                        if (isPromotionValid && isAnimatingPromotion && animProgress.value < 0.85f) {
                            if (oldRank <= 3 && newRank <= 3 && baseTop3.size >= oldRank) {
                                val userEntry = baseTop3.removeAt(newRank - 1)
                                baseTop3.add(oldRank - 1, userEntry)
                            }
                        }
                        baseTop3
                    }
                    val onPodiumClick = remember { { entry: LeaderboardEntry -> selectedEntryForBreakdown = entry } }
                    PodiumSection(
                        entries = top3,
                        currentUserId = currentUserId,
                        currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                        onItemClick = onPodiumClick
                    )
                }
            }

            // Empty state
            if (leaderboardEntries.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.GroupAdd,
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No entries yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Invite friends and start tracking habits together!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Full rankings list
            if (leaderboardEntries.isNotEmpty()) {
                item {
                    Text(
                        text = "Full Rankings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                itemsIndexed(
                    items = leaderboardEntries,
                    key = { index, entry -> if (entry.userId.isNotEmpty()) entry.userId else index.toString() }
                ) { index, entry ->
                    val rank = index + 1
                    val isUser = entry.userId == currentUserId

                    var cardYOffsetPx = 0f
                    var isUserCardPromoting = false
                    var cardDisplayedRank = rank

                    if (isPromotionValid && isAnimatingPromotion) {
                        val progress = animProgress.value

                        if (isUser) {
                            isUserCardPromoting = true
                            val deltaRanks = oldRank - newRank
                            cardYOffsetPx = (1f - progress) * (deltaRanks * itemHeightPx)
                            cardDisplayedRank = (oldRank - (oldRank - newRank) * progress).roundToInt().coerceIn(newRank, oldRank)
                        } else if (rank in (newRank + 1)..oldRank) {
                            cardYOffsetPx = (1f - progress) * (-1f * itemHeightPx)
                            val prevRank = rank - 1
                            cardDisplayedRank = (prevRank + (1 * progress)).roundToInt().coerceIn(prevRank, rank)
                        }
                    }

                    LeaderboardCard(
                        rank = rank,
                        overrideDisplayedRank = cardDisplayedRank,
                        entry = entry,
                        isCurrentUser = isUser,
                        currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                        isPromoting = isUserCardPromoting,
                        animProgress = animProgress.value,
                        yOffsetPx = cardYOffsetPx,
                        onClick = onListClick
                    )
                }
            }
        }
    }

    if (selectedEntryForBreakdown != null) {
        ScoreBreakdownSheet(
            entry = selectedEntryForBreakdown!!,
            currentSelectedAvatarIndex = currentSelectedAvatarIndex,
            isCurrentUser = selectedEntryForBreakdown!!.userId == currentUserId,
            onDismiss = { selectedEntryForBreakdown = null }
        )
    }
}

@Composable
fun PodiumSection(
    entries: List<LeaderboardEntry>,
    currentUserId: String?,
    currentSelectedAvatarIndex: Int = 1,
    onItemClick: (LeaderboardEntry) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = if (!isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            // 2nd place
            if (entries.size > 1) {
                PodiumItem(
                    rank = 2,
                    entry = entries[1],
                    height = 90.dp,
                    color = if (isDark) Color(0xFFC0C0C0) else Color(0xFFA8A8A8),
                    isCurrentUser = entries[1].userId == currentUserId,
                    currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                    onClick = onItemClick
                )
            }
            // 1st place
            PodiumItem(
                rank = 1,
                entry = entries[0],
                height = 120.dp,
                color = if (isDark) Color(0xFFFFD700) else Color(0xFFE8C200),
                isCurrentUser = entries[0].userId == currentUserId,
                currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                onClick = onItemClick
            )
            // 3rd place
            if (entries.size > 2) {
                PodiumItem(
                    rank = 3,
                    entry = entries[2],
                    height = 70.dp,
                    color = if (isDark) Color(0xFFCD7F32) else Color(0xFFB5702C),
                    isCurrentUser = entries[2].userId == currentUserId,
                    currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                    onClick = onItemClick
                )
            }
        }
    }
}

@Composable
fun PodiumItem(
    rank: Int,
    entry: LeaderboardEntry,
    height: androidx.compose.ui.unit.Dp,
    color: Color,
    isCurrentUser: Boolean,
    currentSelectedAvatarIndex: Int = 1,
    onClick: (LeaderboardEntry) -> Unit = {}
) {
    val medal = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> ""
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(100.dp)
            .clickable { onClick(entry) }
    ) {
        // Avatar
        UserAvatar(
            photoUrl = entry.photoUrl,
            displayName = entry.displayName,
            isCurrentUser = isCurrentUser,
            currentSelectedAvatarIndex = currentSelectedAvatarIndex,
            size = 48.dp
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = medal,
            fontSize = 18.sp
        )

        Text(
            text = entry.displayName,
            fontSize = 12.sp,
            fontWeight = if (isCurrentUser) FontWeight.Bold else FontWeight.Medium,
            color = if (isCurrentUser) NeonPurple else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Score pillar
        Box(
            modifier = Modifier
                .width(60.dp)
                .height(height)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(color, color.copy(alpha = 0.55f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${entry.score}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF1A1A1A)
                )
                Text(
                    text = "pts",
                    fontSize = 10.sp,
                    color = Color(0xFF1A1A1A).copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
fun LeaderboardCard(
    rank: Int,
    overrideDisplayedRank: Int = rank,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean,
    currentSelectedAvatarIndex: Int = 1,
    isPromoting: Boolean = false,
    animProgress: Float = 1f,
    oldRank: Int = 0,
    newRank: Int = 0,
    yOffsetPx: Float = 0f,
    onClick: (LeaderboardEntry) -> Unit = {}
) {
    val displayedRank = overrideDisplayedRank

    val rankColor = when (displayedRank) {
        1 -> Color(0xFFFFD700)
        2 -> Color(0xFFC0C0C0)
        3 -> Color(0xFFCD7F32)
        else -> if (isCurrentUser) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    }
    
    val rankTextColor = when {
        displayedRank == 1 && !isCurrentUser -> Color(0xFFB8860B)
        displayedRank == 2 && !isCurrentUser -> Color(0xFF757575)
        displayedRank == 3 && !isCurrentUser -> Color(0xFFA0522D)
        isCurrentUser -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val borderModifier = if (isCurrentUser) {
        Modifier.border(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.35f),
            shape = RoundedCornerShape(14.dp)
        )
    } else {
        Modifier
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) NeonPurple
                             else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isPromoting) 10f else 1f)
            .graphicsLayer {
                translationY = yOffsetPx
            }
            .then(borderModifier)
            .clickable { onClick(entry) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rank number
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrentUser) Color.White.copy(alpha = 0.25f)
                        else if (displayedRank <= 3) rankColor.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$displayedRank",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (isCurrentUser) Color.White else if (displayedRank <= 3) rankTextColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Avatar
            UserAvatar(
                photoUrl = entry.photoUrl,
                displayName = entry.displayName,
                isCurrentUser = isCurrentUser,
                currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                size = 42.dp
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (isCurrentUser) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Whatshot,
                            contentDescription = "Streak",
                            tint = if (isCurrentUser) Color.White else StreakRose,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${entry.currentStreak}d",
                            fontSize = 11.sp,
                            color = if (isCurrentUser) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Completions",
                            tint = if (isCurrentUser) Color.White else CyberTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${entry.totalCompletions}",
                            fontSize = 11.sp,
                            color = if (isCurrentUser) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Score
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(
                        if (isCurrentUser) Color.White.copy(alpha = 0.22f)
                        else if (rank <= 3) rankColor.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${entry.score}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (isCurrentUser) Color.White else if (rank <= 3) rankTextColor else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "pts",
                    fontSize = 9.sp,
                    color = if (isCurrentUser) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreBreakdownSheet(
    entry: LeaderboardEntry,
    currentSelectedAvatarIndex: Int = 1,
    isCurrentUser: Boolean = false,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Black.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // User avatar header
            UserAvatar(
                photoUrl = entry.photoUrl,
                displayName = entry.displayName,
                isCurrentUser = isCurrentUser,
                currentSelectedAvatarIndex = currentSelectedAvatarIndex,
                size = 64.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            // Level chip
            val levelInfo = ScoringEngine.calculateLevelInfo(entry.score)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NeonPurple.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Level ${levelInfo.level}: ${levelInfo.title}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonPurple
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Total Score Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("TOTAL FAIR SCORE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${entry.score} pts",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NeonPurple
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // XP Progress bar
                    LinearProgressIndicator(
                        progress = { levelInfo.progressPercent },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = CyberTeal,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${levelInfo.currentLevelXp} / ${levelInfo.nextLevelXp} XP to Level ${levelInfo.level + 1}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Score Breakdown Details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Breakdown Rows
            val basePts = if (entry.basePoints > 0) entry.basePoints else (entry.totalCompletions * 10)
            BreakdownItemRow(icon = Icons.Default.CheckCircle, iconTint = CyberTeal, title = "Base Completion Points", value = "+$basePts pts")
            BreakdownItemRow(icon = Icons.Default.Whatshot, iconTint = StreakRose, title = "Multi-Habit Streak Synergy", value = "+${entry.streakSynergyPoints} pts")
            BreakdownItemRow(icon = Icons.Default.Bolt, iconTint = Color(0xFFFFB300), title = "30-Day Consistency Multiplier", value = "${String.format("%.2f", entry.consistencyMultiplier)}x")
            BreakdownItemRow(icon = Icons.Default.Star, iconTint = NeonPurple, title = "Perfect Day Bonuses", value = "+${entry.perfectDayBonus} pts")
            BreakdownItemRow(icon = Icons.Default.MilitaryTech, iconTint = Color(0xFF4CAF50), title = "Milestone Achievements", value = "+${entry.milestoneBonus} pts")

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun BreakdownItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = iconTint)
    }
}

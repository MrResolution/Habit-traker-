package com.example.ui.celebration

import android.app.Activity
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.provider.Settings
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.HabitActivity
import com.example.ui.HabitCelebration
import com.example.ui.theme.NeonPurple
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One fox: its clip, what it says, and when (in the clip) it says it.
 * The clips are made by app-animations/render-app-clips.mjs.
 */
internal enum class FoxScene(@RawRes val clip: Int, val headline: String, val headlineAtMs: Long) {
    WATER(R.raw.fox_water, "Bottle empty!", 960),
    GYM(R.raw.fox_gym, "Beast mode!", 900),
    MEDITATION(R.raw.fox_meditation, "Mind cleared!", 1420),
    READING(R.raw.fox_reading, "Plot twist!", 1120),
    RUNNING(R.raw.fox_running, "Runner’s high!", 940),
    SLEEP(R.raw.fox_sleep, "Well rested!", 1050),
    STUDY(R.raw.fox_study, "Big brain!", 1060),
    DANCE(R.raw.fox_dance, "Habit done!", 1080);

    companion object {
        fun of(activity: HabitActivity): FoxScene = when (activity) {
            HabitActivity.WATER -> WATER
            HabitActivity.GYM -> GYM
            HabitActivity.MEDITATION -> MEDITATION
            HabitActivity.READING -> READING
            HabitActivity.RUNNING -> RUNNING
            HabitActivity.SLEEP -> SLEEP
            HabitActivity.STUDY -> STUDY
            HabitActivity.OTHER -> DANCE
        }
    }
}

internal fun headlineFor(celebration: HabitCelebration): String =
    if (celebration.isPerfectDay) "Perfect day!" else FoxScene.of(celebration.activity).headline

internal fun streakUnit(streak: Int, isWeekly: Boolean): String = when {
    isWeekly -> if (streak == 1) "week" else "weeks"
    else -> if (streak == 1) "day" else "days"
}

/** False when the user turned animations off in the system settings. */
fun areAnimationsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

private val SceneColor = Color(0xFF6D247F) // the background baked into the clips
private val FlameColor = Color(0xFFFFB35C)
private const val CLIP_WIDTH = 720f
private const val CLIP_HEIGHT = 1560f
private const val CLIP_TAIL_MS = 400 // the clips hold their last pose this long, for the closing move
private const val HEADLINE_Y = 0.165f // top of the headline, as a part of the clip's height
private val InOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/**
 * The completed habit's card grows into a full-screen fox, which acts, then shrinks back into the card.
 * Tapping anywhere, or going back, skips to the end.
 *
 * @param origin the card's bounds in the root, or null to grow from the middle of the screen
 */
@Composable
fun FoxCelebrationOverlay(
    celebration: HabitCelebration,
    origin: Rect?,
    isSoundEnabled: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scene = FoxScene.of(celebration.activity)
    val currentOnFinished by rememberUpdatedState(onFinished)

    val spread = remember { Animatable(0f) } // 0 = the card, 1 = the whole screen
    var isClosing by remember { mutableStateOf(false) }
    var clipState by remember { mutableStateOf(ClipState.LOADING) }
    var areWordsVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch { spread.animateTo(1f, tween(460, easing = InOutCubic)) }
        launch {
            // The words follow the clip. Without a clip (it could not be decoded) they still get their moment.
            val state = withTimeoutOrNull(2_000) { snapshotFlow { clipState }.first { it != ClipState.LOADING } }
            val isPlaying = state == ClipState.PLAYING
            delay(if (isPlaying) scene.headlineAtMs else 0)
            areWordsVisible = true
            if (isPlaying) snapshotFlow { clipState }.first { it != ClipState.PLAYING } else delay(2_500)
            isClosing = true
        }
        launch {
            delay(10_000) // whatever happens to the player, never keep the user from the app
            isClosing = true
        }
        snapshotFlow { isClosing }.first { it }
        spread.animateTo(0f, tween(440, easing = InOutCubic))
        currentOnFinished()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) currentOnFinished()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LightStatusBarIcons()
    BackHandler { isClosing = true }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Skip"
            ) { isClosing = true }
            .testTag("fox_celebration")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        // Cover the screen, but on wide ones never crop the fox
        val clipHeight = minOf(
            maxOf(screenHeight, screenWidth * (CLIP_HEIGHT / CLIP_WIDTH)),
            screenHeight * 1.65f
        )
        val clipWidth = clipHeight * (CLIP_WIDTH / CLIP_HEIGHT)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = spread.value
                    val from = origin ?: Rect(size.width * 0.05f, size.height * 0.45f, size.width * 0.95f, size.height * 0.55f)
                    shape = GrowingCardShape(from, s, cornerRadius = 20.dp.toPx() * (1 - s * s))
                    clip = true
                    // At the very end the card itself takes over again
                    alpha = if (isClosing) (s / 0.06f).coerceIn(0f, 1f) else 1f
                }
                .drawBehind {
                    drawRect(lerp(NeonPurple, SceneColor, ((spread.value - 0.1f) / 0.5f).coerceIn(0f, 1f)))
                },
            contentAlignment = Alignment.Center
        ) {
            FoxClip(
                clip = scene.clip,
                isSoundEnabled = isSoundEnabled,
                isMuted = isClosing,
                onStateChange = { clipState = it },
                modifier = Modifier
                    .requiredSize(clipWidth, clipHeight)
                    .graphicsLayer {
                        alpha = when {
                            clipState == ClipState.LOADING || clipState == ClipState.FAILED -> 0f
                            isClosing -> ((spread.value - 0.6f) / 0.35f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                    }
            )

            val statusBarHeight = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
            val headlineTop = maxOf(
                clipHeight * HEADLINE_Y - (clipHeight - screenHeight) / 2,
                statusBarHeight + 24.dp
            )
            Words(
                celebration = celebration,
                isVisible = areWordsVisible,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset(y = headlineTop)
                    .graphicsLayer { alpha = wordsAlpha(isClosing, spread.value) }
            )
            SkipHint(
                isVisible = areWordsVisible,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 40.dp)
                    .graphicsLayer { alpha = wordsAlpha(isClosing, spread.value) }
            )
        }
    }
}

private fun wordsAlpha(isClosing: Boolean, spread: Float): Float =
    if (isClosing) ((spread - 0.7f) / 0.3f).coerceIn(0f, 1f) else 1f

@Composable
private fun Words(celebration: HabitCelebration, isVisible: Boolean, modifier: Modifier = Modifier) {
    val headline = remember { Animatable(0f) }
    val points = remember { Animatable(0f) }
    val streak = remember { Animatable(0f) }
    var shownStreak by remember { mutableStateOf(celebration.previousStreak) }

    LaunchedEffect(isVisible) {
        if (!isVisible) return@LaunchedEffect
        val pop = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
        launch { headline.animateTo(1f, pop) }
        launch { delay(140); points.animateTo(1f, pop) }
        launch { delay(240); streak.animateTo(1f, pop) }
        delay(700)
        shownStreak = celebration.streak
    }

    if (!isVisible) return
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = headlineFor(celebration),
            color = Color.White,
            fontSize = 42.sp,
            lineHeight = 48.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .popping { headline.value }
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("fox_celebration_headline")
        )
        Row(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Pill(Modifier.popping { points.value }) {
                PillText("+${celebration.points} pts")
            }
            if (celebration.streak > 0) {
                Pill(Modifier.popping { streak.value }) {
                    Icon(
                        imageVector = Icons.Default.Whatshot,
                        contentDescription = "Streak",
                        tint = FlameColor,
                        modifier = Modifier.size(20.dp)
                    )
                    AnimatedContent(
                        targetState = shownStreak,
                        transitionSpec = {
                            (slideInVertically(tween(300)) { it } + fadeIn(tween(300))) togetherWith
                                (slideOutVertically(tween(300)) { -it } + fadeOut(tween(300)))
                        },
                        label = "streakRoll"
                    ) { PillText("$it", Modifier.testTag("fox_celebration_streak")) }
                    PillText(streakUnit(shownStreak, celebration.isWeekly))
                }
            }
        }
    }
}

@Composable
private fun SkipHint(isVisible: Boolean, modifier: Modifier = Modifier) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(isVisible) {
        if (!isVisible) return@LaunchedEffect
        delay(500)
        alpha.animateTo(0.75f, tween(400))
    }
    Text(
        text = "Tap anywhere to skip",
        color = Color.White,
        fontSize = 14.sp,
        modifier = modifier.graphicsLayer { this.alpha = alpha.value }
    )
}

@Composable
private fun Pill(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.17f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
private fun PillText(text: String, modifier: Modifier = Modifier) {
    Text(text = text, modifier = modifier, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

private fun Modifier.popping(scale: () -> Float): Modifier = graphicsLayer {
    val value = scale()
    scaleX = value
    scaleY = value
    alpha = (value * 4).coerceIn(0f, 1f)
}

private class GrowingCardShape(
    private val card: Rect,
    private val spread: Float,
    private val cornerRadius: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            RoundRect(
                left = card.left * (1 - spread),
                top = card.top * (1 - spread),
                right = card.right + (size.width - card.right) * spread,
                bottom = card.bottom + (size.height - card.bottom) * spread,
                cornerRadius = CornerRadius(cornerRadius)
            )
        )
}

/** The scene is dark in both themes, so the clock and battery have to be light while it is up. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val wasDark = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (wasDark != null) controller.isAppearanceLightStatusBars = wasDark }
    }
}

private enum class ClipState { LOADING, PLAYING, ENDED, FAILED }

@Composable
private fun FoxClip(
    @RawRes clip: Int,
    isSoundEnabled: Boolean,
    isMuted: Boolean,
    onStateChange: (ClipState) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnStateChange by rememberUpdatedState(onStateChange)
    val player = remember(clip) { ClipPlayer(context, clip, isSoundEnabled) { currentOnStateChange(it) } }

    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player) { player.awaitEnd() }
    LaunchedEffect(player, isMuted) { if (isMuted) player.fadeOutSound() }

    AndroidView(
        factory = { TextureView(it).apply { isOpaque = false; surfaceTextureListener = player } },
        modifier = modifier
    )
}

/** Plays one bundled clip into a TextureView. Used on the main thread only. */
private class ClipPlayer(
    private val context: Context,
    @RawRes private val clip: Int,
    private val isSoundEnabled: Boolean,
    private val onStateChange: (ClipState) -> Unit
) : TextureView.SurfaceTextureListener {

    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var isRendering = false

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        if (player != null) return
        try {
            val output = Surface(texture).also { surface = it }
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                context.resources.openRawResourceFd(clip).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                setSurface(output)
                val volume = if (isSoundEnabled) 1f else 0f
                setVolume(volume, volume)
                setOnPreparedListener { it.start() }
                setOnInfoListener { _, what, _ ->
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        isRendering = true
                        onStateChange(ClipState.PLAYING)
                    }
                    false
                }
                setOnCompletionListener { onStateChange(ClipState.ENDED) }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Fox clip failed: $what/$extra")
                    isRendering = false
                    onStateChange(ClipState.FAILED)
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fox clip could not be opened", e)
            onStateChange(ClipState.FAILED)
        }
    }

    /** Reports the end a little early: the clip's tail plays while the screen closes. */
    suspend fun awaitEnd() {
        while (true) {
            delay(16)
            val current = player ?: continue
            if (isRendering && current.currentPosition >= current.duration - CLIP_TAIL_MS) {
                onStateChange(ClipState.ENDED)
                return
            }
        }
    }

    suspend fun fadeOutSound() {
        if (!isSoundEnabled) return
        for (step in 9 downTo 0) {
            player?.setVolume(step / 10f, step / 10f)
            delay(40)
        }
    }

    fun release() {
        isRendering = false
        player?.release()
        player = null
        surface?.release()
        surface = null
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    private companion object {
        const val TAG = "FoxCelebration"
    }
}

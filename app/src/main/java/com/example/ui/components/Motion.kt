package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Small, reusable motion building blocks. Durations stay in the 150–450 ms range so the
 * app feels responsive rather than showy. All of them run through Compose's animation
 * clock, which follows the system "Animation duration scale" developer/accessibility setting.
 */

/** True when the user has turned animations off (Settings → Accessibility → Remove animations). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/** Gently shrinks the element while it is pressed and springs back on release. */
fun Modifier.pressScale(interactionSource: InteractionSource, pressedScale: Float = 0.97f): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Fades and slides an item up into place once, delayed by its position in the list,
 * so a list "deals" its cards in instead of popping in all at once.
 */
fun Modifier.staggeredEntrance(index: Int, enabled: Boolean): Modifier = composed {
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index.coerceAtMost(8) * 45L)
            progress.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24f * density
    }
}

/** A checkmark that draws itself from left to right as [progress] goes from 0 to 1. */
@Composable
fun AnimatedCheckmark(progress: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (progress <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.53f)
            lineTo(w * 0.43f, h * 0.71f)
            lineTo(w * 0.77f, h * 0.33f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), partial, true)
        drawPath(
            path = partial,
            color = color,
            style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * An expanding ring that fades out, played once each time [trigger] increases.
 * Sits behind the checkbox to make a completion feel "popped".
 */
@Composable
fun RingBurst(trigger: Int, color: Color, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 450, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier = modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val baseRadius = size.minDimension / 2f
        drawCircle(
            color = color.copy(alpha = (1f - p) * 0.6f),
            radius = baseRadius * (1f + p * 0.9f),
            style = Stroke(width = baseRadius * 0.18f * (1f - p) + 1f)
        )
    }
}

/** A small label (e.g. "+10 pts") that floats up and fades away each time [trigger] increases. */
@Composable
fun FloatingLabel(trigger: Int, text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 900, easing = LinearEasing))
        }
    }
    val p = progress.value
    if (p < 1f) {
        Text(
            text = text,
            style = style,
            color = color,
            modifier = modifier.graphicsLayer {
                translationY = -p * 36f * density
                // Quick fade in, hold, then fade out.
                alpha = when {
                    p < 0.15f -> p / 0.15f
                    p > 0.6f -> (1f - p) / 0.4f
                    else -> 1f
                }
                val s = 0.85f + 0.15f * (p / 0.2f).coerceAtMost(1f)
                scaleX = s
                scaleY = s
            }
        )
    }
}

/** A number that counts smoothly to its new value instead of jumping. */
@Composable
fun animatedCount(target: Int, durationMillis: Int = 600): Int {
    val value by animateIntAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
        label = "animatedCount"
    )
    return value
}

/** Text whose number rolls up (or down) when it changes, like an odometer digit. */
@Composable
fun RollingNumberText(value: Int, suffix: String = "", style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(tween(220)) { h -> if (up) h else -h } + fadeIn(tween(220))) togetherWith
                (slideOutVertically(tween(180)) { h -> if (up) -h else h } + fadeOut(tween(180)))
        },
        label = "rollingNumber",
        modifier = modifier
    ) { v ->
        Text(text = "$v$suffix", style = style, color = color)
    }
}

private data class ConfettiPiece(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val spin: Float,
    val isCircle: Boolean
)

/**
 * A short, light confetti burst from the top-center of its bounds, played each time
 * [trigger] increases. Skipped entirely when the system has animations turned off.
 */
@Composable
fun ConfettiBurst(trigger: Int, colors: List<Color>, modifier: Modifier = Modifier) {
    if (rememberReducedMotion()) return
    var pieces by remember { mutableStateOf(emptyList<ConfettiPiece>()) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        val rnd = Random(trigger)
        pieces = List(46) {
            ConfettiPiece(
                // Mostly upward fan, -160°..-20°
                angle = Math.toRadians(-160.0 + rnd.nextDouble() * 140.0).toFloat(),
                speed = 0.55f + rnd.nextFloat() * 0.6f,
                size = 5f + rnd.nextFloat() * 5f,
                color = colors[rnd.nextInt(colors.size)],
                spin = rnd.nextFloat() * 720f - 360f,
                isCircle = rnd.nextFloat() < 0.35f
            )
        }
        launch {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 1600, easing = LinearEasing))
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value
        if (t >= 1f || pieces.isEmpty()) return@Canvas
        val origin = Offset(size.width / 2f, size.height * 0.18f)
        val reach = size.width * 0.75f
        val gravity = size.height * 0.9f
        val alpha = if (t > 0.7f) (1f - t) / 0.3f else 1f
        pieces.forEach { piece ->
            val dist = reach * piece.speed * t
            val x = origin.x + cos(piece.angle) * dist
            val y = origin.y + sin(piece.angle) * dist + gravity * t * t
            val px = piece.size * density
            if (piece.isCircle) {
                drawCircle(piece.color.copy(alpha = alpha), radius = px / 2f, center = Offset(x, y))
            } else {
                rotate(degrees = piece.spin * t, pivot = Offset(x, y)) {
                    drawRect(
                        color = piece.color.copy(alpha = alpha),
                        topLeft = Offset(x - px / 2f, y - px / 4f),
                        size = androidx.compose.ui.geometry.Size(px, px / 2f)
                    )
                }
            }
        }
    }
}

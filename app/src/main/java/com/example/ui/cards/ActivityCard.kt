package com.example.ui.cards

import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoalUnit
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitProgress
import com.example.data.ScoringEngine
import com.example.data.SleepRating
import com.example.ui.components.AnimatedCheckmark
import com.example.ui.components.FloatingLabel
import com.example.ui.components.RingBurst
import com.example.ui.components.RollingNumberText
import com.example.ui.components.pressScale
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.StreakRose
import com.example.util.SoundManager
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.delay

/** What the buttons on a card do. */
@Immutable
class CardActions(
    val add: (Habit, Int) -> Unit,
    val startTimer: (Habit) -> Unit,
    val pauseTimer: (Habit) -> Unit,
    val finish: (Habit) -> Unit,
    val undo: (Habit) -> Unit,
    val wakeUp: (Habit) -> Unit,
    val rateNight: (habit: Habit, slept: Int, rating: Int) -> Unit,
    val editGoal: (Habit) -> Unit
)

private enum class Night { EVENING, ASLEEP, DAYTIME, RATING, SHORT, DONE }

private val CardShape = RoundedCornerShape(20.dp)

/**
 * A habit that is done bit by bit: every tap adds a glass, a set or some pages, or a timer runs.
 * The card is a small picture of the habit, and turns purple like every other card once the goal is reached.
 *
 * @param progress the shown day's progress
 * @param night a night that is being slept right now; it may have begun on the day before
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActivityCard(
    habit: Habit,
    goal: HabitGoal,
    progress: HabitProgress?,
    night: HabitProgress?,
    isCompleted: Boolean,
    isSoundEnabled: Boolean,
    isAllCompletedAfterThis: Boolean,
    isCelebrating: Boolean,
    actions: CardActions,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sounds = remember(context) { SoundManager.getInstance(context) }
    val haptic = LocalHapticFeedback.current
    val isCalm = rememberReducedMotion()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val surface = MaterialTheme.colorScheme.surface
    val isSleep = goal.activity == HabitActivity.SLEEP

    val timer = if (isSleep) night else progress
    val isRunning = timer?.runningSince != null && (isSleep || !isCompleted)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isRunning, isSleep) {
        while (true) {
            now = System.currentTimeMillis()
            if (!isRunning && !isSleep) break
            delay(if (isSleep) 15_000 else 250) // a night does not need every second
        }
    }

    val counted = timer?.amountAt(now) ?: 0
    val amount = when {
        isSleep && isRunning -> timer!!.copy(amount = 0).amountAt(now)
        isSleep -> progress?.amount?.takeIf { it > 0 } ?: if (isCompleted) goal.amount else 0
        isCompleted -> goal.amount
        else -> counted.coerceAtMost(goal.amount)
    }
    val fraction = (amount.toFloat() / goal.amount).coerceIn(0f, 1f)

    // The card on screen ends its own timer, so that the fox can follow at once (see HabitTimerReceiver)
    val currentFinish by rememberUpdatedState(actions.finish)
    LaunchedEffect(timer, isRunning, goal.amount) {
        if (!isRunning || isSleep) return@LaunchedEffect
        delay((goal.amount - timer!!.amountAt(System.currentTimeMillis())).coerceAtLeast(0) * 1000L)
        currentFinish(habit)
    }

    val hour = remember(now) { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val isLate = hour >= 18 || hour < 4
    val nightState = when {
        isRunning -> Night.ASLEEP
        isCompleted -> Night.DONE
        amount > 0 && progress?.rating == 0 -> Night.RATING
        amount > 0 -> Night.SHORT
        isLate -> Night.EVENING
        else -> Night.DAYTIME
    }
    val isDone = if (isSleep) nightState == Night.DONE else isCompleted

    // ---- what moves ----
    val purple by animateFloatAsState(
        if (isDone) 1f else 0f, if (isCalm) snap() else tween(500, easing = FastOutSlowInEasing), label = "purple"
    )
    val shown by animateFloatAsState(
        fraction,
        when {
            isCalm -> snap()
            goal.isTimer -> tween(300, easing = LinearEasing)
            goal.activity == HabitActivity.RUNNING -> tween(620, easing = FastOutSlowInEasing)
            goal.activity == HabitActivity.GYM -> tween(260, easing = FastOutSlowInEasing)
            else -> spring(dampingRatio = .62f, stiffness = 170f)
        },
        label = "progress"
    )
    val sloshing = remember { Animatable(0f) }
    val bubbles = remember { Animatable(0f) }
    val turning = remember { Animatable(0f) }
    val pages = (fraction * goal.parts + .001f).toInt()
    var shownPages by remember { mutableIntStateOf(pages) }
    var previousAmount by remember { mutableIntStateOf(amount) }
    var sips by remember { mutableIntStateOf(0) }
    LaunchedEffect(amount) {
        val change = amount - previousAmount
        previousAmount = amount
        if (change == 0 || isCalm || goal.activity != HabitActivity.WATER) return@LaunchedEffect
        if (change > 0) sips++
        sloshing.animateTo(0f, spring(dampingRatio = .17f, stiffness = 95f), initialVelocity = if (change > 0) 110f else -110f)
    }
    LaunchedEffect(sips) {
        if (sips == 0) return@LaunchedEffect
        bubbles.snapTo(0f)
        bubbles.animateTo(1f, tween(1500, easing = LinearEasing))
    }
    LaunchedEffect(pages) {
        if (pages == shownPages) return@LaunchedEffect
        if (goal.activity == HabitActivity.READING && !isCalm) {
            val isForward = pages > shownPages
            turning.snapTo(if (isForward) 0f else 1f)
            shownPages = pages
            turning.animateTo(if (isForward) 1f else 0f, tween(460, easing = FastOutSlowInEasing))
        }
        shownPages = pages
    }
    var burst by remember { mutableIntStateOf(0) }
    var wasDone by remember { mutableStateOf(isDone) }
    LaunchedEffect(isDone) {
        if (isDone && !wasDone && !isCelebrating) burst++
        wasDone = isDone
    }
    val isMoving = !isCalm && !isDone && (isRunning || nightState == Night.RATING && isSleep)
    val time = rememberSceneTime(
        when {
            isCalm -> Pace.STILL
            goal.activity == HabitActivity.MEDITATION && isRunning -> Pace.SMOOTH
            sloshing.isRunning || goal.activity == HabitActivity.RUNNING && !goal.isTimer && shown != fraction -> Pace.SMOOTH
            isMoving -> Pace.EASY
            else -> Pace.STILL
        }
    )
    val awake by animateFloatAsState(if (isRunning && !isCalm) 1f else 0f, tween(700), label = "awake")
    val lamp by animateFloatAsState(if (isRunning || amount > 0) 1f else 0f, tween(if (isCalm) 0 else 220), label = "lamp")
    val darkness by animateFloatAsState(if (nightState == Night.ASLEEP) 1f else 0f, tween(if (isCalm) 0 else 900), label = "dark")
    val morning by animateFloatAsState(
        if (nightState == Night.ASLEEP || nightState == Night.EVENING) 0f else 1f, tween(if (isCalm) 0 else 900), label = "morning"
    )
    val outside by animateFloatAsState(if (nightState == Night.RATING) 1f else 0f, tween(if (isCalm) 0 else 700, 300), label = "outside")

    // ---- what a tap does ----
    fun act(change: () -> Unit, completes: Boolean = false, isBack: Boolean = false) {
        when {
            isBack -> sounds.playTaskUncheck(isSoundEnabled)
            completes && isAllCompletedAfterThis && !isCelebrating -> sounds.playTaskCompleteAll(isSoundEnabled)
            else -> sounds.playTaskCheck(isSoundEnabled)
        }
        haptic.performHapticFeedback(if (completes) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        change()
    }
    val onTap: () -> Unit = {
        when {
            isSleep -> when (nightState) {
                Night.EVENING -> act({ actions.startTimer(habit) })
                Night.DAYTIME -> act({ actions.rateNight(habit, goal.amount, 0) })
                else -> Unit // waking up by accident would be a pity: that has its own button
            }
            isDone -> Unit // taking something back has its own button too
            goal.isTimer -> act({ if (isRunning) actions.pauseTimer(habit) else actions.startTimer(habit) })
            else -> act({ actions.add(habit, goal.step) }, completes = amount + goal.step >= goal.amount)
        }
    }

    // ---- what it says ----
    val hasBegun = amount > 0 || isRunning
    val title = when {
        goal.activity == HabitActivity.MEDITATION && isRunning && !isCalm -> breathTitle(time)
        else -> habit.name
    }
    val subtitle = when {
        isSleep -> when (nightState) {
            Night.ASLEEP -> "Asleep since " + DateFormat.getTimeFormat(context).format(Date(timer!!.runningSince!!))
            Night.RATING -> "How did you sleep?"
            Night.SHORT -> "${HabitGoal.duration(amount)}, a short night"
            Night.DONE -> HabitGoal.duration(amount) + when (progress?.rating) {
                SleepRating.GOOD -> ", slept well"
                SleepRating.OK -> ", slept okay"
                else -> ""
            }
            Night.EVENING, Night.DAYTIME -> goal.total()
        }
        isDone -> doneText(goal)
        !goal.isTimer -> goal.progress(amount)
        !hasBegun -> if (goal.parts > 1 && goal.activity == HabitActivity.STUDY && goal.amount % (goal.parts * 60) == 0) {
            "${goal.parts} blocks of ${HabitGoal.duration(goal.amount / goal.parts)}"
        } else goal.total()
        else -> timerText(goal, amount) + if (isRunning) "" else ", paused"
    }

    // On the sleep card the words turn dark or light together with the sky behind them
    val lightSky = ((morning - .35f) / .3f).coerceIn(0f, 1f)
    val ink = when {
        isSleep -> lerp(lerp(Color.White, Color(0xFF111827), lightSky), Color.White, purple)
        else -> lerp(MaterialTheme.colorScheme.onSurface, Color.White, purple)
    }
    val soft = when {
        isSleep -> lerp(lerp(Color(0xFFECE7FF), Color(0xFF33465C), lightSky), Color.White, purple)
        else -> lerp(MaterialTheme.colorScheme.onSurfaceVariant, Color.White, purple)
    }
    val chip = when {
        isDone -> Color.White.copy(alpha = .2f)
        isSleep -> Color.White.copy(alpha = .2f + .42f * lightSky)
        goal.activity == HabitActivity.READING && !isDark -> Color(0x1A6E501E)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = .07f)
    }
    val colors = CardColors(ink, soft, chip, isDone)

    val scene: DrawScope.() -> Unit = {
        val w = size.width / density
        val h = size.height / density
        val t = time.floatValue
        inDp {
            fun picture(on: Boolean) = when (goal.activity) {
                HabitActivity.WATER -> if (!on) waterScene(w, h, 1 - shown, sloshing.value, bubbles.value, t, isDark) else Unit
                HabitActivity.GYM -> barbellScene(w, h, if (on) goal.parts.toFloat() else shown * goal.parts, goal.parts, on, isDark)
                HabitActivity.MEDITATION -> if (!on) breathScene(w, h, awake, t, isDark) else Unit
                HabitActivity.RUNNING -> {
                    val go = if (goal.isTimer) awake else (kotlin.math.abs(fraction - shown) * goal.parts * 4).coerceIn(0f, 1f)
                    roadScene(w, h, if (on) 1f else shown, goal.parts, go, t, on, isDark)
                }
                HabitActivity.SLEEP -> skyScene(w, h, darkness, morning, fraction, nightState == Night.ASLEEP, outside, t, on)
                HabitActivity.STUDY -> deskScene(w, h, if (on) 1f else shown, goal.parts, lamp, isRunning, t, on, isDark)
                HabitActivity.READING, HabitActivity.OTHER -> Unit
            }
            if (goal.activity == HabitActivity.READING) {
                bookScene(w, h, shownPages, goal.parts, purple, isDark)
            } else {
                picture(false)
                if (purple > 0f) {
                    fun sweep() = clipPath(purpleFront(w, h, purple)) {
                        drawRect(CardPurple, size = Size(w, h))
                        picture(true)
                    }
                    if (goal.activity == HabitActivity.WATER) clipPath(bottlePath(w, h)) { sweep() } else sweep()
                }
                if (goal.activity == HabitActivity.WATER) bottleGlass(w, h, isDark)
            }
        }
    }

    val hasOwnShape = goal.activity == HabitActivity.WATER || goal.activity == HabitActivity.READING
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight(goal))
            .pressScale(interaction)
            .then(
                if (hasOwnShape) Modifier
                else Modifier
                    .clip(CardShape)
                    .background(surface)
                    .border(1.dp, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDone || isSleep) .2f else .8f), CardShape)
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = tapLabel(goal, isRunning, isDone, nightState),
                onLongClickLabel = "Change the goal",
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    actions.editGoal(habit)
                },
                onClick = onTap
            )
            .semantics { stateDescription = if (isDone) "Done, $subtitle" else subtitle }
            .testTag("habit_card_${habit.id}")
    ) {
        Canvas(Modifier.matchParentSize(), onDraw = scene)

        val control = @Composable {
            Control(
                goal = goal, fraction = shown, amount = amount, isRunning = isRunning, isDone = isDone, night = if (isSleep) nightState else null,
                burst = burst, points = ScoringEngine.pointsPerCompletion(habit), ink = ink, isDark = isDark
            )
        }
        val buttons: @Composable RowScope.() -> Unit = {
            when {
                isSleep -> when (nightState) {
                    Night.EVENING -> SolidPill("Good night", "good_night_${habit.id}", Color.White, Color(0xFF6D3FE0)) { act({ actions.startTimer(habit) }) }
                    Night.ASLEEP -> SolidPill("I’m awake", "wake_up_${habit.id}", Color.White, Color(0xFF6D3FE0)) { act({ actions.wakeUp(habit) }) }
                    Night.DAYTIME -> SolidPill("I slept", "slept_${habit.id}", Color.White, Color(0xFF1F2937)) { act({ actions.rateNight(habit, goal.amount, 0) }) }
                    Night.RATING -> listOf("Short" to SleepRating.SHORT, "OK" to SleepRating.OK, "Good" to SleepRating.GOOD).forEach { (label, rating) ->
                        SolidPill(label, "sleep_${label.lowercase()}_${habit.id}", Color.White, Color(0xFF1F2937)) {
                            act({ actions.rateNight(habit, amount, rating) }, completes = rating != SleepRating.SHORT || amount >= goal.amount)
                        }
                    }
                    Night.SHORT -> SolidPill("Count it anyway", "count_night_${habit.id}", Color.White, Color(0xFF1F2937)) {
                        act({ actions.rateNight(habit, amount, SleepRating.OK) }, completes = true)
                    }
                    Night.DONE -> if (isLate) {
                        Pill("Good night", "good_night_${habit.id}", colors) { act({ actions.startTimer(habit) }) }
                    } else Pill("Undo", "undo_${habit.id}", colors) { act({ actions.undo(habit) }, isBack = true) }
                }
                !goal.isTimer -> if (amount > 0) Pill("− ${goal.stepName()}", "minus_${habit.id}", colors) {
                    act({ actions.add(habit, -goal.step) }, isBack = true)
                }
                isDone -> Pill("Undo", "undo_${habit.id}", colors) { act({ actions.undo(habit) }, isBack = true) }
                else -> Pill(if (hasBegun) "Finish now" else "Already did it", "finish_${habit.id}", colors) {
                    act({ actions.finish(habit) }, completes = true)
                }
            }
        }

        if (goal.activity == HabitActivity.READING) {
            BookContent(habit, title, subtitle, colors, control, buttons, hasButton = amount > 0 || goal.isTimer)
        } else {
            CardContent(habit, goal, title, subtitle, colors, control, buttons, hidesTag = isSleep && nightState == Night.RATING)
        }
        if (goal.activity == HabitActivity.READING) Canvas(Modifier.matchParentSize()) {
            inDp { turningPage(size.width / density, size.height / density, turning.value, isDone, isDark) }
        }
    }
}

private fun minHeight(goal: HabitGoal): Dp = when (goal.activity) {
    HabitActivity.WATER -> 124.dp
    HabitActivity.MEDITATION -> 112.dp
    else -> 150.dp
}

internal fun doneText(goal: HabitGoal): String = when {
    goal.unit == GoalUnit.GLASS -> "Bottle empty, all ${goal.number(goal.amount)} done"
    goal.unit == GoalUnit.SET -> "All ${goal.total()} done"
    goal.unit == GoalUnit.PAGE -> "All ${goal.total()} read"
    goal.activity == HabitActivity.STUDY && goal.parts > 1 -> "${goal.parts} focus blocks, all done"
    goal.activity == HabitActivity.MEDITATION -> "${goal.total()}, nicely done"
    else -> "${goal.total()}, all done"
}

private fun timerText(goal: HabitGoal, done: Int): String {
    if (goal.activity != HabitActivity.STUDY || goal.parts == 1) return "${HabitGoal.clock(goal.amount - done)} left"
    val block = goal.amount / goal.parts
    val current = (done / block).coerceAtMost(goal.parts - 1)
    return "Block ${current + 1} of ${goal.parts}, ${HabitGoal.clock(block * (current + 1) - done)} left"
}

private fun tapLabel(goal: HabitGoal, isRunning: Boolean, isDone: Boolean, night: Night): String? = when {
    goal.activity == HabitActivity.SLEEP -> when (night) {
        Night.EVENING -> "Say good night"
        Night.DAYTIME -> "Rate your night"
        else -> null
    }
    isDone -> null
    goal.isTimer -> if (isRunning) "Pause" else "Start"
    else -> "Add ${goal.stepName()}"
}

// ---------- time for the pictures ----------

private enum class Pace { STILL, EASY, SMOOTH }

/** Seconds that only pass while something moves. Read it while drawing only, so that nothing recomposes. */
@Composable
private fun rememberSceneTime(pace: Pace): MutableFloatState {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pace) {
        if (pace == Pace.STILL) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            if (pace == Pace.EASY) delay(45) // an hour of studying should not cost an hour of 120 Hz
            withFrameNanos {
                time.floatValue += ((it - last) / 1e9f).coerceIn(0f, .2f)
                last = it
            }
        }
    }
    return time
}

@Composable
private fun breathTitle(time: MutableFloatState): String {
    var isIn by remember { mutableStateOf(true) }
    LaunchedEffect(time) {
        while (true) {
            isIn = time.floatValue % BREATH < BREATH / 2
            delay(100)
        }
    }
    return if (isIn) "Breathe in" else "Breathe out"
}

// ---------- the parts of a card ----------

@Immutable
private class CardColors(val ink: Color, val soft: Color, val chip: Color, val isDone: Boolean)

@Composable
private fun BoxScope.CardContent(
    habit: Habit, goal: HabitGoal, title: String, subtitle: String, colors: CardColors,
    control: @Composable () -> Unit, buttons: @Composable RowScope.() -> Unit, hidesTag: Boolean
) {
    val hasSceneBelow = goal.activity != HabitActivity.WATER && goal.activity != HabitActivity.MEDITATION
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .align(if (hasSceneBelow) Alignment.TopStart else Alignment.CenterStart)
            .padding(
                start = 16.dp, top = 14.dp,
                end = if (goal.activity == HabitActivity.WATER) 72.dp else 16.dp,
                bottom = if (!hasSceneBelow) 14.dp else if (goal.activity == HabitActivity.GYM) 56.dp else 62.dp
            ),
        verticalAlignment = if (hasSceneBelow) Alignment.Top else Alignment.CenterVertically
    ) {
        Box(Modifier.padding(top = if (hasSceneBelow) 6.dp else 0.dp)) { control() }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Title(title, colors, 16, 2)
            Text(subtitle, color = colors.soft, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(
                Modifier.padding(top = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hidesTag) Tag(habit, colors, Modifier.weight(1f, fill = false))
                buttons()
            }
        }
        Spacer(Modifier.width(10.dp))
        StreakBox(habit, colors)
    }
}

/** The text stands on the left page, the streak on the right one. */
@Composable
private fun BoxScope.BookContent(
    habit: Habit, title: String, subtitle: String, colors: CardColors,
    control: @Composable () -> Unit, buttons: @Composable RowScope.() -> Unit, hasButton: Boolean
) {
    Row(
        Modifier
            .fillMaxWidth()
            .align(Alignment.TopStart)
            .padding(top = 18.dp, bottom = 20.dp)
    ) {
        Row(Modifier.weight(1f).padding(start = 18.dp, end = 10.dp)) {
            control()
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Title(title, colors, 15, 2)
                Text(subtitle, color = colors.soft, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 7.dp)) { if (hasButton) buttons() else Tag(habit, colors) }
            }
        }
        Box(Modifier.weight(1f).padding(end = 20.dp), contentAlignment = Alignment.TopEnd) { StreakBox(habit, colors) }
    }
}

@Composable
private fun Title(text: String, colors: CardColors, size: Int, lines: Int) = Text(
    text, color = colors.ink, fontSize = size.sp, lineHeight = (size + 4).sp, fontWeight = FontWeight.Bold,
    maxLines = lines, overflow = TextOverflow.Ellipsis
)

@Composable
private fun Tag(habit: Habit, colors: CardColors, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            habit.category, color = colors.soft, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .background(colors.chip, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
        if (habit.isNotificationEnabled && habit.reminderTime != null) {
            Icon(Icons.Default.Notifications, "Notifications active", tint = colors.soft, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun Pill(text: String, tag: String, colors: CardColors, onClick: () -> Unit) =
    SolidPill(text, tag, colors.chip, colors.ink, onClick)

@Composable
private fun SolidPill(text: String, tag: String, color: Color, ink: Color, onClick: () -> Unit) {
    Text(
        text, color = ink, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

@Composable
private fun StreakBox(habit: Habit, colors: CardColors) {
    val flame = if (colors.isDone) Color.White else if (habit.streak > 0) StreakRose else colors.soft.copy(alpha = .6f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(colors.chip, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(Icons.Default.Whatshot, "Streak", tint = flame, modifier = Modifier.size(24.dp))
        RollingNumberText(habit.streak, "d", TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold), flame)
    }
}

/** The round thing on the left: a ring that fills up, with the count, play or pause, or the finished tick inside. */
@Composable
private fun Control(
    goal: HabitGoal, fraction: Float, amount: Int, isRunning: Boolean, isDone: Boolean, night: Night?,
    burst: Int, points: Int, ink: Color, isDark: Boolean
) {
    val color = when (goal.activity) {
        HabitActivity.WATER -> Color(0xFF1E9BD7)
        HabitActivity.READING -> Color(0xFF3B82E6)
        HabitActivity.RUNNING -> RunOrange
        HabitActivity.STUDY -> StudyAmber
        HabitActivity.SLEEP -> if (night == Night.ASLEEP) Color(0xFFFFE08A) else CardPurple
        else -> CardPurple
    }
    val track = ink.copy(alpha = if (night == Night.ASLEEP || night == Night.EVENING) .26f else .2f)
    val parts = if (goal.parts in 2..12) goal.parts else 1
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        RingBurst(burst, Color.White, Modifier.matchParentSize())
        if (isDone) {
            val check by animateFloatAsState(1f, tween(280, 120), label = "check")
            Box(Modifier.size(36.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                AnimatedCheckmark(check, CardPurple, Modifier.size(24.dp))
            }
        } else {
            Canvas(Modifier.matchParentSize()) {
                val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                val inset = 3.dp.toPx()
                val area = Size(size.width - inset * 2, size.height - inset * 2)
                val gap = if (parts == 1) 0f else 24f.coerceAtMost(200f / parts)
                val sweep = 360f / parts - gap
                for (i in 0 until parts) {
                    val from = -90f + i * 360f / parts + gap / 2
                    drawArc(track, from, sweep, false, Offset(inset, inset), area, style = stroke)
                    val filled = (fraction * parts - i).coerceIn(0f, 1f)
                    val shade = if (goal.activity == HabitActivity.GYM) PlateColors[i % 4] else color
                    if (filled > .01f) drawArc(shade, from, sweep * filled, false, Offset(inset, inset), area, style = stroke)
                }
                val showsPlay = goal.isTimer && night == null && !isRunning
                if (showsPlay) {
                    val play = Path().apply {
                        moveTo(center.x - 4.dp.toPx(), center.y - 7.dp.toPx())
                        lineTo(center.x - 4.dp.toPx(), center.y + 7.dp.toPx())
                        lineTo(center.x + 8.dp.toPx(), center.y)
                        close()
                    }
                    val shade = if (isDark) Color(0xFFB79CFF) else CardPurple
                    drawPath(play, shade)
                    drawPath(play, shade, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                } else if (isRunning && goal.activity == HabitActivity.MEDITATION) {
                    for (x in listOf(-3.6f, 3.6f)) drawLine(
                        if (isDark) Color(0xFFB79CFF) else CardPurple,
                        Offset(center.x + x.dp.toPx(), center.y - 6.dp.toPx()), Offset(center.x + x.dp.toPx(), center.y + 6.dp.toPx()),
                        3.8.dp.toPx(), StrokeCap.Round
                    )
                } else if (night == Night.EVENING) {
                    inDp { moonIcon(Offset(24.5f, 22f), 9.5f) }
                }
            }
            val label = when {
                night == Night.EVENING -> null
                night != null -> "${(if (night == Night.DAYTIME) goal.amount else amount) / 3600}h"
                !goal.isTimer -> goal.number(amount).let { if (goal.unit == GoalUnit.STEP) shortSteps(amount) else it }
                isRunning && goal.activity != HabitActivity.MEDITATION -> "${amount / 60}"
                else -> null
            }
            if (label != null) Text(label, color = ink, fontSize = if (label.length > 3) 11.sp else 14.sp, fontWeight = FontWeight.Bold)
        }
        FloatingLabel(
            trigger = burst, text = "+$points pts",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White,
            modifier = Modifier.wrapContentSize(unbounded = true).offset(y = (-24).dp)
        )
    }
}

private fun shortSteps(steps: Int): String =
    if (steps < 1000) "$steps" else "${steps / 1000}${if (steps % 1000 >= 100) "." + steps % 1000 / 100 else ""}k"

// ---------- the week of an ordinary habit ----------

/** Monday to Sunday: a paw for every day done, today with a dashed ring until it is. */
@Composable
fun WeekOfPaws(done: List<Boolean>, today: Int, isCompleted: Boolean, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        modifier.semantics { stateDescription = "${done.count { it }} days done this week" },
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        done.forEachIndexed { day, isDone ->
            Box(Modifier.size(19.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    inDp {
                        val center = Offset(9.5f, 9.5f)
                        if (isDone) {
                            drawCircle(if (isCompleted) Color.White.copy(alpha = .24f) else RunOrange.copy(alpha = .15f), 9.5f, center)
                            pawPrint(center, 8f, if (isCompleted) Color.White else RunOrange, listOf(-7f, 6f, 0f, -3f, 8f, -6f, 4f)[day])
                        } else {
                            val isToday = day == today
                            val dashes = if (day < today) null else androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 2.6f))
                            drawCircle(
                                if (isCompleted) Color.White.copy(alpha = .5f) else if (isToday) RunOrange else ink.copy(alpha = .2f),
                                8.6f, center, style = Stroke(if (isToday) 1.8f else 1.2f, pathEffect = dashes)
                            )
                        }
                    }
                }
                if (!isDone) Text(
                    "MTWTFSS"[day].toString(), fontSize = 8.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold,
                    color = if (isCompleted) Color.White.copy(alpha = .75f) else if (day == today) Color(0xFFD9651B) else ink.copy(alpha = .45f)
                )
            }
        }
    }
}

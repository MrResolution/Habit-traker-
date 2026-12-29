package com.example.ui.screens

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DayProgress
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitLog
import com.example.data.HabitProgress
import com.example.data.ScoringEngine
import com.example.data.TodayPlan
import com.example.ui.cards.ActivityCard
import com.example.ui.cards.CardActions
import com.example.ui.cards.doneText
import com.example.ui.components.ConfettiBurst
import com.example.ui.components.SkeletonHabitCard
import com.example.ui.components.SkeletonHeaderSection
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.CyberTeal
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StreakRose
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

internal val FoxPurple = Color(0xFF6B237E) // the ground of the fox pictures
internal val FoxPurpleDark = Color(0xFF571B68)
internal val FoxOrange = Color(0xFFF1761D)
internal val OnFox = Color(0xFFF3E6F7)
internal val PanelShape = RoundedCornerShape(26.dp)
internal val PanelTitle = TextStyle(fontFamily = HeadlineFont, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 28.sp, color = Color.White)

/** How long a finished card stays where it was, so that its animation can be seen, before it joins the others under Done. */
private const val SETTLE_MS = 1_100L

/**
 * One day: the week, how far the fox and the user have come, every open habit as its own card with the next one
 * on top, and the finished ones as quiet rows. A finished row opens its card again, which is where things are undone.
 */
@Composable
fun TodayTab(
    habits: ImmutableListWrapper<Habit>,
    logs: ImmutableListWrapper<HabitLog>,
    selectedDate: String,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggle: (Int) -> Unit,
    onAddClick: () -> Unit,
    onSelectDate: (String) -> Unit = {},
    dayStreak: Int = 0,
    isLoading: Boolean = false,
    isSoundEnabled: Boolean = true,
    isCelebrating: Boolean = false,
    isCelebrationShowing: Boolean = false,
    onCardPositioned: (Int, Rect) -> Unit = { _, _ -> },
    progress: ImmutableListWrapper<HabitProgress> = ImmutableListWrapper(emptyList()),
    cardActions: CardActions? = null,
    today: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
) {
    if (isLoading) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item { SkeletonHeaderSection() }
            items(4) { SkeletonHabitCard() }
        }
        return
    }

    val completedIds = remember(logs, selectedDate) { logs.filter { it.date == selectedDate }.mapTo(HashSet()) { it.habitId } as Set<Int> }
    // The done habits that have moved to the Done rows. One that was finished just now stays a card for a moment.
    var settledIds by remember(selectedDate) { mutableStateOf(completedIds) }
    LaunchedEffect(completedIds, isCelebrationShowing) {
        settledIds = settledIds intersect completedIds
        if (settledIds != completedIds && !isCelebrationShowing) {
            delay(SETTLE_MS)
            settledIds = completedIds
        }
    }
    var openedId by remember(selectedDate) { mutableStateOf<Int?>(null) }

    val plan = remember(habits, settledIds, completedIds, selectedDate) {
        TodayPlan.of(habits, settledIds intersect completedIds, selectedDate)
    }
    val completedCount = remember(plan, completedIds) { (plan.open + plan.done).count { it.id in completedIds } }
    val isAllDone = plan.total > 0 && completedCount == plan.total
    val next = plan.open.firstOrNull { it.id !in completedIds }
    val isToday = selectedDate == today

    val strip = remember(today) { weekOf(today) }
    val days = remember(strip, habits, logs, today) { TodayPlan.week(strip, habits, logs, today) }
    // Monday to Sunday around the shown day, for the paw prints on the plain cards
    val cardWeek = remember(selectedDate) { weekOf(selectedDate) }
    val datesByHabit = remember(logs, cardWeek) { logs.filter { it.date in cardWeek }.groupBy({ it.habitId }, { it.date }) }

    // Confetti the moment the last habit is checked off (not when the screen opens on a finished day, nor behind the fox)
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var wasAllDone by remember(selectedDate) { mutableStateOf(isAllDone) }
    LaunchedEffect(isAllDone) {
        if (isAllDone && !wasAllDone && !isCelebrating) confettiTrigger++
        wasAllDone = isAllDone
    }

    // Cards slide in one after another only when the tab first appears, not while scrolling.
    var playEntrance by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(900)
        playEntrance = false
    }

    val card: @Composable (Habit) -> Unit = { habit ->
        val isCompleted = habit.id in completedIds
        val isLast = completedCount + 1 == plan.total && !isCompleted
        val goal = remember(habit) { HabitGoal.of(habit) }
        Box(Modifier.onGloballyPositioned { onCardPositioned(habit.id, it.boundsInRoot()) }) {
            if (goal != null && cardActions != null) {
                ActivityCard(
                    habit = habit,
                    goal = goal,
                    progress = progress.firstOrNull { it.habitId == habit.id && it.date == selectedDate },
                    night = progress.firstOrNull { it.habitId == habit.id && it.runningSince != null },
                    isCompleted = isCompleted,
                    isSoundEnabled = isSoundEnabled,
                    isAllCompletedAfterThis = isLast,
                    isCelebrating = isCelebrating,
                    actions = cardActions
                )
            } else HabitItemCard(
                habit = habit,
                isCompleted = isCompleted,
                onToggle = onToggle,
                isSoundEnabled = isSoundEnabled,
                isAllCompletedAfterThis = isLast && !isCelebrating, // the celebration brings its own fanfare
                week = if (habit.frequency.equals("Weekly", ignoreCase = true)) null
                else cardWeek.map { day -> datesByHabit[habit.id]?.contains(day) == true },
                today = cardWeek.indexOf(selectedDate)
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("today_list").padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
        ) {
            item(key = "week") { WeekStrip(days, selectedDate, today, onSelectDate) }

            if (habits.isEmpty()) {
                item(key = "empty") { EmptyStateCard(onAddClick = onAddClick) }
                return@LazyColumn
            }

            item(key = "panel") {
                Box(Modifier.staggeredEntrance(index = 0, enabled = playEntrance)) {
                    if (isAllDone) {
                        val points = remember(plan) { plan.done.plus(plan.open).sumOf { ScoringEngine.pointsPerCompletion(it) } }
                        HeaderSection(
                            completionPercent = 1f, completedCount = completedCount, totalHabits = plan.total,
                            selectedDate = selectedDate, height = 292.dp, ground = FoxPurple
                        ) { PerfectDay(if (isToday) dayStreak else 0, points) }
                    } else ProgressPanel(completedCount, plan.total, next, isToday)
                }
            }

            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "permission") { PermissionPromptCard(onRequestPermission = onRequestPermission) }
            }

            if (plan.open.isNotEmpty()) {
                item(key = "open_title") {
                    SectionTitle(if (isToday) "Up next" else "Not done", if (isToday) onAddClick else null, Modifier.animateItem())
                }
                itemsIndexed(plan.open, key = { _, habit -> habit.id }) { index, habit ->
                    Column(Modifier.animateItem().staggeredEntrance(index = index + 1, enabled = playEntrance)) {
                        if (index == 1 && isToday) SectionTitle("Later", modifier = Modifier.padding(bottom = 10.dp))
                        card(habit)
                        if (!isToday && habit.id !in completedIds) MissedRow(habit) { onToggle(habit.id) }
                    }
                }
            }

            if (plan.done.isNotEmpty()) {
                item(key = "done_title") {
                    SectionTitle("Done", if (isToday && plan.open.isEmpty()) onAddClick else null, Modifier.animateItem())
                }
                items(plan.done, key = { it.id }) { habit ->
                    Box(Modifier.animateItem()) {
                        if (openedId == habit.id) card(habit)
                        else DoneRow(habit, progress.firstOrNull { it.habitId == habit.id && it.date == selectedDate }) { openedId = habit.id }
                    }
                }
            }

            if (!isToday) {
                item(key = "back") {
                    Button(
                        onClick = { onSelectDate(today) },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("Back to today", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        ConfettiBurst(
            trigger = confettiTrigger,
            colors = listOf(NeonPurple, CyberTeal, StreakRose, Color(0xFFFFC857), Color.White)
        )
    }
}

// ─── The week ───────────────────────────────────────────────────────────

@Composable
private fun WeekStrip(days: List<DayProgress>, selected: String, today: String, onSelect: (String) -> Unit) = Row(
    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween
) {
    days.forEach { day -> WeekDay(day, day.date == selected, day.date == today, Modifier.weight(1f)) { onSelect(day.date) } }
}

@Composable
private fun WeekDay(day: DayProgress, isSelected: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val date = remember(day.date) { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day.date) ?: Date() }
    val name = remember(date) { SimpleDateFormat("EEE", Locale.getDefault()).format(date) }
    val spoken = remember(date) { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(date) }
    val colors = MaterialTheme.colorScheme
    val ground by animateColorAsState(if (isSelected) colors.surface else Color.Transparent, label = "day")
    val fraction by animateFloatAsState(day.fraction, tween(500), label = "ring")
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ground)
            .selectable(isSelected, enabled = !day.isFuture, role = Role.Tab, onClick = onClick)
            .alpha(if (day.isFuture) .45f else 1f)
            .semantics(mergeDescendants = true) {
                contentDescription = if (isToday) "Today, $spoken" else spoken
                stateDescription = if (day.isFuture) "Not yet" else "${day.done} of ${day.total} done"
            }
            .testTag("day_${day.date}")
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            name, fontSize = 13.sp, maxLines = 1,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (isSelected) accent() else colors.onSurfaceVariant
        )
        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
            if (day.isFull) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(FoxOrange), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Pets, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                }
            } else {
                val track = colors.onSurface.copy(alpha = .14f)
                Canvas(Modifier.fillMaxSize()) {
                    val line = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                    val inset = Offset(2.dp.toPx(), 2.dp.toPx())
                    val ring = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx())
                    drawArc(track, 0f, 360f, false, inset, ring, style = line)
                    if (fraction > 0f) drawArc(FoxOrange, -90f, 360f * fraction, false, inset, ring, style = line)
                }
                Text(
                    day.date.takeLast(2).trimStart('0'), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface
                )
            }
        }
    }
}

// ─── The fox's panel ────────────────────────────────────────────────────

@DrawableRes
private fun poseFor(habit: Habit?): Int = when (habit?.let(HabitActivity::of)) {
    HabitActivity.WATER -> R.drawable.fox_pose_drink
    HabitActivity.READING -> R.drawable.fox_pose_read
    HabitActivity.RUNNING, HabitActivity.GYM -> R.drawable.fox_pose_run
    HabitActivity.MEDITATION, HabitActivity.SLEEP -> R.drawable.fox_pose_calm
    else -> R.drawable.fox_pose_wink
}

@Composable
private fun ProgressPanel(done: Int, total: Int, next: Habit?, isToday: Boolean) = FoxPanel(
    pose = poseFor(next),
    title = "$done of $total done",
    detail = when {
        !isToday -> if (total - done == 1) "One is still open." else "${total - done} are still open."
        next != null -> "${next.name} is next."
        else -> ""
    }
) {
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        // With many habits the pieces would become too small to count
        val pieces = if (total <= 8) total else 1
        repeat(pieces) { index ->
            val filled = if (pieces == 1) done.toFloat() / total else if (index < done) 1f else 0f
            val shown by animateFloatAsState(filled, tween(450), label = "piece")
            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(FoxPurpleDark)) {
                Box(Modifier.fillMaxWidth(shown).height(8.dp).clip(CircleShape).background(FoxOrange))
            }
        }
    }
}

/** The purple panel on top of a tab. */
@Composable
internal fun FoxPanel(
    @DrawableRes pose: Int,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    more: @Composable ColumnScope.() -> Unit = {}
) = Row(
    modifier.fillMaxWidth().heightIn(min = 122.dp).clip(PanelShape).background(FoxPurple).semantics(mergeDescendants = true) { }
) {
    Column(Modifier.weight(1f).padding(start = 20.dp, top = 18.dp, bottom = 18.dp)) {
        Text(title, style = PanelTitle)
        Spacer(Modifier.height(3.dp))
        Text(detail, fontSize = 15.sp, lineHeight = 20.sp, color = OnFox, maxLines = 2, overflow = TextOverflow.Ellipsis)
        more()
    }
    // The fox looks over the edge of the panel, which cuts off its feet
    Box(Modifier.padding(start = 10.dp, end = 8.dp).size(112.dp, 122.dp).align(Alignment.Bottom)) {
        Image(
            painterResource(pose), contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(136.dp).align(Alignment.TopCenter).offset(y = 6.dp)
        )
    }
}

@Composable
private fun PerfectDay(streak: Int, points: Int) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Image(painterResource(R.drawable.fox_pose_wink), contentDescription = null, modifier = Modifier.height(164.dp))
    Spacer(Modifier.height(8.dp))
    Text("Perfect day!", style = PanelTitle.copy(fontSize = 28.sp, lineHeight = 33.sp))
    Text(
        if (streak > 1) "$streak days in a row, $points points today" else "$points points",
        fontSize = 16.sp, color = OnFox, textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(6.dp))
    Text("Hold to celebrate", fontSize = 13.sp, color = Color(0xFFE3C6EC), modifier = Modifier.testTag("hold_me_dialog_badge"))
}

// ─── Titles and rows ────────────────────────────────────────────────────

/** The app's purple, light enough to read on the dark theme. */
@Composable
internal fun accent(): Color = if (MaterialTheme.colorScheme.surface.luminance() < .5f) Color(0xFFB79CFF) else Color(0xFF6931D3)

@Composable
internal fun SectionTitle(text: String, onAdd: (() -> Unit)? = null, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
) {
    Text(
        text, Modifier.weight(1f).semantics { heading() },
        fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
    )
    if (onAdd != null) {
        TextButton(onClick = onAdd, modifier = Modifier.testTag("add_habit_button")) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = accent(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(5.dp))
            Text("Add", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = accent())
        }
    }
}

internal class RowLook(val icon: ImageVector, val ground: Color, val ink: Color, val darkGround: Color, val darkInk: Color)

internal fun lookOf(activity: HabitActivity): RowLook = when (activity) {
    HabitActivity.WATER -> RowLook(Icons.Rounded.WaterDrop, Color(0xFFDDF1FD), Color(0xFF0B6FA8), Color(0xFF12374C), Color(0xFF7FD0FA))
    HabitActivity.READING -> RowLook(Icons.AutoMirrored.Rounded.MenuBook, Color(0xFFFDEBD3), Color(0xFFA34A08), Color(0xFF40290F), Color(0xFFFFC48A))
    HabitActivity.RUNNING -> RowLook(Icons.AutoMirrored.Rounded.DirectionsRun, Color(0xFFD9F5EC), Color(0xFF0B7560), Color(0xFF0F3B31), Color(0xFF7FE0C6))
    HabitActivity.GYM -> RowLook(Icons.Rounded.FitnessCenter, Color(0xFFD9F5EC), Color(0xFF0B7560), Color(0xFF0F3B31), Color(0xFF7FE0C6))
    HabitActivity.MEDITATION -> RowLook(Icons.Rounded.SelfImprovement, Color(0xFFEBE3FD), Color(0xFF6931D3), Color(0xFF33264F), Color(0xFFB79CFF))
    HabitActivity.SLEEP -> RowLook(Icons.Rounded.Bedtime, Color(0xFFE0E4F8), Color(0xFF3A4796), Color(0xFF232A52), Color(0xFFA9B6FF))
    HabitActivity.STUDY -> RowLook(Icons.Rounded.Create, Color(0xFFFCE1E7), Color(0xFFB01F45), Color(0xFF47172A), Color(0xFFFF9DB6))
    HabitActivity.OTHER -> RowLook(Icons.Rounded.Star, Color(0xFFFCE1E7), Color(0xFFB01F45), Color(0xFF47172A), Color(0xFFFF9DB6))
}

/** What the habit is about, in its own colors. */
@Composable
internal fun HabitIcon(habit: Habit) {
    val look = remember(habit) { lookOf(HabitActivity.of(habit)) }
    val isDark = MaterialTheme.colorScheme.surface.luminance() < .5f
    Box(Modifier.size(46.dp).clip(CircleShape).background(if (isDark) look.darkGround else look.ground), contentAlignment = Alignment.Center) {
        Icon(look.icon, contentDescription = null, tint = if (isDark) look.darkInk else look.ink, modifier = Modifier.size(25.dp))
    }
}

@Composable
private fun DoneRow(habit: Habit, progress: HabitProgress?, onOpen: () -> Unit) {
    val goal = remember(habit) { HabitGoal.of(habit) }
    val detail = when {
        goal == null -> "Done"
        goal.activity == HabitActivity.SLEEP -> HabitGoal.duration(progress?.amount?.takeIf { it >= 60 } ?: goal.amount)
        else -> doneText(goal)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClickLabel = "Open the card", onClick = onOpen)
            .semantics(mergeDescendants = true) { stateDescription = "Done" }
            .testTag("done_row_${habit.id}")
            .padding(horizontal = 6.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HabitIcon(habit)
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(
                habit.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(detail, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (habit.streak > 0) {
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Streak", tint = FoxOrange, modifier = Modifier.size(17.dp))
            Text(
                if (habit.frequency.equals("Weekly", ignoreCase = true)) "${habit.streak}w" else "${habit.streak}d",
                Modifier.padding(start = 2.dp, end = 12.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(NeonPurple), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
    }
}

/** On an earlier day nobody wants to count glasses again: one tap says that it was done. */
@Composable
private fun MissedRow(habit: Habit, onDone: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically
) {
    Text(
        "Forgot to tick it?", Modifier.weight(1f), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    FilledTonalButton(onClick = onDone, shape = RoundedCornerShape(15.dp), modifier = Modifier.testTag("did_it_${habit.id}")) {
        Text("I did it", fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** The day streak in the top bar. */
@Composable
internal fun StreakPill(days: Int, modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < .5f
    Row(
        modifier
            .clip(CircleShape)
            .background(if (isDark) Color(0xFF3B2413) else Color(0xFFFDEBD3))
            .semantics(mergeDescendants = true) { contentDescription = if (days == 1) "1 day streak" else "$days days streak" }
            .padding(start = 11.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = FoxOrange, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(4.dp))
        Text("$days", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = if (isDark) Color(0xFFFFB98A) else Color(0xFF9A4306))
    }
}

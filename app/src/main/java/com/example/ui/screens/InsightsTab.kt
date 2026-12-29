package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Amount
import com.example.data.DayProgress
import com.example.data.Days
import com.example.data.GoalUnit
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitLog
import com.example.data.HabitMarks
import com.example.data.HabitProgress
import com.example.data.Mark
import com.example.data.MonthInsights
import com.example.data.StreakMilestone
import com.example.data.WeekInsights
import com.example.ui.components.SkeletonChartCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Room at the end of every grid for the number that belongs to its row. */
private val SumWidth = 38.dp

/** How a week or a month went, day by day and habit by habit. */
@Composable
fun InsightsTab(
    habits: ImmutableListWrapper<Habit>,
    logs: ImmutableListWrapper<HabitLog>,
    progress: ImmutableListWrapper<HabitProgress>,
    milestones: ImmutableListWrapper<StreakMilestone>,
    dayStreak: Int,
    onOpenHabit: (Habit) -> Unit,
    onSetGoal: (Habit, Int) -> Unit,
    isLoading: Boolean = false,
    today: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
) {
    if (isLoading) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
        ) { items(3) { SkeletonChartCard() } }
        return
    }

    var isMonth by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable(today) { mutableStateOf(today) } // any day of the week or month on screen
    val first = remember(habits) { habits.minOfOrNull { Days.of(it.createdTimestamp) } ?: today }
    val week = remember(habits, logs, progress, shown, today) { WeekInsights.of(shown, habits, logs, progress, today) }
    val month = remember(habits, logs, shown, today) { MonthInsights.of(shown, habits, logs, today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("insights_list").padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        // Nothing to compare in the first week
        if (habits.isNotEmpty() && !(week.isFirstWeek && !isMonth)) {
            item(key = "span") {
                Choice(listOf(false to "Week", true to "Month"), isMonth, "insights_span") { isMonth = it; shown = today }
            }
            item(key = "dates") {
                val dates = if (isMonth) Days.month(shown) else week.dates
                DateSwitcher(
                    text = if (isMonth) monthAndYear(shown) else weekText(week.dates),
                    hasEarlier = first < dates.first(), hasLater = today > dates.last(),
                    onMove = { shown = if (isMonth) Days.plusMonths(shown, it) else Days.plus(shown, 7 * it) }
                )
            }
        }
        item(key = "panel") {
            val (title, detail) = if (isMonth) month.headline() else week.headline()
            val isGood = if (isMonth) month.perfectDays > 0 else week.done > week.before
            FoxPanel(
                pose = if (isGood) R.drawable.fox_pose_wink else R.drawable.fox_pose_hello,
                title = title, detail = detail, modifier = Modifier.testTag("insights_panel")
            )
        }
        if (habits.isNotEmpty()) {
            if (isMonth) monthItems(month, today, onOpenHabit) else weekItems(week, today, onOpenHabit, onSetGoal)
        }
        if (milestones.isNotEmpty()) {
            item(key = "milestones") { MilestonePath(milestones, maxOf(dayStreak, habits.maxOfOrNull { it.streak } ?: 0)) }
        }
    }
}

private fun weekText(dates: List<String>): String =
    if (dates.first().take(7) == dates.last().take(7)) "${dates.first().takeLast(2).trimStart('0')} to ${dayAndMonth(dates.last())}"
    else "${dayAndMonth(dates.first())} to ${dayAndMonth(dates.last())}"

@Composable
private fun DateSwitcher(text: String, hasEarlier: Boolean, hasLater: Boolean, onMove: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    IconButton(onClick = { onMove(-1) }, enabled = hasEarlier, modifier = Modifier.testTag("insights_earlier")) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Earlier", tint = ink.copy(alpha = if (hasEarlier) 1f else .3f))
    }
    Text(
        text, Modifier.weight(1f).testTag("insights_dates"), fontSize = 16.sp, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface
    )
    IconButton(onClick = { onMove(1) }, enabled = hasLater, modifier = Modifier.testTag("insights_later")) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Later", tint = ink.copy(alpha = if (hasLater) 1f else .3f))
    }
}

/** Seven equal columns and a narrow one for the sum. */
@Composable
private fun SevenAndSum(modifier: Modifier = Modifier, sum: @Composable () -> Unit = {}, seven: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
) {
    seven()
    Box(Modifier.width(SumWidth), contentAlignment = Alignment.CenterEnd) { sum() }
}

// ─── A week ─────────────────────────────────────────────────────────────

private fun LazyListScope.weekItems(week: WeekInsights, today: String, onOpenHabit: (Habit) -> Unit, onSetGoal: (Habit, Int) -> Unit) {
    item(key = "days") { DayByDay(week, today, onOpenHabit) }
    val slipping = week.slipping
    if (week.isCurrent && !week.isFirstWeek && slipping != null) item(key = "advice") { Advice(slipping, onSetGoal) }
    if (week.amounts.isNotEmpty()) item(key = "amounts") { AddsUp(week.amounts.take(3)) }
}

@Composable
private fun DayByDay(week: WeekInsights, today: String, onOpenHabit: (Habit) -> Unit) = TabCard {
    val colors = MaterialTheme.colorScheme
    var selected by remember(week.dates) { mutableIntStateOf(week.dates.indexOf(today).takeIf { it >= 0 } ?: 6) }
    var isShown by remember(week.dates) { mutableStateOf(false) }
    LaunchedEffect(week.dates) { isShown = true }

    CardTitle("Day by day")
    Spacer(Modifier.height(10.dp))
    SevenAndSum {
        week.days.forEachIndexed { index, day ->
            val filled by animateFloatAsState(if (isShown) day.fraction else 0f, tween(600), label = "bar")
            val isSelected = index == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (isSelected) accent().copy(alpha = .1f) else Color.Transparent)
                    .selectable(isSelected, role = Role.Tab) { selected = index }
                    .testTag("insights_day_$index")
                    .clearAndSetSemanticsLabel("${longDay(day.date)}, ${day.done} of ${day.total} done")
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (day.isFuture || day.total == 0) "" else "${day.done}",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (isSelected) colors.onSurface else colors.onSurfaceVariant
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.width(22.dp).height(96.dp).clip(RoundedCornerShape(7.dp))
                        .background(colors.onSurface.copy(alpha = if (day.isFuture || day.total == 0) .03f else .07f)),
                    contentAlignment = Alignment.BottomCenter
                ) { Box(Modifier.fillMaxWidth().fillMaxHeight(filled).clip(RoundedCornerShape(7.dp)).background(FoxOrange)) }
                Spacer(Modifier.height(6.dp))
                Text(
                    shortDay(day.date), fontSize = 13.sp, maxLines = 1,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    val day = week.days[selected]
    Text(
        if (day.date == today) "Today, ${day.done} of ${day.total}" else if (day.isFuture || day.total == 0) longDay(day.date) else "${longDay(day.date)}, ${day.done} of ${day.total}",
        fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface
    )
    Text(dayNote(week, selected), Modifier.testTag("insights_day_note"), fontSize = 14.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant)

    week.habits.forEach { row ->
        RowDivider()
        HabitWeek(row, week.dates) { onOpenHabit(row.habit) }
    }
}

private fun Modifier.clearAndSetSemanticsLabel(label: String) = semantics(mergeDescendants = true) { contentDescription = label }

internal fun dayNote(week: WeekInsights, index: Int): String {
    val day = week.days[index]
    val missed = week.habits.filter { it.marks[index] == Mark.MISSED }.map { it.habit.name }
    val open = week.habits.count { it.marks[index] == Mark.OPEN }
    return when {
        day.isFuture -> "Still to come"
        open > 0 -> if (open == 1) "1 still open" else "$open still open"
        missed.size in 1..2 -> "Missed ${missed.joinToString(" and ")}"
        missed.size > 2 -> "Missed ${missed.size} habits"
        day.total == 0 -> "No habits yet"
        else -> "A full day"
    }
}

@Composable
private fun HabitWeek(row: HabitMarks, dates: List<String>, onClick: () -> Unit) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(role = Role.Button, onClickLabel = "See this habit", onClick = onClick)
        .testTag("insights_habit_${row.habit.id}")
        .clearAndSetSemanticsLabel("${row.habit.name}, done on ${days(row.done)}" + row.marks.indices.filter { row.marks[it] == Mark.MISSED }
            .joinToString("") { ", ${longDay(dates[it])} missed" })
) {
    HabitTitle(row.habit)
    Spacer(Modifier.height(9.dp))
    val ink = MaterialTheme.colorScheme.onSurface
    SevenAndSum(sum = { Text("${row.done}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ink) }) {
        row.marks.forEach { mark ->
            Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.Center) {
                when (mark) {
                    Mark.DONE -> Box(Modifier.size(24.dp).clip(CircleShape).background(FoxOrange), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF2B0F00), modifier = Modifier.size(16.dp))
                    }
                    Mark.MISSED -> Box(Modifier.size(24.dp).border(2.5.dp, ink.copy(alpha = .35f), CircleShape))
                    Mark.OPEN -> Box(Modifier.size(8.dp).clip(CircleShape).background(ink.copy(alpha = .4f)))
                    Mark.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun HabitTitle(habit: Habit, number: String? = null) = Row(verticalAlignment = Alignment.CenterVertically) {
    val look = remember(habit) { lookOf(HabitActivity.of(habit)) }
    Icon(look.icon, contentDescription = null, tint = if (isDark()) look.darkInk else look.ink, modifier = Modifier.size(20.dp))
    Text(
        habit.name, Modifier.weight(1f).padding(horizontal = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis
    )
    if (number != null) Text(number, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    Chevron()
}

/** About half of the goal, or null if it can't get any smaller. */
internal fun easierGoal(goal: HabitGoal): HabitGoal? {
    var easier = goal
    repeat(200) {
        val next = easier.changedBy(-1)
        if (easier.amount * 2 <= goal.amount || next.amount >= easier.amount) return easier.takeIf { it.amount < goal.amount }
        easier = next
    }
    return easier.takeIf { it.amount < goal.amount }
}

@Composable
private fun Advice(row: HabitMarks, onSetGoal: (Habit, Int) -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (isDark()) Color(0xFF3B2413) else Color(0xFFF8E9DC)).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    val easier = remember(row.habit) { HabitGoal.of(row.habit)?.takeIf { it.activity != HabitActivity.SLEEP }?.let(::easierGoal) }
    Image(painterResource(R.drawable.fox_pose_calm), contentDescription = null, modifier = Modifier.width(74.dp))
    Column(Modifier.weight(1f).padding(start = 14.dp)) {
        Text(
            "${row.habit.name} slips most", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            when {
                easier != null -> "A smaller goal is easier to keep."
                !row.habit.isNotificationEnabled -> "A reminder could help. Tap the habit to set one."
                else -> "Another time of the day may suit it better."
            },
            fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (easier != null) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onSetGoal(row.habit, easier.amount) }, shape = RoundedCornerShape(15.dp), modifier = Modifier.testTag("easier_goal")
            ) { Text("Make it ${easier.total()}", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** "33" and "glasses of water" */
internal fun amountTexts(amount: Amount): Pair<String, String> = when (amount.unit) {
    GoalUnit.GLASS -> number(amount.amount) to if (amount.amount == 1) "glass of water" else "glasses of water"
    GoalUnit.SET -> number(amount.amount) to if (amount.amount == 1) "set" else "sets"
    GoalUnit.PAGE -> number(amount.amount) to if (amount.amount == 1) "page read" else "pages read"
    GoalUnit.METER -> HabitGoal(amount.activity, amount.unit, 1).number(amount.amount) to if (amount.amount == 1_000) "kilometre" else "kilometres"
    GoalUnit.STEP -> number(amount.amount) to "steps"
    GoalUnit.SECOND -> {
        val what = when (amount.activity) {
            HabitActivity.SLEEP -> "slept"
            HabitActivity.MEDITATION -> "of calm"
            HabitActivity.STUDY -> "studied"
            HabitActivity.READING -> "read"
            else -> "moved"
        }
        val minutes = amount.amount / 60
        if (minutes < 120) number(minutes) to "${if (minutes == 1) "minute" else "minutes"} $what"
        else (if (minutes % 60 < 6) "${minutes / 60}" else String.format(Locale.getDefault(), "%.1f", minutes / 60f)) to "hours $what"
    }
}

@Composable
private fun AddsUp(amounts: List<Amount>) = Column {
    SectionTitle("What it adds up to", modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 9.dp))
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        amounts.forEach { amount ->
            val look = lookOf(amount.activity)
            val (count, what) = amountTexts(amount)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(if (isDark()) look.darkGround else look.ground)
                    .semantics(mergeDescendants = true) { }.padding(horizontal = 13.dp, vertical = 14.dp)
            ) {
                Icon(look.icon, contentDescription = null, tint = if (isDark()) look.darkInk else look.ink, modifier = Modifier.size(24.dp))
                Text(count, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(what, fontSize = 14.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f))
            }
        }
    }
}

// ─── A month ────────────────────────────────────────────────────────────

private fun LazyListScope.monthItems(month: MonthInsights, today: String, onOpenHabit: (Habit) -> Unit) {
    item(key = "calendar") { MonthCalendar(month, today) }
    val strongest = month.strongest
    if (strongest != null) item(key = "weekdays") { Weekdays(month, strongest) }
    item(key = "habits") {
        TabCard {
            CardTitle("Habit by habit", "Days done, out of ${month.countedDays}")
            month.habits.forEach { row ->
                RowDivider()
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = "See this habit") { onOpenHabit(row.habit) }
                        .testTag("month_habit_${row.habit.id}").padding(bottom = 4.dp)
                ) {
                    HabitTitle(row.habit, "${row.done}")
                    Spacer(Modifier.height(8.dp))
                    FilledBar(row.done.toFloat() / month.countedDays.coerceAtLeast(1))
                }
            }
        }
    }
}

@Composable
private fun MonthCalendar(month: MonthInsights, today: String) = TabCard {
    val colors = MaterialTheme.colorScheme
    CardTitle("Your month", "A paw is a day with everything done.")
    Spacer(Modifier.height(12.dp))
    val names = remember(today) { Days.week(today).map(::shortDay) }
    SevenAndSum(sum = { Text("Done", fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1) }) {
        names.forEach { Text(it, Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center, color = colors.onSurfaceVariant, maxLines = 1) }
    }
    month.weeks.forEach { week ->
        val counted = week.filterNotNull().filter { !it.isFuture && it.total > 0 }
        SevenAndSum(sum = {
            if (counted.isNotEmpty()) Text("${counted.sumOf { it.done }}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        }) {
            week.forEach { day -> Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) { if (day != null) CalendarDay(day, day.date == today) } }
        }
    }
}

@Composable
private fun CalendarDay(day: DayProgress, isToday: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    val isCounted = !day.isFuture && day.total > 0
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(if (isToday) accent().copy(alpha = .14f) else Color.Transparent)
            .clearAndSetSemantics { contentDescription = dayAndMonth(day.date) + if (isCounted) ", ${day.done} of ${day.total} done" else "" },
        contentAlignment = Alignment.Center
    ) {
        if (day.isFull && !day.isFuture) Box(Modifier.size(34.dp).clip(CircleShape).background(FoxOrange), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Pets, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        } else {
            if (isCounted) Canvas(Modifier.size(34.dp)) {
                val line = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round)
                val inset = Offset(line.width / 2, line.width / 2)
                val ring = Size(size.width - line.width, size.height - line.width)
                drawArc(ink.copy(alpha = .12f), 0f, 360f, false, inset, ring, style = line)
                if (day.done > 0) drawArc(FoxOrange, -90f, 360f * day.fraction, false, inset, ring, style = line)
            }
            Text(
                day.date.takeLast(2).trimStart('0'), fontSize = 13.sp, fontWeight = if (isCounted) FontWeight.Bold else FontWeight.Normal,
                color = if (isCounted) ink else ink.copy(alpha = .6f)
            )
        }
    }
}

@Composable
private fun Weekdays(month: MonthInsights, strongest: Int) = TabCard {
    val colors = MaterialTheme.colorScheme
    val week = remember { Days.week("2026-12-21") } // any week, for the names
    val averages = month.weekdays.map { it ?: 0.0 }
    fun short(value: Double) = if (value % 1.0 < .05) "${value.toInt()}" else String.format(Locale.getDefault(), "%.1f", value)
    CardTitle(
        "${longDay(week[strongest])} is your strongest day",
        "${short(averages[strongest])} habits on average." + (month.hardest?.let { " ${longDay(week[it])} is the hardest." } ?: "")
    )
    Spacer(Modifier.height(10.dp))
    val top = averages.max().coerceAtLeast(.1)
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = averages.withIndex().joinToString { (day, value) -> "${longDay(week[day])} ${short(value)}" }
        },
        verticalAlignment = Alignment.Bottom
    ) {
        averages.forEachIndexed { index, value ->
            val isNamed = index == strongest || index == month.hardest
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isNamed) short(value) else "", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.width(22.dp).height((76 * value / top).coerceAtLeast(3.0).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (index == strongest) FoxOrange else colors.onSurface.copy(alpha = .2f))
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    shortDay(week[index]), fontSize = 13.sp, maxLines = 1, fontWeight = if (index == strongest) FontWeight.Bold else FontWeight.Normal,
                    color = if (index == strongest) colors.onSurface else colors.onSurfaceVariant
                )
            }
        }
    }
}

// ─── The way to the next milestone ──────────────────────────────────────

/** The fox walks from one milestone to the next with every day of the longest running streak. */
@Composable
private fun MilestonePath(milestones: List<StreakMilestone>, streak: Int) = TabCard {
    val colors = MaterialTheme.colorScheme
    val next = milestones.firstOrNull { !it.isAchieved }
    if (next == null) CardTitle("Every milestone reached", "${days(milestones.last().targetStreak)} in a row. The fox is proud of you.")
    else CardTitle(
        "${days((next.targetStreak - streak).coerceAtLeast(1))} to your ${if (milestones.any { it.isAchieved }) "next" else "first"} milestone",
        "${next.name}, at ${days(next.targetStreak)} in a row"
    )
    Spacer(Modifier.height(8.dp))
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(122.dp).testTag("milestone_path").clearAndSetSemantics {
            contentDescription = "${days(streak)} in a row. Milestones at ${milestones.joinToString { "${it.targetStreak}" }} days."
        }
    ) {
        val label = 64.dp
        val step = (maxWidth - label) / (milestones.size - 1).coerceAtLeast(1)
        fun center(index: Int) = label / 2 + step * index
        // Between two milestones the fox is as far as the streak is
        val reached = milestones.indexOfLast { streak >= it.targetStreak }
        val from = if (reached < 0) 0 else milestones[reached].targetStreak
        val position = when {
            reached == milestones.lastIndex -> center(reached)
            reached < 0 -> center(0) * (streak.toFloat() / milestones.first().targetStreak)
            else -> center(reached) + step * ((streak - from).toFloat() / (milestones[reached + 1].targetStreak - from))
        }
        val track = 72.dp
        Box(Modifier.offset(y = track - 4.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = .12f)))
        Box(Modifier.offset(y = track - 4.dp).width(position).height(8.dp).clip(CircleShape).background(FoxOrange))
        milestones.forEachIndexed { index, milestone ->
            Box(
                Modifier.offset(x = center(index) - 21.dp, y = track - 21.dp).size(42.dp).clip(CircleShape)
                    .background(if (milestone.isAchieved) FoxOrange else colors.surface)
                    .then(if (milestone.isAchieved) Modifier else Modifier.border(4.dp, colors.onSurface.copy(alpha = .16f), CircleShape)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Pets, contentDescription = null, modifier = Modifier.size(21.dp),
                    tint = if (milestone.isAchieved) Color.White else colors.onSurface.copy(alpha = .3f)
                )
            }
            Text(
                days(milestone.targetStreak), Modifier.offset(x = center(index) - label / 2, y = track + 26.dp).width(label),
                fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1, fontWeight = if (milestone.isAchieved) FontWeight.Bold else FontWeight.Normal,
                color = if (milestone.isAchieved) colors.onSurface else colors.onSurfaceVariant
            )
        }
        Image(
            painterResource(R.drawable.fox_pose_run), contentDescription = null,
            modifier = Modifier.offset(x = (position - 24.dp).coerceIn(0.dp, maxWidth - 48.dp)).height(50.dp)
        )
    }
}

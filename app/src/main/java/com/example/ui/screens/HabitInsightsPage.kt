package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Days
import com.example.data.GoalUnit
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.data.HabitLog
import com.example.data.HabitMarks
import com.example.data.HabitProgress
import com.example.data.dailyAmounts

/** How one habit is going: its streaks, the last two weeks, and what it asks for. */
@Composable
fun HabitInsightsPage(
    habit: Habit,
    logs: List<HabitLog>,
    progress: List<HabitProgress>,
    today: String,
    onEdit: () -> Unit,
    onBack: () -> Unit
) = SubPage(habit.name, onBack, "habit_insights_page") {
    val goal = remember(habit) { HabitGoal.of(habit) }
    val look = remember(habit) { lookOf(HabitActivity.of(habit)) }
    val month = remember(habit, logs, today) { HabitMarks.of(habit, Days.month(today), logs, today) }
    val isWeekly = habit.frequency.equals("Weekly", ignoreCase = true)
    val span = if (isWeekly) "weeks" else "days"
    Row(
        Modifier.fillMaxWidth().clip(PanelShape).background(if (isDark()) look.darkGround else look.ground).padding(horizontal = 10.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top
    ) {
        Fact("${habit.streak}", "$span in a row")
        Fact("${habit.bestStreak}", "longest streak")
        Fact("${month.done}", if (isWeekly) "times this month" else "of ${days(month.possible)} this month")
    }
    LastTwoWeeks(habit, goal, logs, progress, today, if (isDark()) look.darkInk else look.ink)
    val isDoneToday = remember(habit, logs, today) { logs.any { it.habitId == habit.id && it.date == today } }
    val toBest = habit.bestStreak - habit.streak
    FoxStrip(
        pose = if (isDoneToday) R.drawable.fox_pose_wink else R.drawable.fox_pose_run,
        title = when {
            habit.streak == 0 -> "Every streak starts with one"
            toBest > 0 -> "Match your best in $toBest ${if (toBest == 1) span.dropLast(1) else span}"
            else -> "This is your longest run"
        },
        detail = when {
            isDoneToday -> "Today is done."
            habit.streak == 0 -> "Today is a good day for it."
            isWeekly -> "Once this week keeps it going."
            else -> "Do it today to keep it going."
        }
    )
    TabCard {
        if (goal != null) {
            LinkRow(Icons.Rounded.Flag, "Daily goal", goal.total(), "habit_goal_row", onEdit)
            RowDivider(6)
        }
        LinkRow(Icons.Rounded.Notifications, "Reminder", if (habit.isNotificationEnabled) reminderText(habit.reminderTime).ifEmpty { "None" } else "None", "habit_reminder_row", onEdit)
    }
}

@Composable
private fun RowScope.Fact(value: String, label: String) = Column(
    Modifier.weight(1f).semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally
) {
    val ink = MaterialTheme.colorScheme.onSurface
    Text(value, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = ink)
    Text(label, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, color = ink.copy(alpha = .8f))
}

private fun chartTitle(goal: HabitGoal?): String = when (goal?.unit) {
    GoalUnit.GLASS -> "Glasses a day"
    GoalUnit.SET -> "Sets a day"
    GoalUnit.PAGE -> "Pages a day"
    GoalUnit.METER -> "Kilometres a day"
    GoalUnit.STEP -> "Steps a day"
    GoalUnit.SECOND -> if (goal.activity == HabitActivity.SLEEP) "Hours of sleep" else "Minutes a day"
    null -> "Day by day"
}

@Composable
private fun LastTwoWeeks(habit: Habit, goal: HabitGoal?, logs: List<HabitLog>, progress: List<HabitProgress>, today: String, color: Color) = TabCard {
    val colors = MaterialTheme.colorScheme
    val dates = remember(today) { List(14) { Days.plus(today, it - 13) } }
    val amounts = remember(habit, logs, progress, today) {
        if (goal != null) dailyAmounts(habit, goal, dates, logs, progress)
        else logs.filter { it.habitId == habit.id }.mapTo(HashSet()) { it.date }.let { done -> dates.map { if (it in done) 1 else 0 } }
    }
    var selected by remember { mutableIntStateOf(13) }
    val target = goal?.amount ?: 1
    val top = maxOf(amounts.max(), target).toFloat()
    val room = 112.dp

    CardTitle(chartTitle(goal), "The last two weeks." + if (goal != null) " The line is your goal, ${goal.total()}." else "")
    Spacer(Modifier.height(14.dp))
    Box(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            dates.forEachIndexed { index, date ->
                val amount = amounts[index]
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (index == selected) colors.onSurface.copy(alpha = .07f) else Color.Transparent)
                        .selectable(index == selected, role = Role.Tab) { selected = index }
                        .semantics(mergeDescendants = true) { contentDescription = "${longDay(date)}, ${dayAndMonth(date)}, ${amountText(goal, amount)}" },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.height(room), contentAlignment = Alignment.BottomCenter) {
                        if (amount > 0) Box(
                            Modifier.width(12.dp).fillMaxHeight((amount / top).coerceAtLeast(.03f))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color)
                        )
                    }
                    HorizontalDivider(color = colors.onSurface.copy(alpha = .3f))
                    Text(
                        if ((13 - index) % 7 == 0 || index == 0) dayOfMonth(date) else "", Modifier.height(24.dp).padding(top = 4.dp),
                        fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1
                    )
                }
            }
        }
        if (goal != null) HorizontalDivider(Modifier.offset(y = room * (1 - target / top)), thickness = 1.5.dp, color = colors.onSurface.copy(alpha = .45f))
    }
    Spacer(Modifier.height(6.dp))
    Row {
        Text(
            if (dates[selected] == today) "Today" else "${longDay(dates[selected])}, ${dayAndMonth(dates[selected])}",
            Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface
        )
        Text(amountText(goal, amounts[selected]), Modifier.testTag("habit_day_amount"), fontSize = 15.sp, color = colors.onSurfaceVariant)
    }
}

private fun dayOfMonth(date: String) = date.takeLast(2).trimStart('0')

internal fun amountText(goal: HabitGoal?, amount: Int): String = when {
    amount <= 0 -> if (goal == null) "Not done" else "Nothing"
    goal == null -> "Done"
    goal.isTimer && amount < 60 -> "Under a minute"
    else -> goal.copy(amount = amount).total()
}

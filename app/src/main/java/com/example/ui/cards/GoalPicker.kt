package com.example.ui.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Habit
import com.example.data.HabitGoal
import com.example.ui.theme.NeonPurple

/**
 * Chooses how much a habit asks for each day, or that a simple tick is enough.
 *
 * @param habit the habit with its current [Habit.goalAmount]; it must have a [HabitGoal.suggestedFor]
 * @param onChange gets the new [Habit.goalAmount]
 */
@Composable
fun GoalPicker(habit: Habit, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val suggested = HabitGoal.suggestedFor(habit) ?: return
    val goal = HabitGoal.of(habit)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (goal != null) Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundButton("−", "Less", "goal_less") { onChange(goal.changedBy(-1).amount) }
            Text(
                goal.total(), fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).testTag("goal_amount")
            )
            RoundButton("+", "More", "goal_more") { onChange(goal.changedBy(1).amount) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Interactive card", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    if (goal == null) "Off: one tap ticks the habit off"
                    else if (goal.isTimer) "On: the card has a timer" else "On: every tap adds ${goal.stepName()}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = goal != null,
                onCheckedChange = { onChange(if (it) suggested.amount else HabitGoal.PLAIN) },
                modifier = Modifier.testTag("goal_switch")
            )
        }
    }
}

@Composable
fun GoalDialog(habit: Habit, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var chosen by remember(habit.id) { mutableIntStateOf(habit.goalAmount) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(habit.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GoalPicker(habit.copy(goalAmount = chosen), onChange = { chosen = it })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(chosen) }, modifier = Modifier.testTag("goal_save")) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RoundButton(sign: String, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(NeonPurple.copy(alpha = .14f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) { Text(sign, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = NeonPurple, modifier = Modifier.padding(bottom = 2.dp)) }
}

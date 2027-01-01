package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Habit
import com.example.data.HabitActivity
import com.example.data.HabitGoal
import com.example.ui.cards.ActivityCard
import com.example.ui.cards.CardActions

private const val MAX_NAME = 40
private const val WEEKLY = "Weekly"
private const val DAILY = "Daily"
private val UsualTimes = listOf("08:00", "12:30", "19:00", "21:30")
private val Categories = listOf("Health", "Fitness", "Mindfulness", "Productivity", "General")
private val DeleteRed = Color(0xFFB3182F)

/** [habit] with a new name. A goal that was chosen for another kind of habit does not fit any more. */
internal fun renamed(habit: Habit, name: String): Habit {
    val changed = habit.copy(name = name)
    val old = HabitGoal.suggestedFor(habit)
    val new = HabitGoal.suggestedFor(changed)
    return if (habit.goalAmount > 0 && (old?.unit != new?.unit || old?.activity != new?.activity)) changed.copy(goalAmount = 0) else changed
}

// ─── A new habit ────────────────────────────────────────────────────────

private class Idea(val name: String, val label: String, val detail: String)

private val Ideas = listOf(
    Idea("Meditate 10 minutes", "Meditate", "10 minutes"), Idea("Gym 4 sets", "Gym", "4 sets"),
    Idea("Walk 5,000 steps", "Walk", "5,000 steps"), Idea("Study 1 hour", "Study", "1 hour"),
    Idea("Sleep 8 hours", "Sleep", "8 hours"), Idea("Call a friend", "Call a friend", "Just a tick")
)

/** Type what you want to do, and see the card it becomes. */
@Composable
fun NewHabitPage(onAdd: (Habit) -> Unit, onDone: () -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var goalAmount by rememberSaveable { mutableIntStateOf(0) }
    var frequency by rememberSaveable { mutableStateOf(DAILY) }
    var times by rememberSaveable { mutableStateOf("") }
    var added by remember { mutableStateOf<Habit?>(null) }
    val draft = Habit(
        name = name.trim(), category = HabitActivity.categoryFor(name), frequency = frequency, goalAmount = goalAmount,
        reminderTime = times.ifEmpty { null }, isNotificationEnabled = times.isNotEmpty()
    )
    added?.let { Added(it, onDone); return }

    fun rename(to: String) {
        goalAmount = renamed(draft, to.trim()).goalAmount
        name = to.take(MAX_NAME)
    }

    val focus = LocalFocusManager.current
    SubPage(
        "New habit", onClose, "new_habit_page", isClose = true,
        bottom = if (draft.name.isEmpty()) null else ({
            BigButton("Add this habit", "add_this_habit", onClick = { focus.clearFocus(); onAdd(draft); added = draft })
        })
    ) {
        Column {
            Text(
                "What do you want to do?", Modifier.padding(start = 4.dp, bottom = 8.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            NameField(name, "Read 20 pages", "new_habit_name", ::rename)
        }
        if (draft.name.isEmpty()) {
            FoxStrip(R.drawable.fox_pose_hello, "Tell me what and how much. I make the card for it.")
            Text(
                "Or start with one of these", Modifier.padding(start = 4.dp, top = 4.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Ideas.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) { pair.forEach { idea -> IdeaCard(idea, Modifier.weight(1f)) { rename(idea.name) } } }
            }
        } else {
            CardPreview(draft)
            GoalAndFrequency(draft, onGoal = { goalAmount = it }, onFrequency = { frequency = it })
            Reminders(times, "Remind me", UsualTimes) { times = it }
            InteractiveSwitch(draft) { goalAmount = it }
        }
    }
}

@Composable
private fun NameField(name: String, example: String, tag: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = name, onValueChange = onChange, singleLine = true, shape = RoundedCornerShape(20.dp),
        placeholder = { Text(example, fontSize = 18.sp) },
        textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        trailingIcon = if (name.isEmpty()) null else ({ IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Clear") } }),
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

@Composable
private fun IdeaCard(idea: Idea, modifier: Modifier, onClick: () -> Unit) {
    val look = remember(idea) { lookOf(HabitActivity.of(Habit(name = idea.name))) }
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(if (isDark()) look.darkGround else look.ground)
            .clickable(role = Role.Button, onClick = onClick).testTag("idea_${idea.label}").padding(15.dp)
    ) {
        Icon(look.icon, contentDescription = null, tint = if (isDark()) look.darkInk else look.ink, modifier = Modifier.size(29.dp))
        Spacer(Modifier.height(11.dp))
        Text(idea.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(idea.detail, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f))
    }
}

private val NoActions = CardActions({ _, _ -> }, {}, {}, {}, {}, {}, { _, _, _ -> }, {})

/** The real card, only to look at. */
@Composable
private fun CardPreview(habit: Habit) = Box(
    Modifier.fillMaxWidth().testTag("card_preview").clearAndSetSemantics { contentDescription = "Your card: ${habit.name}, ${habitSummary(habit)}" }
) {
    val goal = remember(habit) { HabitGoal.of(habit) }
    if (goal != null) ActivityCard(
        habit = habit, goal = goal, progress = null, night = null, isCompleted = false, isSoundEnabled = false,
        isAllCompletedAfterThis = false, isCelebrating = false, actions = NoActions
    ) else HabitItemCard(
        habit = habit, isCompleted = false, onToggle = {}, isSoundEnabled = false,
        week = if (habit.frequency == WEEKLY) null else List(7) { false }, today = remember { todayIndex() }
    )
    Box(Modifier.matchParentSize().pointerInput(Unit) { }) // keeps touches away from the card
}

private fun todayIndex() = (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7

@Composable
private fun Added(habit: Habit, onClose: () -> Unit) = SubPage(
    "", onClose, "habit_added_page", isClose = true, bottom = { BigButton("Back to Today", "back_to_today", onClose) }
) {
    Image(painterResource(R.drawable.fox_pose_wink), contentDescription = null, modifier = Modifier.height(220.dp).align(Alignment.CenterHorizontally))
    Text(
        "It’s on your list", Modifier.fillMaxWidth(), style = PanelTitle.copy(fontSize = 32.sp, lineHeight = 38.sp, color = MaterialTheme.colorScheme.onBackground),
        textAlign = TextAlign.Center
    )
    Text(
        if (habit.isNotificationEnabled) nudgeText(habit.reminderTime) else "No reminder. You can add one in Settings.",
        Modifier.fillMaxWidth(), fontSize = 17.sp, lineHeight = 23.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    CardPreview(habit)
}

// ─── Changing a habit ───────────────────────────────────────────────────

/** Everything about a habit on one page. Nothing changes before it is saved. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditHabitPage(habit: Habit, daysDone: Int, onSave: (Habit) -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(habit.name) }
    var goalAmount by rememberSaveable { mutableIntStateOf(habit.goalAmount) }
    var frequency by rememberSaveable { mutableStateOf(if (habit.frequency.equals(WEEKLY, ignoreCase = true)) WEEKLY else DAILY) }
    var times by rememberSaveable { mutableStateOf(if (habit.isNotificationEnabled) timesOf(habit.reminderTime).joinToString(",") else "") }
    var category by rememberSaveable { mutableStateOf(habit.category) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val draft = habit.copy(
        name = name.trim(), category = category.trim().ifEmpty { "General" }, frequency = frequency, goalAmount = goalAmount,
        // Turned off, the times stay stored as they were
        reminderTime = times.ifEmpty { habit.reminderTime.takeIf { !habit.isNotificationEnabled } }, isNotificationEnabled = times.isNotEmpty()
    )
    SubPage(
        habit.name, onBack, "edit_habit_page",
        bottom = { BigButton("Save", "save_habit", onClick = { onSave(draft) }, isEnabled = draft.name.isNotEmpty() && draft != habit) }
    ) {
        TabCard {
            CardTitle("Name")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HabitIcon(draft)
                Spacer(Modifier.width(12.dp))
                NameField(name, habit.name, "edit_habit_name") { goalAmount = renamed(draft, it.trim()).goalAmount; name = it.take(MAX_NAME) }
            }
        }
        GoalAndFrequency(draft, onGoal = { goalAmount = it }, onFrequency = { frequency = it })
        Reminders(times, "Reminders", emptyList()) { times = it }
        InteractiveSwitch(draft) { goalAmount = it }
        TabCard {
            CardTitle("Category")
            Spacer(Modifier.height(10.dp))
            Chips((Categories + habit.category).distinct(), setOf(category), { it }, "category") { category = it }
        }
        Row(
            Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { isDeleting = true }
                .testTag("delete_habit").heightIn(min = 48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val red = if (isDark()) Color(0xFFFF8A9A) else DeleteRed
            Icon(Icons.Rounded.Delete, contentDescription = null, tint = red, modifier = Modifier.size(21.dp))
            Text("Delete this habit", Modifier.padding(start = 9.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = red)
        }
    }
    if (isDeleting) ModalBottomSheet(onDismissRequest = { isDeleting = false }, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HabitIcon(habit)
                Text(
                    "Delete ${habit.name}?", Modifier.padding(start = 14.dp), fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(deleteText(daysDone), fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton("Delete it", "confirm_delete", onDelete, ground = DeleteRed, ink = Color.White)
            BigButton(
                "Keep it", "keep_habit", { isDeleting = false }, ground = accent().copy(alpha = .14f), ink = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** "You get a nudge every day at 8:00 AM and 6:30 PM." */
internal fun nudgeText(times: String?): String {
    val all = timesOf(times).map { reminderText(it) }
    val list = if (all.size < 2) all.joinToString("") else all.dropLast(1).joinToString(", ") + " and " + all.last()
    return "You get a nudge every day at $list."
}

internal fun deleteText(daysDone: Int): String =
    if (daysDone == 0) "It has no history yet. This can’t be undone."
    else "Its ${days(daysDone)} of history and its points go too. This can’t be undone."

// ─── What both pages ask ────────────────────────────────────────────────

@Composable
private fun GoalAndFrequency(habit: Habit, onGoal: (Int) -> Unit, onFrequency: (String) -> Unit) = TabCard {
    val goal = HabitGoal.of(habit)
    if (goal != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(false) { onGoal(goal.changedBy(-1).amount) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Goal for a day", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    goal.total(), Modifier.testTag("goal_amount"), fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface
                )
            }
            RoundButton(true) { onGoal(goal.changedBy(1).amount) }
        }
        Spacer(Modifier.height(14.dp))
    }
    Choice(listOf(DAILY to "Every day", WEEKLY to "Once a week"), habit.frequency, "frequency", onFrequency)
}

@Composable
private fun RoundButton(isMore: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(50.dp).clip(CircleShape).background(accent().copy(alpha = .14f)).clickable(role = Role.Button, onClick = onClick)
        .testTag(if (isMore) "goal_more" else "goal_less"),
    contentAlignment = Alignment.Center
) {
    Icon(if (isMore) Icons.Rounded.Add else Icons.Rounded.Remove, if (isMore) "More" else "Less", tint = accent(), modifier = Modifier.size(25.dp))
}

/** @param times "HH:mm" with commas between them, or nothing */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Reminders(times: String, title: String, usual: List<String>, onChange: (String) -> Unit) = TabCard {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val chosen = timesOf(times)
    fun save(new: Collection<String>) = onChange(new.distinct().sorted().joinToString(","))
    CardTitle(title)
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (usual + chosen).distinct().sorted().forEach { time ->
            val isOn = time in chosen
            Chip(reminderText(time), isOn, "time_$time", hasCross = isOn && usual.isEmpty()) { save(if (isOn) chosen - time else chosen + time) }
        }
        Row(
            Modifier.clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .3f), CircleShape)
                .clickable(role = Role.Button) { isPicking = true }.testTag("add_time").heightIn(min = 46.dp).padding(start = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
            Text(
                if (usual.isEmpty()) "Add a time" else "Other", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
    Text(
        if (chosen.isEmpty()) "No reminders. The fox stays quiet about this one." else nudgeText(times),
        Modifier.padding(top = 10.dp), fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (isPicking) TimeDialog(onPick = { isPicking = false; save(chosen + it) }, onDismiss = { isPicking = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(onClick = { onPick(String.format(java.util.Locale.US, "%02d:%02d", state.hour, state.minute)) }, modifier = Modifier.testTag("time_save")) { Text("Set") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(values: List<String>, chosen: Set<String>, label: (String) -> String, tag: String, onClick: (String) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value -> Chip(label(value), value in chosen, "${tag}_$value", hasCross = false) { onClick(value) } }
    }

@Composable
private fun Chip(text: String, isOn: Boolean, tag: String, hasCross: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (isOn) colors.primary else Color.Transparent)
            .then(if (isOn) Modifier else Modifier.border(2.dp, colors.onSurface.copy(alpha = .3f), CircleShape))
            .toggleable(isOn, role = Role.Checkbox) { onClick() }
            .testTag(tag)
            .heightIn(min = 46.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val ink = if (isOn) colors.onPrimary else colors.onSurface
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink)
        if (hasCross) Icon(Icons.Rounded.Close, contentDescription = null, tint = ink, modifier = Modifier.padding(start = 6.dp).size(18.dp))
    }
}

/** Only for habits that could have an interactive card. */
@Composable
private fun InteractiveSwitch(habit: Habit, onGoal: (Int) -> Unit) {
    if (HabitGoal.suggestedFor(habit) == null) return
    TabCard {
        SwitchRow(
            Icons.Rounded.TouchApp, "Interactive card", "Off means one tap ticks it", habit.goalAmount != HabitGoal.PLAIN, "interactive_switch"
        ) { onGoal(if (it) 0 else HabitGoal.PLAIN) }
    }
}

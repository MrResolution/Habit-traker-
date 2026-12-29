package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Days
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

internal fun days(count: Int): String = if (count == 1) "1 day" else "$count days"
internal fun points(count: Int): String = if (count == 1) "1 point" else "${number(count)} points"
internal fun number(count: Int): String = NumberFormat.getIntegerInstance().format(count)

private fun formatted(date: String, pattern: String) = SimpleDateFormat(pattern, Locale.getDefault()).format(Days.parse(date))

/** "Mon" */
internal fun shortDay(date: String): String = formatted(date, "EEE")
/** "Monday" */
internal fun longDay(date: String): String = formatted(date, "EEEE")
/** "21 December" */
internal fun dayAndMonth(date: String): String = formatted(date, "d MMMM")
/** "December 2026" */
internal fun monthAndYear(date: String): String = formatted(date, "LLLL yyyy")

/** "8:00 AM, 6:30 PM" */
internal fun reminderText(times: String?): String = timesOf(times).joinToString(", ", transform = ::clockTime)

internal fun timesOf(times: String?): List<String> = times?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.sorted().orEmpty()

private fun clockTime(time: String): String =
    runCatching { SimpleDateFormat("HH:mm", Locale.US).parse(time) }.getOrNull()
        ?.let { SimpleDateFormat("h:mm a", Locale.getDefault()).format(it) } ?: time

@Composable
internal fun isDark(): Boolean = MaterialTheme.colorScheme.surface.luminance() < .5f

// ─── Pages ──────────────────────────────────────────────────────────────

/** A page over the tabs, with a way back and room for one big button at the bottom. */
@Composable
internal fun SubPage(
    title: String,
    onBack: () -> Unit,
    tag: String,
    isClose: Boolean = false,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = Column(
    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .pointerInput(Unit) { } // touches must not reach the tab behind the page
        .statusBarsPadding().navigationBarsPadding().imePadding().testTag(tag)
) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("page_back")) {
            Icon(
                if (isClose) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = if (isClose) "Close" else "Back", tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            title, Modifier.weight(1f).semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content
    )
    if (bottom != null) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), content = bottom)
}

@Composable
internal fun BigButton(
    text: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier, isEnabled: Boolean = true,
    ground: Color = MaterialTheme.colorScheme.primary, ink: Color = MaterialTheme.colorScheme.onPrimary
) = Button(
    onClick = onClick, enabled = isEnabled, shape = RoundedCornerShape(18.dp),
    colors = ButtonDefaults.buttonColors(containerColor = ground, contentColor = ink),
    modifier = modifier.fillMaxWidth().heightIn(min = 54.dp).testTag(tag)
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }

// ─── Cards and rows ─────────────────────────────────────────────────────

@Composable
internal fun TabCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp), content = content
)

/** A title with a card below it. */
@Composable
internal fun Titled(title: String, content: @Composable ColumnScope.() -> Unit) = Column {
    SectionTitle(title, modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 9.dp))
    TabCard(content = content)
}

@Composable
internal fun CardTitle(title: String, detail: String? = null) = Column {
    Text(
        title, Modifier.semantics { heading() }, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
    if (detail != null) Text(detail, fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun RowDivider(space: Int = 12) = HorizontalDivider(
    Modifier.padding(vertical = space.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)
)

@Composable
internal fun RowTexts(title: String, detail: String?, modifier: Modifier = Modifier) = Column(modifier) {
    Text(
        title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2, overflow = TextOverflow.Ellipsis
    )
    if (detail != null) Text(detail, fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Chevron() = Icon(
    Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)
)

@Composable
internal fun LinkRow(icon: ImageVector, title: String, detail: String?, tag: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).testTag(tag).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Icon(icon, contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
    RowTexts(title, detail, Modifier.weight(1f).padding(horizontal = 13.dp))
    Chevron()
}

/** The whole row flips the switch. */
@Composable
internal fun SwitchRow(icon: ImageVector, title: String, detail: String, isOn: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    val triggerHaptic = rememberHapticTrigger()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(isOn, role = Role.Switch) { triggerHaptic(40L); onChange(it) }
            .testTag(tag)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
        RowTexts(title, detail, Modifier.weight(1f).padding(horizontal = 13.dp))
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/** Two or three choices next to each other. */
@Composable
internal fun <T> Choice(options: List<Pair<T, String>>, selected: T, tag: String, onSelect: (T) -> Unit) {
    val triggerHaptic = rememberHapticTrigger()
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.onSurface.copy(alpha = .08f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) (if (isDark()) colors.primary else colors.surface) else Color.Transparent)
                    .selectable(isSelected, role = Role.RadioButton) { if (!isSelected) triggerHaptic(40L); onSelect(value) }
                    .testTag("${tag}_$index")
                    .heightIn(min = 44.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, fontSize = 15.sp, maxLines = 1, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant
                )
            }
        }
    }
}

/** A purple strip in which the fox says one thing. */
@Composable
internal fun FoxStrip(@DrawableRes pose: Int, title: String, detail: String? = null) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(FoxPurple).padding(horizontal = 18.dp, vertical = 14.dp)
        .semantics(mergeDescendants = true) { },
    verticalAlignment = Alignment.CenterVertically
) {
    Image(painterResource(pose), contentDescription = null, modifier = Modifier.width(72.dp))
    Column(Modifier.weight(1f).padding(start = 14.dp)) {
        Text(title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
        if (detail != null) Text(detail, fontSize = 15.sp, lineHeight = 20.sp, color = OnFox)
    }
}

/** A long bar that fills up. */
@Composable
internal fun FilledBar(fraction: Float, height: Int = 8, color: Color = FoxOrange) = Box(
    Modifier.fillMaxWidth().clip(CircleShape).background(color.copy(alpha = .2f)).heightIn(min = height.dp)
) { Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape).background(color).heightIn(min = height.dp)) }

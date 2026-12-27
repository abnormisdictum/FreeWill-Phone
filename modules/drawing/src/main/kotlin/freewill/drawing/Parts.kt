package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val ROUND = RoundedCornerShape(16.dp)

/** A round button with an [icon] that is [named] for screen readers. */
@Composable
internal fun RoundButton(icon: ImageVector, named: String, back: Color = Color.Transparent, front: Color = LocalPalette.current.ink, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(back).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = named }, contentAlignment = Alignment.Center) { Icon(icon, null, tint = front) }
}

/** The orange ring that leads to what the launcher may do. */
@Composable
internal fun LauncherRing(onClick: () -> Unit) {
    val orange = LocalPalette.current.launcher
    Box(Modifier.size(48.dp).clip(CircleShape).border(1.5.dp, orange, CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "What the launcher may do" }, contentAlignment = Alignment.Center) { Icon(Icons.wave, null, tint = orange) }
}

internal enum class Weight { MAIN, SOFT, LINE }

/** A button with words, and perhaps an [icon]. */
@Composable
internal fun WordButton(text: String, modifier: Modifier = Modifier, weight: Weight = Weight.MAIN, icon: ImageVector? = null, tall: Dp = 52.dp, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val (back, front) = when (weight) {
        Weight.MAIN -> colours.accent to colours.onAccent
        Weight.SOFT -> colours.tint to colours.ink
        Weight.LINE -> Color.Transparent to colours.ink
    }
    Row(
        modifier.heightIn(min = tall).clip(ROUND).background(back).then(if (weight == Weight.LINE) Modifier.border(1.5.dp, colours.soft, ROUND) else Modifier).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, Modifier.size(20.dp), tint = front) }
        Text(text, style = Type.button, color = front)
    }
}

/** One of several choices beside each other, of which one is [chosen]. */
@Composable
internal fun RowScope.Option(text: String, chosen: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val front = if (chosen) colours.onAccent else colours.ink
    Row(
        Modifier.weight(1f).heightIn(min = 48.dp).clip(ROUND).background(if (chosen) colours.accent else Color.Transparent).border(1.5.dp, colours.accent, ROUND).selectable(chosen, role = Role.RadioButton, onClick = onClick).padding(horizontal = 6.dp, vertical = 6.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, Modifier.size(20.dp), tint = front) }
        Text(text, style = Type.button, color = front)
    }
}

/** A small round-ended choice, as in the row above the list. */
@Composable
internal fun Chip(text: String, chosen: Boolean, onClick: () -> Unit) {
    val colours = LocalPalette.current
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (chosen) colours.accent else Color.Transparent).border(1.5.dp, if (chosen) colours.accent else colours.line, CircleShape).selectable(chosen, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.button, color = if (chosen) colours.onAccent else colours.ink, maxLines = 1) }
}

@Composable
internal fun ChipRow(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), content = content)

/** A row with a switch: [title], what it means, and whether it is [on]. */
@Composable
internal fun SwitchRow(title: String, about: String = "", on: Boolean, forLauncher: Boolean = false, note: String = "", line: Boolean = true, onChange: (Boolean) -> Unit) {
    val colours = LocalPalette.current
    val strong = if (forLauncher) colours.launcher else colours.accent
    Column {
        Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 60.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.strong, color = colours.ink)
                if (about.isNotEmpty()) Small(about)
                if (note.isNotEmpty()) Text(note, style = Type.heading, color = colours.launcher)
            }
            Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = strong, checkedThumbColor = if (forLauncher) colours.ground else colours.onAccent, uncheckedTrackColor = colours.card, uncheckedBorderColor = colours.soft, uncheckedThumbColor = colours.soft))
        }
        if (line) Line()
    }
}

/** A row that leads somewhere, or only tells something when it has no [onClick]. */
@Composable
internal fun TellRow(title: String, about: String = "", onClick: (() -> Unit)? = null, right: @Composable () -> Unit = { if (onClick != null) Icon(Icons.right, null, tint = LocalPalette.current.ink) }) {
    Column {
        Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 60.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.strong, color = LocalPalette.current.ink)
                if (about.isNotEmpty()) Small(about)
            }
            right()
        }
        Line()
    }
}

@Composable internal fun Line() = HorizontalDivider(color = LocalPalette.current.line)
@Composable internal fun Small(text: String) = Text(text, style = Type.small, color = LocalPalette.current.soft)
@Composable internal fun Heading(text: String) = Text(text, Modifier.semantics { heading() }, style = Type.heading, color = LocalPalette.current.soft)
@Composable internal fun Title(text: String, modifier: Modifier = Modifier, huge: Boolean = false) = if (huge) OneLine(text, Type.huge, LocalPalette.current.ink, modifier.semantics { heading() }) else Text(text, modifier.semantics { heading() }, style = Type.title, color = LocalPalette.current.ink)

/** Whether the person set the phone to large letters, so that some things need a line of their own. */
internal val largeLetters @Composable get() = LocalDensity.current.fontScale > 1.2f

/** Words that stay on one line: where large letters leave no room, they become smaller instead of breaking. */
@Composable
internal fun OneLine(text: String, style: TextStyle, colour: Color, modifier: Modifier = Modifier) = Text(text, modifier, style = style, color = colour, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = style.fontSize))

/** A part of a page under a small [heading]. */
@Composable
internal fun Part(heading: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(modifier, Arrangement.spacedBy(6.dp)) {
    Heading(heading)
    Column(content = content)
}

/** A line to write in, with its [label] above it. The text is kept outside, with the rest of the form, which the newer field can't do. */
@Suppress("DEPRECATION")
@Composable
internal fun Field(label: String, value: String, modifier: Modifier = Modifier, keyboard: KeyboardOptions = KeyboardOptions.Default, long: Boolean = false, hint: String = "", onChange: (String) -> Unit) {
    val colours = LocalPalette.current
    Column(modifier, Arrangement.spacedBy(4.dp)) {
        if (label.isNotEmpty()) Heading(label)
        BasicTextField(
            value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label.ifEmpty { hint } }, textStyle = Type.body.copy(color = colours.ink), keyboardOptions = keyboard, singleLine = !long, cursorBrush = SolidColor(colours.accent),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(ROUND).background(colours.card).border(1.5.dp, colours.line, ROUND).padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && hint.isNotEmpty()) Text(hint, style = Type.body, color = colours.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
    }
}

/** The way back, with the name of where it leads. */
@Composable
internal fun BackRow(to: String, onBack: () -> Unit) = Row(Modifier.offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
    RoundButton(Icons.back, "Back", onClick = onBack)
    Text(to, style = Type.button, color = LocalPalette.current.ink)
}

/** A page of its own that scrolls. With room for two columns, [second] stands beside [first]; else below it. */
@Composable
internal fun SubPage(title: String, back: String, onBack: () -> Unit, first: @Composable ColumnScope.() -> Unit, second: (@Composable ColumnScope.() -> Unit)? = null, mark: @Composable () -> Unit = {}) {
    val wide = second != null && LocalRoom.current != Room.NARROW
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = if (wide) 1080.dp else 680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp), Arrangement.spacedBy(16.dp)) {
            BackRow(back, onBack)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Title(title, Modifier.weight(1f)); mark() }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(20.dp), content = first)
                Column(Modifier.weight(1f), Arrangement.spacedBy(20.dp), content = second)
            } else Column(verticalArrangement = Arrangement.spacedBy(20.dp)) { first(); second?.invoke(this) }
        }
    }
}

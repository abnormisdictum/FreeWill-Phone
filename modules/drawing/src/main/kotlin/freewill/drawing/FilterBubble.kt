package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import freewill.contracts.Account
import freewill.contracts.Event
import freewill.contracts.Filter
import freewill.contracts.View

/** One thing to choose in a dropdown, and how many people it would leave. */
internal class Choice(val name: String, val count: Int, val filter: Filter)

/** The accounts to choose from. With a single one there is nothing to choose. */
private fun accountsIn(view: View): List<Account> = view.contacts?.accounts.orEmpty().filter { it.own && it.place !in view.choices.hidden }.let { if (it.size > 1) it else emptyList() }

private fun accountChoices(view: View): List<Choice> = accountsIn(view).map { Choice(it.label, view.counts.places[it.place] ?: 0, view.filter.copy(place = it.place)) }
private fun groupChoices(view: View): List<Choice> = view.contacts?.groups.orEmpty().map { Choice(it, view.counts.groups[it] ?: 0, view.filter.copy(group = it)) }

/** What the filter is set to: "Work and Climbing". */
internal fun wordsOf(filter: Filter, view: View): String = listOfNotNull(filter.place?.let { view.contacts?.account(it)?.label }, filter.group).joinToString(" and ")

internal fun people(count: Int) = if (count == 1) "1 person" else "$count people"

/** Opens the bubble with the filter. A number on it says how much is chosen. [line] is where the row of buttons lies on the screen. */
@Composable
internal fun FilterButton(view: View, line: Rect, on: (Event) -> Unit) {
    val (accounts, groups) = accountChoices(view) to groupChoices(view)
    if (accounts.isEmpty() && groups.isEmpty()) return
    val (colours, chosen) = LocalPalette.current to listOfNotNull(view.filter.place, view.filter.group).size
    var open by rememberSaveable { mutableStateOf(false) }
    var middle by remember { mutableStateOf(0f) }
    Box(Modifier.onGloballyPositioned { middle = onScreen(it).center.x }) {
        RoundButton(Icons.funnel, if (chosen == 0) "Filter" else "Filter, $chosen chosen", if (chosen > 0) colours.tint else if (open) colours.card else Color.Transparent) { open = true }
        if (chosen > 0) Box(Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(colours.accent).clearAndSetSemantics {}, Alignment.Center) {
            OneLine("$chosen", Type.heading.copy(lineHeight = 16.sp), colours.onAccent)
        }
    }
    if (open) Bubble(line, middle, { open = false }) {
        if (accounts.isNotEmpty()) Choosing("List or account", Choice("All lists and accounts", view.counts.anyPlace, view.filter.copy(place = null)), accounts, view.filter, on)
        if (groups.isNotEmpty()) Choosing("Group", Choice("All groups", view.counts.anyGroup, view.filter.copy(group = null)), groups, view.filter, on)
        FlowRow(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(people(view.shown.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Type.button, color = colours.ink)
            if (chosen > 0) WordButton("Show everyone", weight = Weight.SOFT, tall = 48.dp) { on(Event.Show(Filter())) }
        }
    }
}

/** A card under the row at [line] whose point stands under [middle]. Everything around it is darker, and closes it. */
@Composable
private fun Bubble(line: Rect, middle: Float, onClose: () -> Unit, content: @Composable () -> Unit) = Popup(WholeWindow, onClose, PopupProperties(focusable = true)) {
    val (colours, density) = LocalPalette.current to LocalDensity.current
    var origin by remember { mutableStateOf<Offset?>(null) } // where this window begins on the screen
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = onScreen(it).topLeft }.background(Color.Black.copy(alpha = .42f)).pointerInput(Unit) { detectTapGestures { onClose() } }) {
        val begin = origin ?: return@BoxWithConstraints
        with(density) {
            val width = min(line.width.toDp(), 372.dp)
            val (left, top) = (line.right - begin.x).toDp() - width to (line.bottom - begin.y).toDp() + 10.dp
            Box(Modifier.absoluteOffset(left, top).width(width).pointerInput(Unit) { detectTapGestures {} }) {
                Box(Modifier.absoluteOffset((middle - begin.x).toDp() - left - 8.dp, (-8).dp).size(16.dp).rotate(45f).background(colours.card))
                Column(Modifier.heightIn(max = this@BoxWithConstraints.maxHeight - top - 8.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colours.card).verticalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(14.dp)) { content() }
            }
        }
    }
}

/** Lets a popup begin where the window does, wherever it is opened from. */
private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

private fun onScreen(place: LayoutCoordinates) = Rect(place.positionOnScreen(), Size(place.size.width.toFloat(), place.size.height.toFloat()))

/** A dropdown for one side of the filter: [all], or one of [some]. What is chosen counts at once. */
@Composable
private fun Choosing(title: String, all: Choice, some: List<Choice>, now: Filter, on: (Event) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val colours = LocalPalette.current
    val chosen = some.find { it.filter == now } ?: all
    var open by rememberSaveable { mutableStateOf(false) }
    Text(title, style = Type.heading, color = colours.soft)
    BoxWithConstraints {
        val shape = RoundedCornerShape(18.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(colours.ground).border(1.5.dp, colours.line, shape).clickable(role = Role.DropdownList) { open = true }
                .semantics { contentDescription = title }.padding(start = 16.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) {
            Text(chosen.name, Modifier.weight(1f), style = Type.strong, color = colours.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.down, null, tint = colours.ink)
        }
        DropdownMenu(open, { open = false }, Modifier.width(maxWidth), shape = RoundedCornerShape(22.dp), containerColor = colours.tint) {
            (listOf(all) + some).forEach { choice ->
                DropdownMenuItem(
                    { Text(choice.name, style = Type.button, color = colours.ink) }, { open = false; on(Event.Show(choice.filter)) }, Modifier.alpha(if (choice.count == 0) .55f else 1f),
                    leadingIcon = { Box(Modifier.size(22.dp)) { if (choice === chosen) Icon(Icons.check, "Chosen", tint = colours.accent) } },
                    trailingIcon = { Text("${choice.count}", style = Type.body.copy(fontSize = 15.sp), color = colours.ink) },
                )
            }
        }
    }
}

/** Says what the filter is set to while it is on, and takes it off. */
@Composable
internal fun FilterLine(view: View, on: (Event) -> Unit) {
    if (view.filter == Filter()) return
    val colours = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        val words = buildAnnotatedString {
            append(wordsOf(view.filter, view))
            withStyle(Type.body.toSpanStyle().copy(color = colours.soft, fontSize = 15.sp)) { append(", ${people(view.shown.size)}") }
        }
        Text(words, Modifier.weight(1f), style = Type.button, color = colours.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.heightIn(min = 48.dp).clip(ROUND).clickable(role = Role.Button) { on(Event.Show(Filter())) }.padding(horizontal = 8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Icon(Icons.close, null, Modifier.size(18.dp), tint = colours.accent)
            Text("Everyone", style = Type.button, color = colours.accent, maxLines = 1)
        }
    }
}

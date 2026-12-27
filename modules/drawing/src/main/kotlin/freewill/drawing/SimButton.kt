package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import freewill.contracts.Sim
import freewill.contracts.View

/** The SIMs in the order in which taps go through them; null is to be asked, where Android is set to that. */
internal fun turns(view: View): List<Sim?> = if (view.usualSim == null) listOf(null) + view.sims else view.sims

/** The SIM for this call. A tap goes to the next one; a long press shows them all. It is filled while it isn't the usual one. */
@Composable
internal fun SimButton(view: View, chosen: Sim?, onChoose: (Sim?) -> Unit, onSettings: () -> Unit) = Box {
    val colours = LocalPalette.current
    val now = chosen ?: view.usualSim
    val choose = { sim: Sim? -> onChoose(sim.takeIf { it != view.usualSim }) }
    var open by remember { mutableStateOf(false) }
    val (back, front) = if (chosen != null) colours.accent to colours.onAccent else colours.tint to colours.ink
    val turns = turns(view)
    Column(
        Modifier.width(92.dp).heightIn(min = 58.dp).clip(RoundedCornerShape(20.dp)).background(back)
            .combinedClickable(role = Role.Button, onClickLabel = "Take the next SIM", onLongClickLabel = "Show the SIMs", onLongClick = { open = true }) { choose(turns[(turns.indexOf(now) + 1) % turns.size]) }
            .clearAndSetSemantics { contentDescription = if (now == null) "Asks which SIM at each call" else "Calls with ${now.name}" }.padding(horizontal = 6.dp, vertical = 5.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { SimCard(view, now, 24.dp, front); Icon(Icons.swap, null, Modifier.size(16.dp), tint = front) }
        Text(now?.name ?: "Ask", style = Type.heading.copy(lineHeight = 17.sp), color = front, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (open) SimMenu(view, now, { open = false }, choose, onSettings)
}

/** A SIM card with its number on it, or a question mark. */
@Composable
private fun SimCard(view: View, sim: Sim?, size: Dp, colour: Color) = Box(Modifier.size(size), contentAlignment = Alignment.Center) {
    Icon(Icons.sim, null, Modifier.size(size), tint = colour)
    Text(if (sim == null) "?" else "${view.sims.indexOf(sim) + 1}", Modifier.padding(top = 2.dp), style = Type.heading.copy(fontSize = (size.value * .46f).sp, lineHeight = (size.value * .5f).sp), color = colour)
}

/** All SIMs, which of them is Android's own choice, and the way to change that. */
@Composable
private fun SimMenu(view: View, now: Sim?, onClose: () -> Unit, onChoose: (Sim?) -> Unit, onSettings: () -> Unit) = Popup(AboveEnd, onClose, PopupProperties(focusable = true)) {
    val colours = LocalPalette.current
    Column(Modifier.padding(8.dp).widthIn(max = 372.dp).shadow(8.dp, RoundedCornerShape(26.dp)).background(colours.card).verticalScroll(rememberScrollState()).padding(8.dp), Arrangement.spacedBy(2.dp)) {
        turns(view).forEach { sim ->
            MenuRow(sim?.name ?: "Ask every time", if (sim == view.usualSim) "Set in Android’s settings" else "For this call", sim == now, { SimCard(view, sim, 28.dp, colours.ink) }, { if (sim == now) Icon(Icons.check, "Chosen", tint = colours.accent) }) { onChoose(sim); onClose() }
        }
        if (view.canSetSim) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { Line() }
            MenuRow("Change the default", "Opens the page in Android’s settings", false, { Icon(Icons.gear, null, Modifier.size(28.dp), tint = colours.ink) }, { Icon(Icons.right, null, tint = colours.ink) }) { onSettings(); onClose() }
        }
    }
}

@Composable
private fun MenuRow(title: String, about: String, chosen: Boolean, left: @Composable () -> Unit, right: @Composable () -> Unit, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(18.dp)).background(if (chosen) LocalPalette.current.tint else Color.Transparent).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    left()
    Column(Modifier.weight(1f)) {
        Text(title, style = Type.strong, color = LocalPalette.current.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Small(about)
    }
    right()
}

/** Puts a menu above what it belongs to, with their right sides in line. */
private object AboveEnd : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset((anchorBounds.right - popupContentSize.width).coerceAtLeast(0), (anchorBounds.top - popupContentSize.height).coerceAtLeast(0))
}

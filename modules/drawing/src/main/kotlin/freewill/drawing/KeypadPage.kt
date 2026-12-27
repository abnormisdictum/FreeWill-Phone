package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import freewill.contracts.Call
import freewill.contracts.Event
import freewill.contracts.How
import freewill.contracts.KEYS
import freewill.contracts.PhoneEvent
import freewill.contracts.Sim
import freewill.contracts.View

/** The keypad, with whom the number fits above it. */
@Composable
internal fun KeypadPage(view: View, drafts: Drafts, on: (Event) -> Unit) {
    var typed by drafts.typed
    var chosen by remember { mutableStateOf<Sim?>(null) }
    val type = { new: String -> typed = new; on(PhoneEvent.Type(new)) }
    val found: @Composable () -> Unit = { if (typed.isNotEmpty()) Found(typed, view, on) else if (!view.isPhoneApp) BecomePhoneApp(view, on) }
    val keys: @Composable (Modifier) -> Unit = { modifier -> Keys(modifier, { if (view.isPhoneApp && it == '1' && typed.isEmpty()) on(PhoneEvent.CallVoicemail(chosen)) else type(typed + if (it == '0') '+' else it) }) { type(typed + it) } }
    val below: @Composable () -> Unit = {
        if (view.sims.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { view.sims.forEach { sim -> Option(sim.name, chosen == sim) { chosen = sim.takeIf { chosen != sim } } } }
        // With nothing typed, the last number that was called comes back, as on every phone.
        WordButton("Call", Modifier.fillMaxWidth(), icon = Icons.phone, tall = 64.dp) { if (typed.isEmpty()) type(view.past.firstOrNull { it.how == How.WENT }?.number.orEmpty()) else { on(PhoneEvent.Dial(typed, chosen)); type("") } }
    }
    if (LocalRoom.current == Room.LOW) Row(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(1.1f).fillMaxHeight(), Arrangement.spacedBy(8.dp)) {
            Typed(typed, type)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { found() }
            below()
        }
        keys(Modifier.weight(1f).fillMaxHeight())
    } else BoxWithConstraints { val tall = (maxHeight - REST).coerceIn(200.dp, 300.dp); Column(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 480.dp), Arrangement.spacedBy(8.dp)) {
            Typed(typed, type)
            Column(Modifier.verticalScroll(rememberScrollState())) { found() }
        }
        Column(Modifier.widthIn(max = 480.dp), Arrangement.spacedBy(10.dp)) {
            keys(Modifier.height(tall))
            below()
        }
    } }
}

/** What the number, one person whom it fits, and the buttons need beside the keys. */
private val REST = 270.dp

/** What was typed, as large as it fits, and a way to take the last key back. */
@Composable
private fun Typed(typed: String, type: (String) -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { OneLine(typed, Type.huge, LocalPalette.current.ink, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    if (typed.isNotEmpty()) Box(Modifier.size(48.dp).clip(CircleShape).combinedClickable(role = Role.Button, onLongClickLabel = "Clear", onLongClick = { type("") }) { type(typed.dropLast(1)) }.semantics { contentDescription = "Take the last key back" }, contentAlignment = Alignment.Center) { Icon(Icons.erase, null, tint = LocalPalette.current.ink) }
}

/** The people whom the number fits, or a way to keep it. */
@Composable
private fun Found(typed: String, view: View, on: (Event) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val colours = LocalPalette.current
    view.dialled.take(8).forEach { (person, number) ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colours.card).clickable(onClickLabel = "Call") { on(PhoneEvent.Dial(number.value)) }.padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (view.choices.photos) Portrait(person, 46.dp, view.choices.shapeOf(person))
            Column(Modifier.weight(1f)) {
                Text(person.name, style = Type.strong, color = colours.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${called(number)} ${number.value}", style = Type.small, color = colours.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.phone, null, tint = colours.accent)
        }
    }
    if (view.dialled.isEmpty() && typed.length > 2) WordButton("Add to contacts", Modifier.fillMaxWidth(), Weight.LINE, Icons.plus, 48.dp) { on(PhoneEvent.KeepNumber(typed)) }
}

/** The twelve keys over the room there is. [onHold] is for the two that mean something else when held: 1 and 0. */
@Composable
internal fun Keys(modifier: Modifier, onHold: ((Char) -> Unit)? = null, onKey: (Char) -> Unit) = BoxWithConstraints(modifier) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val colours = LocalPalette.current
    val roomy = this@BoxWithConstraints.maxHeight / LocalDensity.current.fontScale > 190.dp // else the letters are left out
    val touch = LocalHapticFeedback.current
    KEYS.entries.chunked(3).forEach { three ->
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            three.forEach { (key, letters) ->
                val hold = onHold?.takeIf { key == '0' || key == '1' }?.let { { it(key) } }
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(colours.card)
                        .combinedClickable(role = Role.Button, onLongClickLabel = if (key == '0') "Plus" else "Voicemail", onLongClick = hold) { touch.performHapticFeedback(HapticFeedbackType.KeyboardTap); onKey(key) }
                        .semantics(mergeDescendants = true) { contentDescription = named(key) },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Text("$key", Modifier.clearAndSetSemantics {}, style = Type.title.copy(fontSize = 28.sp, lineHeight = 30.sp), color = colours.ink)
                    if (roomy && letters.isNotEmpty()) Text(letters, Modifier.clearAndSetSemantics {}, style = Type.tiny.copy(lineHeight = 14.sp), color = colours.soft)
                }
            }
        }
    }
} }

private fun named(key: Char) = when (key) { '*' -> "Star"; '#' -> "Hash"; else -> "$key" }

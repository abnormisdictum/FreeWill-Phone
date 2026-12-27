package freewill.drawing

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import freewill.contracts.Act
import freewill.contracts.Call
import freewill.contracts.nameOf
import freewill.contracts.Event
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.PhoneEvent
import freewill.contracts.Route
import freewill.contracts.Stage
import freewill.contracts.Theme
import freewill.contracts.View
import freewill.contracts.same
import kotlinx.coroutines.delay

/** The calls that there are now, over the whole screen: whoever rings, or whom the person talks to. */
@Composable
fun CallScreen(view: View, photos: (String, Int) -> Bitmap?, act: (Act) -> Unit, on: (Event) -> Unit, onAddCall: () -> Unit) {
    val call = view.calls.first ?: return
    // Whoever rings is shown on dark, so that it is told apart at a glance and doesn't dazzle at night.
    val choices = if (call.stage == Stage.RINGING && view.choices.theme !in setOf(Theme.BLACK, Theme.CONTRAST)) view.choices.copy(theme = Theme.DARK) else view.choices
    Themed(view.copy(choices = choices), photos) {
        when (call.stage) {
            Stage.RINGING -> Ringing(call, view, act, on)
            Stage.WHICH_SIM -> WhichSim(call, view, act)
            else -> Talking(call, view, act, onAddCall)
        }
    }
}

@Composable
private fun Ringing(call: Call, view: View, act: (Act) -> Unit, on: (Event) -> Unit) {
    val person = view.contacts?.who(call.number)
    if (LocalRoom.current == Room.LOW) Row(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(24.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { Caller(call, person, view) }
        Column(Modifier.weight(.8f).fillMaxHeight(), Arrangement.spacedBy(12.dp)) {
            Answer(Modifier.weight(1.3f).fillMaxWidth()) { act(Act.Answer(call.id)) }
            Decline(Modifier.weight(1f).fillMaxWidth()) { act(Act.Decline(call.id)) }
            Replies(call, act, on)
        }
    } else Column(Modifier.fillMaxSize()) {
        if (person != null && person.photo.isNotEmpty()) Box(Modifier.weight(if (largeLetters) .6f else 1.1f).fillMaxWidth().clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))) { Face(person.photo, person.name, 480.dp) }
        Column(Modifier.weight(1f).navigationBarsPadding().statusBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp), Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.Center) { Caller(call, person, view) }
            Replies(call, act, on)
            Row(Modifier.height(88.dp), Arrangement.spacedBy(12.dp)) {
                Decline(Modifier.weight(1f).fillMaxHeight()) { act(Act.Decline(call.id)) }
                Answer(Modifier.weight(1.4f).fillMaxHeight()) { act(Act.Answer(call.id)) }
            }
        }
    }
}

/** Who calls, what they are to the person, and how often they tried today. */
@Composable
private fun Caller(call: Call, person: Person?, view: View) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val colours = LocalPalette.current
    Text(nameOf(call, view.contacts), Modifier.semantics { heading() }, style = Type.huge, color = colours.ink)
    if (person != null && person.relation.isNotEmpty()) Text("Your ${person.relation.lowercase()}", style = Type.strong, color = colours.ink)
    Text(about(call, person), style = Type.body, color = colours.soft)
    view.calls.second?.let { Text("Answering puts ${nameOf(it, view.contacts)} on hold.", style = Type.small, color = colours.soft) }
}

/** "Mobile 555 0162, on Personal SIM". */
private fun about(call: Call, person: Person?): String {
    val label = person?.numbers?.find { same(Kind.NUMBER, it.value, call.number) }?.label.orEmpty()
    val number = if (person == null && call.name.isEmpty()) "" else call.number // it stands there as the name already
    return listOf("$label $number".trim(), if (call.sim.isEmpty()) "" else "on ${call.sim}").filter(String::isNotEmpty).joinToString().replaceFirstChar(Char::uppercase)
}

@Composable
private fun Answer(modifier: Modifier, onClick: () -> Unit) = CallButton("Answer", LocalPalette.current.accent, LocalPalette.current.onAccent, modifier, Icons.phone, onClick)

@Composable
private fun Decline(modifier: Modifier, onClick: () -> Unit) = CallButton("Decline", Color.White, RED, modifier, null, onClick)

@Composable
private fun CallButton(text: String, back: Color, front: Color, modifier: Modifier, icon: ImageVector?, onClick: () -> Unit) = Row(modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(28.dp)).background(back).clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
    icon?.let { Icon(it, null, tint = front) }
    Text(text, style = Type.strong.copy(fontSize = 21.sp), color = front)
}

/** Declines with a text, which the phone itself sends. */
@Composable
private fun Replies(call: Call, act: (Act) -> Unit, on: (Event) -> Unit) = ChipRow {
    if (call.canText) listOf("Can’t talk", "Call you soon").forEach { words -> Chip(words, false) { act(Act.Decline(call.id, words)) } }
    if (call.number.isNotEmpty()) Chip("Write…", false) { act(Act.Decline(call.id)); on(PhoneEvent.Write(call.number)) }
}

@Composable
private fun WhichSim(call: Call, view: View, act: (Act) -> Unit) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp)) {
    Title("Call ${nameOf(call, view.contacts)} with")
    view.calls.sims.forEach { sim -> WordButton(sim.name, Modifier.fillMaxWidth(), Weight.SOFT, tall = 64.dp) { act(Act.With(call.id, sim)) } }
    WordButton("Cancel", Modifier.fillMaxWidth(), Weight.LINE) { act(Act.HangUp(call.id)) }
}

@Composable
private fun Talking(call: Call, view: View, act: (Act) -> Unit, onAddCall: () -> Unit) {
    var keys by remember(call.id) { mutableStateOf(false) }
    var pressed by remember(call.id) { mutableStateOf("") }
    val buttons: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, Arrangement.spacedBy(10.dp)) {
            if (keys) Keys(Modifier.weight(1f, fill = false).heightIn(max = 320.dp)) { pressed += it; act(Act.Tone(call.id, it)) } else Controls(call, view, act, { keys = true }, onAddCall)
            Row(Modifier.height(72.dp), Arrangement.spacedBy(10.dp)) {
                if (keys) CallButton("Back", LocalPalette.current.card, LocalPalette.current.ink, Modifier.weight(1f).fillMaxHeight(), null) { keys = false }
                CallButton("Hang up", RED, Color.White, Modifier.weight(1.6f).fillMaxHeight(), null) { act(Act.HangUp(call.id)) }
            }
        }
    }
    val low = LocalRoom.current == Room.LOW
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        view.calls.second?.let { Waiting(it, view, act) }
        if (low) Row(Modifier.weight(1f), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Other(call, view, pressed, 88.dp) }
            buttons(Modifier.weight(1.1f))
        } else {
            Column(Modifier.weight(1f).widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())) { Other(call, view, pressed, if (keys || largeLetters) 56.dp else 150.dp) }
            buttons(Modifier.widthIn(max = 520.dp))
        }
    }
}

/** Whom the person talks to, and for how long. */
@Composable
private fun Other(call: Call, view: View, pressed: String, size: Dp) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val colours = LocalPalette.current
    val person = view.contacts?.who(call.number)
    if (call.sim.isNotEmpty()) Small(call.sim)
    Box(Modifier.size(size).clip(outline(person?.let(view.choices::shapeOf) ?: view.choices.shape))) { Face(person?.photo.orEmpty(), nameOf(call, view.contacts), size) }
    Text(nameOf(call, view.contacts), Modifier.semantics { heading() }, style = Type.title, color = colours.ink)
    about(call.copy(sim = ""), person).let { if (it.isNotEmpty()) Text(it, style = Type.body, color = colours.soft) }
    OneLine(pressed.ifEmpty { stateOf(call) }, Type.huge, colours.accent)
}

/** The time they have talked, each second anew, or what the call waits for. */
@Composable
private fun stateOf(call: Call): String {
    val now by produceState(System.currentTimeMillis(), call.id) { while (true) { value = System.currentTimeMillis(); delay(1000 - value % 1000) } }
    return when (call.stage) {
        Stage.CALLING -> "Calling…"
        Stage.HELD -> "On hold"
        Stage.ENDED -> "Ended"
        else -> if (call.since == 0L) "" else clock((now - call.since) / 1000)
    }
}

/** "4:12", or "1:04:12" after an hour. */
internal fun clock(seconds: Long): String = seconds.coerceAtLeast(0).let { if (it < 3600) "%d:%02d".format(it / 60, it % 60) else "%d:%02d:%02d".format(it / 3600, it / 60 % 60, it % 60) }

/** The other call that waits, with a way to change over or to make one of both. */
@Composable
private fun Waiting(call: Call, view: View, act: (Act) -> Unit) = Row(Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LocalPalette.current.card).padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(nameOf(call, view.contacts), style = Type.strong, color = LocalPalette.current.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Small(if (call.stage == Stage.HELD) "On hold" else "Also in a call")
    }
    if (call.stage == Stage.HELD) WordButton("Swap", weight = Weight.SOFT, tall = 48.dp) { act(Act.Hold(call.id, false)) }
    if (view.calls.first?.canJoin == true) WordButton("Join", weight = Weight.SOFT, tall = 48.dp) { act(Act.Join(view.calls.first!!.id)) }
}

@Composable
private fun Controls(call: Call, view: View, act: (Act) -> Unit, onKeys: () -> Unit, onAddCall: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val calls = view.calls
    val quiet = calls.routes.firstOrNull { it != Route.SPEAKER && it != Route.EAR } // a headset, with or without a wire
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Control("Mute", Icons.mute, calls.muted) { act(Act.Mute(!calls.muted)) }
        Control("Keypad", Icons.keypad, null, onClick = onKeys)
        Control("Speaker", Icons.speaker, calls.route == Route.SPEAKER) { act(Act.Through(if (calls.route == Route.SPEAKER) quiet ?: Route.EAR else Route.SPEAKER)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Control("Hold", Icons.pause, call.stage == Stage.HELD, call.canHold || call.stage == Stage.HELD) { act(Act.Hold(call.id, call.stage != Stage.HELD)) }
        Control("Add call", Icons.join, null, onClick = onAddCall)
        Control("Headset", Icons.headset, calls.route == quiet, quiet != null) { act(Act.Through(if (calls.route == quiet) Route.EAR else quiet!!)) }
    }
}

/** One thing to do in the call. [state] says whether it is on, or is null when it is no switch. */
@Composable
private fun RowScope.Control(name: String, icon: ImageVector, state: Boolean?, able: Boolean = true, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val front = if (state == true) colours.onAccent else if (able) colours.ink else colours.soft.copy(alpha = .5f)
    Column(
        Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(26.dp)).background(if (state == true) colours.accent else colours.card)
            .then(if (state == null) Modifier.clickable(able, role = Role.Button, onClick = onClick) else Modifier.toggleable(state, able, Role.Switch) { onClick() }),
        Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = front)
        OneLine(name, Type.heading, front)
    }
}

/** The colour of ending a call, the same in every theme. White on it, and it on white, are easy to read. */
private val RED = Color(0xFF8F1D1D)

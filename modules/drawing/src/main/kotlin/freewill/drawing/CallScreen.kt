package freewill.drawing

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import freewill.contracts.Act
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Event
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.PhoneEvent
import freewill.contracts.Route
import freewill.contracts.Stage
import freewill.contracts.Theme
import freewill.contracts.View
import freewill.contracts.nameOf
import freewill.contracts.same
import kotlinx.coroutines.delay

/** The calls that there are now, over the whole screen: whoever rings, or whom the person talks to. */
@Composable
fun CallScreen(view: View, photos: (String, Int) -> Bitmap?, act: (Act) -> Unit, on: (Event) -> Unit, onAddCall: () -> Unit) {
    val call = view.calls.first ?: return
    if (call.stage == Stage.WHICH_SIM) return Themed(view, photos) { WhichSim(call, view, act) }
    Themed(view.copy(choices = view.choices.copy(theme = Theme.DARK)), photos) { InCall(call, view, act, on, onAddCall) }
}

/** One picture for as long as the call lasts, so that nothing jumps when it is answered. Only what lies on it changes. */
@Composable
private fun InCall(call: Call, view: View, act: (Act) -> Unit, on: (Event) -> Unit, onAddCall: () -> Unit) {
    val name = nameOf(call, view.contacts)
    val person = view.contacts?.who(call.number)?.takeUnless { call.together }
    val look = callLook(person?.photo.orEmpty(), name)
    var keys by remember(call.id) { mutableStateOf(false) }
    CompositionLocalProvider(LocalPalette provides LocalPalette.current.on(look)) {
        Pictured(look, name, { Above(call, view, keys, act) }) {
            if (call.stage == Stage.RINGING) Ringing(call, person, view, act, on)
            else if (keys) InKeys(call, name, act) { keys = false }
            else Talking(call, person, name, view.calls, act, { keys = true }, onAddCall)
        }
    }
}

/** How large things are in each kind of window. */
private class Sizes(val name: Int, val ringing: Int, val clock: Int, val round: Dp, val bar: Dp, val gap: Dp)

private val sizes @Composable get() = when (LocalRoom.current) {
    Room.NARROW -> Sizes(50, 58, 40, 62.dp, 68.dp, 22.dp)
    Room.LOW -> Sizes(42, 42, 40, 58.dp, 60.dp, 16.dp)
    else -> Sizes(72, 72, 64, 70.dp, 76.dp, 32.dp)
}

/** The picture with [above] on it and [content] beside or below it. The picture gets the room that is left, and never more than its share. */
@Composable
private fun Pictured(look: CallLook, name: String, above: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val room = LocalRoom.current
    val sideways = room == Room.LOW || room == Room.WIDE
    val gap = Arrangement.spacedBy(sizes.gap, Alignment.CenterVertically)
    if (sideways) Box(Modifier.fillMaxSize().callGround(look, true)) {
        val share = if (largeLetters) .36f else if (room == Room.LOW) .47f else .55f
        CallPicture(look, name, true, Modifier.fillMaxHeight().fillMaxWidth(share))
        Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(1.03f - share).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)).padding(end = if (room == Room.LOW) 36.dp else 64.dp, top = 16.dp, bottom = 16.dp), gap) { above(); content() }
    } else Layout({
        CallPicture(look, name, false)
        Box(Modifier.safeDrawingPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp)) { above() }
        Column(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 560.dp).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp), gap, content = content)
    }, Modifier.fillMaxSize().callGround(look, false)) { (picture, top, bottom), room ->
        val (width, height) = room.maxWidth to room.maxHeight
        val high = top.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height))
        val low = bottom.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = (height - high.height).coerceAtLeast(0)))
        val back = picture.measure(Constraints.fixed(width, minOf(height * 61 / 100, height - low.height)))
        layout(width, height) { back.place(0, 0); high.place(0, 0); low.place(0, height - low.height) }
    }
}

/** On the picture: the other call, the SIM, and the time while the keys take the place where it stands otherwise. */
@Composable
private fun Above(call: Call, view: View, keys: Boolean, act: (Act) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
    view.calls.second?.let { if (call.stage != Stage.RINGING) Waiting(it, view, act) }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val crowded = view.calls.second != null && (largeLetters || LocalRoom.current == Room.LOW)
        if (call.sim.isNotEmpty() && !crowded) Row(Modifier.clip(CircleShape).background(VEIL).padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icon(Icons.sim, null, Modifier.size(20.dp), tint = Color.White)
            Text(call.sim, style = Type.heading, color = Color.White, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        if (keys && call.stage != Stage.RINGING) Text(stateOf(call), Modifier.clip(CircleShape).background(VEIL).padding(horizontal = 16.dp, vertical = 6.dp), style = Type.title.copy(fontSize = 26.sp, lineHeight = 32.sp), color = Color.White)
    }
}

@Composable
private fun ColumnScope.Ringing(call: Call, person: Person?, view: View, act: (Act) -> Unit, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
        Text("Calling you", style = Type.strong, color = colours.soft)
        Name(nameOf(call, view.contacts), sizes.ringing)
        val who = if (person != null && person.relation.isNotEmpty()) "Your ${person.relation.lowercase()}" else about(call, person)
        if (who.isNotEmpty()) Text(who, style = Type.body, color = colours.soft)
        view.calls.second?.let { Text("Answering puts ${nameOf(it, view.contacts)} on hold.", style = Type.small, color = colours.soft) }
    }
    Replies(call, act, on)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val bar = Modifier.weight(1f).height(if (LocalRoom.current == Room.LOW) 64.dp else 76.dp)
        Bar("Decline", Icons.hangUp, RED, Color.White, bar) { act(Act.Decline(call.id)) }
        Bar("Answer", Icons.phone, GREEN, Color(0xFF07251B), bar) { act(Act.Answer(call.id)) }
    }
}

@Composable
private fun Name(name: String, usual: Int) {
    val size = if (largeLetters) (usual * .7f).sp else usual.sp // large enough already
    Text(name, Modifier.semantics { heading() }, color = Color.White, style = Type.huge.copy(fontSize = size, lineHeight = 1.04.em), maxLines = 2, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = size))
}

/** "Mobile 555 0162". */
private fun about(call: Call, person: Person?): String {
    val label = person?.numbers?.find { same(Kind.NUMBER, it.value, call.number) }?.label.orEmpty()
    val number = if (person == null && call.name.isEmpty()) "" else call.number // it stands there as the name already
    return "$label $number".trim().replaceFirstChar(Char::uppercase)
}

/** A wide button, for what a call can't do without. */
@Composable
private fun Bar(text: String, icon: ImageVector?, back: Color, front: Color, modifier: Modifier, size: Int = 20, onClick: () -> Unit) = Row(modifier.clip(CircleShape).background(back).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
    icon?.let { Icon(it, null, tint = front) }
    OneLine(text, Type.strong.copy(fontSize = size.sp), front)
}

@Composable
private fun HangUp(call: Call, act: (Act) -> Unit, modifier: Modifier) = Bar("Hang up", Icons.hangUp, RED, Color.White, modifier.height(sizes.bar)) { act(Act.HangUp(call.id)) }

/** Declines with a text, which the phone itself sends. The words share the width, or can be pushed aside where they need more. */
@Composable
private fun Replies(call: Call, act: (Act) -> Unit, on: (Event) -> Unit) {
    val share: RowScope.() -> Modifier = if (largeLetters) ({ Modifier }) else ({ Modifier.weight(1f) })
    if (call.number.isNotEmpty()) Row(if (largeLetters) Modifier.horizontalScroll(rememberScrollState()) else Modifier, Arrangement.spacedBy(8.dp)) {
        if (call.canText) listOf("Can’t talk", "Call you soon").forEach { words -> Reply(words, share()) { act(Act.Decline(call.id, words)) } }
        Reply("Write…", share()) { act(Act.Decline(call.id)); on(PhoneEvent.Write(call.number)) }
    }
}

@Composable
private fun Reply(words: String, modifier: Modifier, onClick: () -> Unit) = Box(modifier.heightIn(min = 48.dp).clip(CircleShape).background(LocalPalette.current.card).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp), Alignment.Center) {
    Text(words, style = Type.heading.copy(fontSize = 15.sp), color = LocalPalette.current.ink, maxLines = 1)
}

@Composable
private fun WhichSim(call: Call, view: View, act: (Act) -> Unit) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp)) {
    Title("Call ${nameOf(call, view.contacts)} with")
    view.calls.sims.forEach { sim -> WordButton(sim.name, Modifier.fillMaxWidth(), Weight.SOFT, tall = 64.dp) { act(Act.With(call.id, sim)) } }
    WordButton("Cancel", Modifier.fillMaxWidth(), Weight.LINE) { act(Act.HangUp(call.id)) }
}

@Composable
private fun ColumnScope.Talking(call: Call, person: Person?, name: String, calls: Calls, act: (Act) -> Unit, onKeys: () -> Unit, onAddCall: () -> Unit) {
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
        Name(name, sizes.name)
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
            Text(about(call, person), Modifier.padding(end = 12.dp), style = Type.body, color = LocalPalette.current.soft)
            Text(stateOf(call), style = Type.title.copy(fontSize = sizes.clock.sp, lineHeight = 1.em), color = Color.White, maxLines = 1)
        }
    }
    Controls(call, calls, act, onKeys, onAddCall)
    HangUp(call, act, Modifier.fillMaxWidth())
}

/** The keys in a call, for a machine at the other end. */
@Composable
private fun ColumnScope.InKeys(call: Call, name: String, act: (Act) -> Unit, onHide: () -> Unit) {
    var pressed by remember(call.id) { mutableStateOf("") }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        OneLine(name, Type.title, Color.White, Modifier.weight(1f).semantics { heading() })
        if (pressed.isNotEmpty()) Text("Pressed: ${pressed.takeLast(8)}", style = Type.strong, color = LocalPalette.current.soft, maxLines = 1)
    }
    Keys(Modifier.weight(1f, fill = false).heightIn(max = 256.dp)) { pressed += it; act(Act.Tone(call.id, it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Bar("Hide keys", null, LocalPalette.current.card, Color.White, Modifier.weight(1f).height(sizes.bar), onClick = onHide)
        HangUp(call, act, Modifier.weight(1.3f))
    }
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
private fun Waiting(call: Call, view: View, act: (Act) -> Unit) = Row(Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(34.dp)).background(VEIL).padding(8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    val (name, person) = nameOf(call, view.contacts) to view.contacts?.who(call.number)
    if (!largeLetters) Box(Modifier.size(52.dp).clip(CircleShape)) { Face(person?.photo.orEmpty(), name, 52.dp) }
    Column(Modifier.weight(1f).padding(start = if (largeLetters) 12.dp else 0.dp)) {
        Text(name, style = Type.strong, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!largeLetters) Small(if (call.stage == Stage.HELD) "On hold" else "Also in a call")
    }
    if (call.stage == Stage.HELD) Bar("Swap", null, Color.White, LocalPalette.current.onAccent, Modifier.height(52.dp), 16) { act(Act.Hold(call.id, false)) }
    view.calls.first?.takeIf { it.canJoin }?.let { first -> Bar("Join", null, LocalPalette.current.card, Color.White, Modifier.height(52.dp), 16) { act(Act.Join(first.id)) } }
}

@Composable
private fun Controls(call: Call, calls: Calls, act: (Act) -> Unit, onKeys: () -> Unit, onAddCall: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
    val held = call.stage == Stage.HELD
    Control("Mute", Icons.mute, calls.muted) { act(Act.Mute(!calls.muted)) }
    Control("Keypad", Icons.keypad, null, onClick = onKeys)
    if (calls.routes.any { it != Route.SPEAKER && it != Route.EAR }) Sound(calls, act)
    else Control("Speaker", Icons.speaker, calls.route == Route.SPEAKER) { act(Act.Through(if (calls.route == Route.SPEAKER) Route.EAR else Route.SPEAKER)) }
    Control("Hold", Icons.pause, held, call.canHold || held) { act(Act.Hold(call.id, !held)) }
    Control("Add call", Icons.join, null, onClick = onAddCall)
}

/** With a headset there are more than two ways to listen, so they are chosen from a list. */
@Composable
private fun RowScope.Sound(calls: Calls, act: (Act) -> Unit) = Box(Modifier.weight(1f)) {
    var open by remember { mutableStateOf(false) }
    Row { Control("Sound", iconOf(calls.route), null) { open = true } }
    DropdownMenu(open, { open = false }) {
        calls.routes.forEach { route ->
            DropdownMenuItem({ Text(wordsOf(route), style = Type.body) }, { open = false; act(Act.Through(route)) }, leadingIcon = { Icon(iconOf(route), null) }, trailingIcon = { if (route == calls.route) Icon(Icons.check, "Chosen") })
        }
    }
}

private fun iconOf(route: Route) = when (route) {
    Route.EAR -> Icons.phone
    Route.SPEAKER -> Icons.speaker
    Route.HEADSET, Route.BLUETOOTH -> Icons.headset
}

private fun wordsOf(route: Route) = when (route) {
    Route.EAR -> "At your ear"
    Route.SPEAKER -> "Speaker"
    Route.HEADSET -> "Headset"
    Route.BLUETOOTH -> "Bluetooth"
}

/** One thing to do in the call. [state] says whether it is on, or is null when it is no switch. One that is on is white. */
@Composable
private fun RowScope.Control(name: String, icon: ImageVector, state: Boolean?, able: Boolean = true, onClick: () -> Unit) {
    val colours = LocalPalette.current
    Column(
        Modifier.weight(1f).alpha(if (able) 1f else .5f).then(if (state == null) Modifier.clickable(able, role = Role.Button, onClick = onClick) else Modifier.toggleable(state, able, Role.Switch) { onClick() }),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = sizes.round).fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(if (state == true) colours.accent else colours.card), Alignment.Center) { Icon(icon, null, tint = if (state == true) colours.onAccent else colours.ink) }
        OneLine(name, Type.heading.copy(fontSize = with(LocalDensity.current) { minOf(14.sp.toDp(), 16.dp).toSp() }), colours.ink) // five side by side leave no room for more
    }
}

/** The colours of ending and of answering a call, the same on every picture. The words on them are easy to read. */
private val RED = Color(0xFFCF2F2F)
private val GREEN = Color(0xFF6FD6AE)

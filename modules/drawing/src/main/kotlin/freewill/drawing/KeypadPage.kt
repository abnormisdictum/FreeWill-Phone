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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import freewill.contracts.Event
import freewill.contracts.How
import freewill.contracts.KEYS
import freewill.contracts.PhoneEvent
import freewill.contracts.View
import java.text.Normalizer

/** From top to bottom: whom the number fits, the number, the keys, and the button to call. The thumb is nearest to what is used most. */
@Composable
internal fun KeypadPage(view: View, drafts: Drafts, on: (Event) -> Unit) = when (LocalRoom.current) {
    Room.LOW -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp)) {
        val pad = Pad(view, drafts, on)
        Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(8.dp)) { Above(pad, Modifier.weight(1f)); NumberRow(pad) }
        Column(Modifier.weight(1f).widthIn(max = 340.dp).fillMaxHeight(), Arrangement.spacedBy(8.dp)) { PadKeys(pad, Modifier.weight(1f)); CallRow(pad) }
    }
    Room.WIDE -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(28.dp)) {
        Box(Modifier.weight(1f)) { RecentPage(view, on) }
        val colours = LocalPalette.current
        Box(Modifier.width(430.dp).fillMaxHeight().clip(RoundedCornerShape(36.dp)).background(colours.card).padding(20.dp)) {
            CompositionLocalProvider(LocalPalette provides colours.copy(card = colours.ground)) { Upright(Pad(view, drafts, on)) }
        }
    }
    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Upright(Pad(view, drafts, on)) }
}

/** What the parts of the keypad share: what was [typed], the SIM for this call, and what they do. */
private class Pad(val view: View, drafts: Drafts, private val on: (Event) -> Unit) {
    var typed by drafts.typed
        private set

    /** The SIM chosen for this call alone; null as long as it is the usual one. */
    var sim by drafts.sim

    fun type(new: String) { typed = new; on(PhoneEvent.Type(new)) }

    fun call(number: String) { on(PhoneEvent.Dial(number, sim)); sim = null; type("") }

    /** With nothing typed, the last number that was called comes back, as on every phone. */
    fun call() = if (typed.isEmpty()) type(view.past.firstOrNull { it.how == How.WENT }?.number.orEmpty()) else call(typed)

    fun hold(key: Char) = if (view.isPhoneApp && key == '1' && typed.isEmpty()) { on(PhoneEvent.CallVoicemail(sim)); sim = null } else type(typed + if (key == '0') '+' else key)

    fun send(event: Event) = on(event)
}

@Composable
private fun Upright(pad: Pad) = BoxWithConstraints(Modifier.widthIn(max = 480.dp)) {
    val tall = (maxHeight - REST).coerceIn(190.dp, 272.dp)
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
        Above(pad, Modifier.weight(1f))
        NumberRow(pad)
        PadKeys(pad, Modifier.height(tall))
        CallRow(pad)
    }
}

/** What one person whom the number fits, the number, and the button to call need beside the keys. */
private val REST = 220.dp

/** What is above the number. It begins at the bottom, nearest to the number, and more of it is further up. */
@Composable
private fun Above(pad: Pad, modifier: Modifier) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
    val place = key(pad.typed) { rememberScrollState() }
    Column(Modifier.fillMaxWidth().verticalScroll(place, reverseScrolling = true)) { if (pad.typed.isNotEmpty()) Found(pad) else if (!pad.view.isPhoneApp) BecomePhoneApp(pad.view, pad::send) }
}

/** What was typed, as large as it fits, and the SIM to call with. */
@Composable
private fun NumberRow(pad: Pad) = Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(start = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    val colours = LocalPalette.current
    Box(Modifier.weight(1f)) {
        if (pad.typed.isEmpty()) Text("Number or name", style = Type.body, color = colours.soft)
        else OneLine(pad.typed, Type.title, colours.ink, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    if (pad.view.sims.size > 1) SimButton(pad.view, pad.sim, { pad.sim = it }) { pad.send(PhoneEvent.ChangeUsualSim) }
}

@Composable
private fun PadKeys(pad: Pad, modifier: Modifier) = Keys(modifier, pad::hold) { pad.type(pad.typed + it) }

/** The button to call, and once something is typed, one to take the last key back. */
@Composable
private fun CallRow(pad: Pad) = Row(Modifier.fillMaxWidth().height(62.dp), Arrangement.spacedBy(8.dp)) {
    val colours = LocalPalette.current
    WordButton("Call", Modifier.weight(1f).fillMaxHeight(), icon = Icons.phone) { pad.call() }
    if (pad.typed.isNotEmpty()) Box(
        Modifier.width(84.dp).fillMaxHeight().clip(ROUND).background(colours.card).combinedClickable(role = Role.Button, onLongClickLabel = "Clear", onLongClick = { pad.type("") }) { pad.type(pad.typed.dropLast(1)) }.semantics { contentDescription = "Take the last key back" },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.erase, null, tint = colours.ink) }
}

/** The people whom the number fits, the best of them last, or a way to keep the number. */
@Composable
private fun Found(pad: Pad) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val (view, colours) = pad.view to LocalPalette.current
    view.dialled.take(MOST).reversed().forEach { (person, number) ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colours.card).clickable(onClickLabel = "Call") { pad.call(number.value) }.padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (view.choices.photos) Portrait(person, 46.dp, view.choices.shapeOf(person))
            val inNumber = placeInNumber(pad.typed, number.value)
            Column(Modifier.weight(1f)) {
                Text(marked(person.name, if (inNumber == null) placeInName(pad.typed, person.name) else null, colours.accent), style = Type.strong, color = colours.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(marked("${called(number)} ${number.value}", inNumber?.let { (it.first + called(number).length + 1)..(it.last + called(number).length + 1) }, colours.accent), style = Type.small, color = colours.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.phone, null, tint = colours.accent)
        }
    }
    if (view.dialled.isEmpty() && pad.typed.length > 2) WordButton("Add to contacts", Modifier.fillMaxWidth(), Weight.LINE, Icons.plus, 48.dp) { pad.send(PhoneEvent.KeepNumber(pad.typed)) }
}

private const val MOST = 20

/** [text] with the part at [place] in the accent colour. */
private fun marked(text: String, place: IntRange?, accent: Color) = buildAnnotatedString {
    append(text)
    if (place != null) addStyle(SpanStyle(color = accent, fontWeight = FontWeight(600)), place.first, place.last + 1)
}

/** Where the digits of [typed] are in [number], which may be written with spaces, or with a country code in place of the zero. */
internal fun placeInNumber(typed: String, number: String): IntRange? {
    val digits = typed.filter(Char::isDigit)
    val places = number.indices.filter { number[it].isDigit() }
    val written = places.map(number::get).joinToString("")
    val (wanted, at) = listOf(digits, digits.trimStart('0')).filter { it.length >= 2 }.map { it to written.indexOf(it) }.find { it.second >= 0 } ?: return null
    return places[at]..places[at + wanted.length - 1]
}

/** Which part of a word in [name] the keys of [typed] spell: 726 is "Sam". */
internal fun placeInName(typed: String, name: String): IntRange? {
    val digits = typed.filter(Char::isDigit)
    val keys = name.map { letter -> KEYS.entries.find { plain(letter) in it.value }?.key ?: letter }.joinToString("")
    val at = keys.indices.find { (it == 0 || !name[it - 1].isLetterOrDigit()) && keys.startsWith(digits, it) }
    return if (at == null || digits.isEmpty()) null else at until at + digits.length
}

/** "á" is A. */
private fun plain(letter: Char) = Normalizer.normalize("$letter", Normalizer.Form.NFD).first().uppercaseChar()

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

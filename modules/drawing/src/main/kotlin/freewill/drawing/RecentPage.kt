package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import freewill.contracts.Call
import freewill.contracts.Event
import freewill.contracts.How
import freewill.contracts.Page
import freewill.contracts.Past
import freewill.contracts.Person
import freewill.contracts.PhoneEvent
import freewill.contracts.Shape
import freewill.contracts.Sim
import freewill.contracts.View
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The calls that were, with the missed ones that nobody saw yet above all else. */
@Composable
internal fun RecentPage(view: View, on: (Event) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    var search by remember { mutableStateOf<String?>(null) }
    var clearing by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        val written = search
        if (written != null) {
            Field("", written, Modifier.weight(1f), hint = "Name or number") { search = it }
            RoundButton(Icons.close, "Close the search") { search = null }
        } else {
            Title("Recent", Modifier.weight(1f), huge = LocalRoom.current != Room.LOW)
            if (view.isPhoneApp) {
                RoundButton(Icons.voicemail, "Voicemail") { on(Event.Go(Page.VOICEMAIL)) }
                RoundButton(Icons.search, "Search") { search = "" }
                if (view.past.isNotEmpty()) RoundButton(Icons.bin, "Clear the list") { clearing = true }
            }
            RoundButton(Icons.gear, "Settings") { on(Event.Go(Page.SHOWN)) }
        }
    }
    if (!view.isPhoneApp) return@Column BecomePhoneApp(view, on)
    val runs = remember(view.past, view.contacts, search) { runsOf(view.past.filter { fits(it, search.orEmpty(), view) }) }
    if (runs.isEmpty()) Text(if (search.isNullOrEmpty()) "No calls yet." else "No call fits.", style = Type.body, color = LocalPalette.current.soft)
    LazyColumn(Modifier.weight(1f)) {
        val missed = view.past.filter { it.unseen }
        if (missed.isNotEmpty() && search == null) item("missed") { MissedCard(missed.filter { it.number == missed.first().number }, view, on) }
        runs.groupBy { dayOf(it.first().at) }.forEach { (day, calls) ->
            item("day $day") { Box(Modifier.padding(top = 12.dp)) { Heading(called(day)) } }
            items(calls, key = { it.first().id }) { PastRow(it, view, on) }
        }
    }
    if (clearing) ClearDialog({ clearing = false }) { clearing = false; on(PhoneEvent.ForgetAll) }
}

/** What to do before Android lets this app call: choose it as the phone app. */
@Composable
internal fun BecomePhoneApp(view: View, on: (Event) -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(LocalPalette.current.tint).padding(20.dp), Arrangement.spacedBy(12.dp)) {
    Text("Make this your phone app", style = Type.strong, color = LocalPalette.current.ink)
    Small(if (view.canBePhoneApp) "Then your calls ring, are made and are listed here. You can change it back in Android’s settings at any time." else "This device doesn’t let you choose a phone app.")
    if (view.canBePhoneApp) WordButton("Choose Gjallarhorn Phone", Modifier.fillMaxWidth(), icon = Icons.phone) { on(PhoneEvent.BecomePhoneApp) }
    if (view.refused) {
        // Android 15 and later hold this back for apps that didn't come from a store, until the person allows it.
        Small("Did Android say that this setting is restricted? Open the app info, tap the three dots at the top, choose “Allow restricted settings”, and then choose Gjallarhorn Phone again.")
        WordButton("Open the app info", Modifier.fillMaxWidth(), Weight.LINE) { on(PhoneEvent.ShowAppInfo) }
    }
}

@Composable
private fun ClearDialog(onClose: () -> Unit, onClear: () -> Unit) = Dialog(onClose) {
    Column(Modifier.clip(RoundedCornerShape(28.dp)).background(LocalPalette.current.ground).padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Title("Clear the whole list?")
        Small("This can’t be undone.")
        WordButton("Clear it", Modifier.fillMaxWidth(), onClick = onClear)
        WordButton("Keep it", Modifier.fillMaxWidth(), Weight.LINE, onClick = onClose)
    }
}

/** Calls right after each other with the same number and outcome on one day are one line. */
internal fun runsOf(past: List<Past>): List<List<Past>> = past.fold(mutableListOf<MutableList<Past>>()) { runs, call ->
    val last = runs.lastOrNull()?.first()
    if (last != null && last.number == call.number && last.how == call.how && dayOf(last.at) == dayOf(call.at)) runs.last() += call else runs += mutableListOf(call)
    runs
}

private fun fits(call: Past, search: String, view: View) = search.isBlank() || nameOf(call, view).contains(search.trim(), ignoreCase = true) || search.filter(Char::isDigit).let { it.isNotEmpty() && it in call.number.filter(Char::isDigit) }

private fun nameOf(call: Past, view: View) = view.contacts?.who(call.number)?.name ?: call.number.ifEmpty { "Number withheld" }

private fun dayOf(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
private fun timeOf(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

private fun called(day: LocalDate): String = when (day) {
    LocalDate.now() -> "Today"
    LocalDate.now().minusDays(1) -> "Yesterday"
    else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
}

/** "Missed twice, 14:02 and 14:10". */
internal fun missed(calls: List<Past>): String = when (calls.size) {
    1 -> "Missed, "
    2 -> "Missed twice, "
    else -> "Missed ${calls.size} times, "
} + together(calls.reversed().map { timeOf(it.at) }.takeLast(3))

@Composable
private fun MissedCard(calls: List<Past>, view: View, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    val number = calls.first().number
    val person = view.contacts?.who(number)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colours.accent).padding(20.dp), Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(missed(calls), style = Type.small, color = colours.onAccent)
                Text(nameOf(calls.first(), view), style = Type.title.copy(fontSize = 28.sp, lineHeight = 32.sp), color = colours.onAccent)
            }
            if (person != null && person.photo.isNotEmpty()) Portrait(person, 58.dp, Shape.CIRCLE)
        }
        if (number.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OnAccent("Call back", Icons.phone, filled = true, Modifier.weight(1.3f)) { on(PhoneEvent.Dial(number)) }
            if (view.canText) OnAccent("Text", Icons.text, filled = false, Modifier.weight(1f)) { on(PhoneEvent.Write(number)) }
        }
    }
}

/** A button on the accent colour, where the usual ones can't be seen. */
@Composable
private fun OnAccent(text: String, icon: ImageVector, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val front = if (filled) colours.accent else colours.onAccent
    Row(modifier.heightIn(min = 52.dp).clip(ROUND).background(if (filled) colours.onAccent else Color.Transparent).border(1.5.dp, colours.onAccent, ROUND).clickable(role = Role.Button, onClick = onClick).padding(8.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = front)
        Text(text, style = Type.button, color = front)
    }
}

/** One call, or several of the same in a row, with a bar as long as they talked. */
@Composable
private fun PastRow(calls: List<Past>, view: View, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    val call = calls.first()
    val person = view.contacts?.who(call.number)
    var held by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().clip(ROUND).combinedClickable(onLongClickLabel = "More", onLongClick = { held = true }) { if (person != null) on(Event.Open(person)) else held = true }.padding(vertical = 6.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                if (view.choices.photos) Box(Modifier.size(50.dp).clip(outline(person?.let(view.choices::shapeOf) ?: view.choices.shape))) { Face(person?.photo.orEmpty(), person?.name ?: "?", 50.dp) }
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Text(nameOf(call, view) + if (calls.size > 1) " (${calls.size})" else "", style = Type.strong, color = colours.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (call.how == How.WENT) Icons.went else if (call.how == How.CAME) Icons.came else Icons.missed, null, Modifier.size(15.dp), tint = if (call.how == How.MISSED) colours.wrong else colours.soft)
                        Text(told(call) + if (largeLetters) ", ${timeOf(call.at)}" else "", style = Type.small, color = if (call.how == How.MISSED) colours.wrong else colours.soft, maxLines = 2)
                    }
                    if (call.seconds > 0) Box(Modifier.fillMaxWidth((call.seconds / LONG_TALK).coerceIn(.06f, 1f)).height(5.dp).clip(CircleShape).background(colours.accent))
                }
                if (!largeLetters) Text(timeOf(call.at), style = Type.small, color = colours.soft)
            }
            PastMenu(calls, person, view, held, { held = false }, on)
        }
        if (call.number.isNotEmpty()) RoundButton(Icons.phone, "Call ${nameOf(call, view)}", front = colours.accent) { on(PhoneEvent.Dial(call.number)) }
    }
}

/** A talk of half an hour fills the line. */
private const val LONG_TALK = 1800f

private fun told(call: Past): String = when (call.how) {
    How.MISSED -> "Missed"
    How.DECLINED -> "Declined"
    How.CAME -> "Called you"
    How.WENT -> if (call.seconds == 0L) "You called, no answer" else "You called"
} + if (call.seconds > 0) ", " + lasted(call.seconds) else ""

private fun lasted(seconds: Long) = if (seconds < 60) "$seconds s" else "${(seconds + 30) / 60} min"

@Composable
private fun PastMenu(calls: List<Past>, person: Person?, view: View, open: Boolean, onClose: () -> Unit, on: (Event) -> Unit) = Menu(open, onClose) { item ->
    val number = calls.first().number
    if (number.isNotEmpty()) item("Call", Icons.phone) { on(PhoneEvent.Dial(number)) }
    if (number.isNotEmpty() && view.canText) item("Text", Icons.text) { on(PhoneEvent.Write(number)) }
    if (person != null) item("Open the card", Icons.person) { on(Event.Open(person)) }
    else if (number.isNotEmpty()) item("Add to contacts", Icons.plus) { on(PhoneEvent.KeepNumber(number)) }
    item("Take off this list", Icons.bin) { on(PhoneEvent.Forget(calls)) }
}

/** Voicemail stays with the phone company: this only calls it, for each SIM. */
@Composable
internal fun VoicemailPage(view: View, on: (Event) -> Unit) = SubPage("Voicemail", "Recent", { on(Event.Back) }, {
    val colours = LocalPalette.current
    val sims: List<Sim?> = view.sims.ifEmpty { listOf(null) }
    sims.forEach { sim ->
        val waits = sim in view.voicemail
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(if (waits) colours.tint else colours.card).padding(22.dp), Arrangement.spacedBy(12.dp)) {
            Small(sim?.name ?: "Your phone company")
            Text(if (waits) "New messages wait for you" else "Listen to your messages", style = if (waits) Type.title.copy(fontSize = 28.sp, lineHeight = 32.sp) else Type.strong, color = colours.ink)
            WordButton("Call voicemail", Modifier.fillMaxWidth(), if (waits) Weight.MAIN else Weight.LINE, Icons.voicemail) { on(PhoneEvent.CallVoicemail(sim)) }
        }
    }
    Small("Your voicemail stays with your phone company. This app calls it, and never uploads or stores it.")
    TellRow("Blocked numbers", "Android’s own list, for calls and messages", { on(PhoneEvent.ShowBlocked) })
})

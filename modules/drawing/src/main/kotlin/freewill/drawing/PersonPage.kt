package freewill.drawing

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import freewill.contracts.Days
import freewill.contracts.Detail
import freewill.contracts.Event
import freewill.contracts.Kind
import freewill.contracts.Page
import freewill.contracts.Person
import freewill.contracts.Reach
import freewill.contracts.View
import freewill.contracts.Way
import freewill.contracts.WhichNumber
import freewill.contracts.same

/** One person over the whole screen: the photo above everything else, or beside it when the phone lies on its side. */
@Composable
internal fun PersonPage(view: View, on: (Event) -> Unit) {
    val person = view.current ?: return
    if (LocalRoom.current == Room.LOW) Row(Modifier.fillMaxSize()) {
        Header(person, view, Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(topEnd = 40.dp, bottomEnd = 40.dp), Modifier.safeDrawingPadding(), on)
        Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp)) { About(person, view, on) }
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header(person, view, Modifier.height(if (person.photo.isEmpty()) 260.dp else 372.dp), RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp), Modifier.statusBarsPadding(), on)
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp).padding(bottom = 40.dp), Arrangement.spacedBy(16.dp)) { About(person, view, on) }
    }
}

/** One person beside the list, on a tablet. */
@Composable
internal fun PersonPane(view: View, on: (Event) -> Unit) {
    val person = view.current ?: return
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(32.dp)).verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
        Header(person, view, Modifier.height(if (person.photo.isEmpty()) 220.dp else 340.dp), RoundedCornerShape(32.dp), Modifier, on)
        About(person, view, on)
    }
}

@Composable
private fun Header(person: Person, view: View, modifier: Modifier, shape: RoundedCornerShape, clear: Modifier, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    Box(modifier.fillMaxWidth().clip(shape)) {
        Face(person.photo, person.name, 420.dp)
        Row(clear.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            if (!LocalRoom.current.twoPanes) RoundButton(Icons.back, "Back", colours.card) { on(Event.Back) }
            Box(Modifier.weight(1f))
            RoundButton(Icons.pencil, "Change ${person.name}", colours.card) { on(Event.Change(person)) }
            RoundButton(Icons.camera, "Change the photo", colours.card) { on(Event.Picture()) }
            if (person.favourite) RoundButton(Icons.starred, "Take ${person.name} out of the favourites", colours.accent, colours.onAccent) { on(Event.Favourite(person, false)) }
            else RoundButton(Icons.star, "Make ${person.name} a favourite", colours.card) { on(Event.Favourite(person, true)) }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = 24.dp, bottom = 20.dp).clip(RoundedCornerShape(24.dp)).background(colours.nameBack).padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(person.name, Modifier.semantics { heading() }, style = Type.title, color = Color.White)
            if (person.relation.isNotEmpty()) Text("Your ${person.relation.lowercase()}", style = Type.body.copy(fontSize = 16.sp), color = Color.White)
        }
    }
}

/** Behind a name that lies on a photo: dark in every theme, as the photo can have any colour. */
internal val Palette.nameBack get() = if (dark) ground else ink

/** Everything on the card under the photo. */
@Composable
private fun About(person: Person, view: View, on: (Event) -> Unit) {
    val contacts = view.contacts ?: return
    if (person.numbers.isNotEmpty() && (view.canCall || view.canText)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (view.canCall) WordButton("Call", Modifier.weight(1f), icon = Icons.phone, tall = 56.dp) { on(Event.Call(person)) }
        if (view.canText) WordButton("Text", Modifier.weight(1f), Weight.SOFT, Icons.text, 56.dp) { on(Event.Text(person)) }
    }
    Column { ORDER.flatMap(person::all).forEach { DetailRow(it, person, view, on) } }
    if (person.reaches.isNotEmpty()) Part("Also reach ${person.short} in") { person.reaches.groupBy { it.app }.forEach { (app, ways) -> AppRow(app, ways, person, on) } }
    if (person.groups.isNotEmpty()) Part("Groups") { Text(person.groups.joinToString(), style = Type.body, color = LocalPalette.current.ink) }
    val places = person.entries.mapNotNull { contacts.account(it.place)?.label }.distinct()
    TellRow(if (person.entries.size > 1) "Joined from ${person.entries.size} places" else "Kept in one place", places.joinToString(), { on(Event.Go(Page.SOURCES)) })
    if (view.choices.abilities.isNotEmpty()) LauncherSwitch(person, view, on)
}

@Composable
private fun LauncherSwitch(person: Person, view: View, on: (Event) -> Unit) {
    val entries = person.entries.map { it.id }.toSet()
    SwitchRow("The launcher may use ${person.short}", on = !view.choices.isSecret(person), forLauncher = true, line = false) { may -> on(Event.Choose(view.choices.copy(secret = if (may) view.choices.secret - entries else view.choices.secret + entries))) }
}

private val ORDER = listOf(Kind.NUMBER, Kind.EMAIL, Kind.ADDRESS, Kind.BIRTHDAY, Kind.DATE, Kind.COMPANY, Kind.WEBSITE, Kind.NOTE)

/** One detail, with what can be done with it, and in small print where it came from. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailRow(detail: Detail, person: Person, view: View, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    val makeMain = { on(Event.MakeMain(detail)) }.takeIf { detail.kind == Kind.NUMBER && !detail.main && person.numbers.size > 1 }
    val large = LocalDensity.current.fontScale > 1.2f // then the number needs the whole line
    val mark = @Composable { if (detail.main) Text("Main", Modifier.clip(ROUND).background(colours.tint).padding(horizontal = 12.dp, vertical = 5.dp), style = Type.heading, color = colours.ink) }
    Column(if (makeMain != null) Modifier.combinedClickable(onLongClickLabel = "Make this the main number", onLongClick = makeMain) {} else Modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (detail.kind in DATES) Days.said(detail.value) else detail.value, style = Type.strong, color = colours.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Text(called(detail), style = Type.small, color = colours.ink); if (large) mark() }
                if (view.choices.sources) Text("From " + together(view.contacts!!.sources(person, detail)), style = Type.tiny, color = colours.soft)
            }
            if (!large) mark()
            when (detail.kind) {
                Kind.NUMBER -> {
                    if (view.canText) RoundButton(Icons.text, "Text ${detail.value}", front = colours.accent) { on(Event.Text(person, detail.value)) }
                    if (view.canCall) RoundButton(Icons.phone, "Call ${detail.value}", front = colours.accent) { on(Event.Call(person, detail.value)) }
                }
                Kind.EMAIL -> RoundButton(Icons.mail, "Write to ${detail.value}", front = colours.accent) { on(Event.Follow(detail)) }
                Kind.ADDRESS -> RoundButton(Icons.pin, "Show on the map", front = colours.accent) { on(Event.Follow(detail)) }
                Kind.WEBSITE -> RoundButton(Icons.globe, "Open ${detail.value}", front = colours.accent) { on(Event.Follow(detail)) }
                else -> Unit
            }
        }
        Line()
    }
}

private val DATES = setOf(Kind.BIRTHDAY, Kind.DATE)

/** What sort of detail it is: its own label, or the name of its kind. */
internal fun called(detail: Detail) = detail.label.ifEmpty { nameOf(detail.kind) }

internal fun nameOf(kind: Kind) = when (kind) {
    Kind.NAME -> "Name"
    Kind.NUMBER -> "Number"
    Kind.EMAIL -> "Email"
    Kind.ADDRESS -> "Address"
    Kind.BIRTHDAY -> "Birthday"
    Kind.RELATION -> "Relation"
    Kind.COMPANY -> "Company"
    Kind.WEBSITE -> "Website"
    Kind.NOTE -> "Note"
    Kind.DATE -> "Date"
    Kind.GROUP -> "Group"
}

/** "Family, WhatsApp and Signal". */
internal fun together(names: List<String>) = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()

/** Another app that knows them. It opens itself; nothing that is said there comes through here. */
@Composable
private fun AppRow(app: String, ways: List<Reach>, person: Person, on: (Event) -> Unit) = TellRow(app, "Opens $app", right = {
    val colour = LocalPalette.current.accent
    // An app adds the same ways for each number that it knows.
    ways.distinctBy { it.way }.sortedBy { it.way }.forEach { reach ->
        when (reach.way) {
            Way.CHAT -> RoundButton(Icons.text, "Chat with ${person.name} in $app", front = colour) { on(Event.Into(reach)) }
            Way.CALL -> RoundButton(Icons.phone, "Call ${person.name} in $app", front = colour) { on(Event.Into(reach)) }
            Way.VIDEO -> RoundButton(Icons.video, "Video call with ${person.name} in $app", front = colour) { on(Event.Into(reach)) }
        }
    }
})

/** Asks which number to use when none is the main one. */
@Composable
internal fun WhichNumberDialog(which: WhichNumber, on: (Event) -> Unit) {
    var always by remember { mutableStateOf(false) }
    DetailDialog("${if (which.text) "Text" else "Call"} ${which.person.name}", which.person.numbers, { on(Event.CloseWhich) }, { SwitchRow("Always use this one", on = always, line = false) { always = it } }) { on(Event.Use(it, always)) }
}

/** Asks for one of [details]. */
@Composable
internal fun DetailDialog(title: String, details: List<Detail>, onClose: () -> Unit, more: @Composable () -> Unit = {}, onPick: (Detail) -> Unit) = ChoiceDialog(title, details, { it.value to called(it) }, onClose, more, onPick)

/** Asks for one of [choices], each of which is [told] in a word and some small print. */
@Composable
internal fun <T> ChoiceDialog(title: String, choices: List<T>, told: (T) -> Pair<String, String>, onClose: () -> Unit, more: @Composable () -> Unit = {}, onPick: (T) -> Unit) = Dialog(onClose) {
    Column(Modifier.clip(RoundedCornerShape(28.dp)).background(LocalPalette.current.ground).verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Title(title)
        Column { choices.forEach { choice -> told(choice).let { (name, about) -> TellRow(name, about, { onPick(choice) }) } } }
        more()
    }
}

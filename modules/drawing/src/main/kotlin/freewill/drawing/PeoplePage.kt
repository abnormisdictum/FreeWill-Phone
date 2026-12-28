package freewill.drawing

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import freewill.contracts.Detail
import freewill.contracts.Event
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.Page
import freewill.contracts.Person
import freewill.contracts.View

/** The list of people, with what can be done about it above. */
@Composable
internal fun PeoplePage(view: View, drafts: Drafts, on: (Event) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val low = LocalRoom.current == Room.LOW
    var line by remember { mutableStateOf(Rect.Zero) } // where the buttons are, for the bubble under them
    val placed = Modifier.fillMaxWidth().onGloballyPositioned { line = Rect(it.positionOnScreen(), Size(it.size.width.toFloat(), it.size.height.toFloat())) }
    if (drafts.search.value != null) SearchRow(view, drafts, line, placed, on)
    else Row(placed, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        val colours = LocalPalette.current
        Title("People", Modifier.weight(1f), huge = !low)
        RoundButton(Icons.search, "Search") { drafts.search.value = "" }
        FilterButton(view, line, on)
        RoundButton(Icons.gear, "Settings") { on(Event.Go(Page.SHOWN)) }
        RoundButton(Icons.plus, "New person", colours.accent, colours.onAccent) { on(Event.New()) }
    }
    FilterLine(view, on)
    PeopleList(view, on = on)
}

@Composable
private fun SearchRow(view: View, drafts: Drafts, line: Rect, modifier: Modifier, on: (Event) -> Unit) = Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Field("", drafts.search.value.orEmpty(), Modifier.weight(1f).focusRequester(focus), hint = "Name, number or company") { drafts.search.value = it; on(Event.Search(it)) }
    FilterButton(view, line, on)
    RoundButton(Icons.close, "Close the search") { drafts.search.value = null; on(Event.Search("")) }
}

/** The people as the person wants them: a list or a grid, with the letters at the right. */
@Composable
internal fun PeopleList(view: View, menu: Boolean = true, on: (Event) -> Unit) {
    val people = view.shown
    if (people.isEmpty()) return Text(if (view.contacts == null) "" else nobody(view), style = Type.body, color = LocalPalette.current.soft)
    val letters = view.letters
    var under by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                if (view.choices.grid) {
                    val state = key(view.query) { rememberLazyGridState() } // another search begins at the top
                    LaunchedEffect(under) { under?.let { state.scrollToItem(letters.indexOf(it)) } }
                    LazyVerticalGrid(GridCells.Adaptive(96.dp), state = state, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(people, key = Person::id) { GridPerson(it, view, menu, on) }
                    }
                } else {
                    val rows = remember(people, letters) { rowsOf(people, letters) }
                    val state = key(view.query) { rememberLazyListState() }
                    LaunchedEffect(under) { under?.let { state.scrollToItem(rows.indexOf(Listed.Letter(it))) } }
                    LazyColumn(state = state) {
                        items(rows, key = Listed::key) { row ->
                            when (row) {
                                is Listed.Letter -> Text(row.letter, Modifier.semantics { heading() }, style = Type.letter, color = LocalPalette.current.accent)
                                is Listed.Someone -> PersonRow(row.person, view, menu, on)
                            }
                        }
                    }
                }
            }
            if (letters.first().isNotEmpty()) LetterRail(letters.distinct(), under) { under = it }
        }
        under?.let { BigLetter(it, Modifier.align(Alignment.CenterEnd)) }
    }
}

/** Why the list is empty. */
private fun nobody(view: View): String {
    val within = wordsOf(view.filter, view)
    return when {
        view.query.isNotEmpty() -> "Nobody" + (if (within.isEmpty()) "" else " in $within") + " fits “${view.query}”."
        within.isNotEmpty() -> "Nobody is in $within."
        else -> "Nobody here yet."
    }
}

/** What stands under each other in the list. */
private sealed interface Listed {
    val key: Any

    data class Letter(val letter: String) : Listed { override val key get() = letter }
    data class Someone(val person: Person) : Listed { override val key get() = person.id }
}

private fun rowsOf(people: List<Person>, letters: List<String>): List<Listed> = people.flatMapIndexed { at, person -> if (letters[at].isNotEmpty() && (at == 0 || letters[at] != letters[at - 1])) listOf(Listed.Letter(letters[at]), Listed.Someone(person)) else listOf(Listed.Someone(person)) }

@Composable
private fun PersonRow(person: Person, view: View, menu: Boolean, on: (Event) -> Unit) {
    val here = LocalRoom.current.twoPanes && view.current?.id == person.id
    val colours = LocalPalette.current
    var held by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(ROUND).background(if (here) colours.tint else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            PersonLine(person, view, Modifier.fillMaxWidth(), onHold = { held = true }.takeIf { menu }) { on(Event.Open(person)) }
            PersonMenu(person, view, held, { held = false }, on)
        }
        if (view.canCall && person.numbers.isNotEmpty()) RoundButton(Icons.phone, "Call ${person.name}", front = colours.accent) { on(Event.Call(person)) }
    }
}

/** Someone in one line: photo, name, and the accounts they are in. */
@Composable
internal fun PersonLine(person: Person, view: View, modifier: Modifier = Modifier, onHold: (() -> Unit)? = null, onClick: () -> Unit) {
    val colours = LocalPalette.current
    Row(modifier.heightIn(min = 54.dp).combinedClickable(onLongClickLabel = "More", onLongClick = onHold, onClick = onClick).padding(vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        if (view.choices.photos) Portrait(person, 50.dp, view.choices.shapeOf(person))
        Column {
            Text(if (view.choices.byLast) person.listed else person.name, style = Type.strong, color = colours.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(placesOf(person, view), style = Type.small, color = colours.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** "Family, Work": the accounts that someone is in, without the apps that also know them. */
internal fun placesOf(person: Person, view: View): String = person.entries.mapNotNull { view.contacts?.account(it.place) }.let { all -> all.filter { it.own }.ifEmpty { all } }.map { it.label }.distinct().joinToString()

@Composable
private fun GridPerson(person: Person, view: View, menu: Boolean, on: (Event) -> Unit) = Box {
    var held by remember { mutableStateOf(false) }
    GridCard(person, view, Modifier.clip(ROUND).combinedClickable(onLongClickLabel = "More", onLongClick = { held = true }.takeIf { menu }) { on(Event.Open(person)) })
    PersonMenu(person, view, held, { held = false }, on)
}

@Composable
private fun GridCard(person: Person, view: View, modifier: Modifier) = Column(modifier.padding(4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
    if (view.choices.photos) BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Portrait(person, maxWidth.coerceAtMost(120.dp), view.choices.shapeOf(person)) }
    Text(if (view.choices.byLast) person.listed.substringBefore(", ") else person.short, style = Type.heading.copy(fontSize = 15.sp), color = LocalPalette.current.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

/** The letters that there are, from top to bottom. A finger can slide along them. [under] is the one under the finger. */
@Composable
private fun LetterRail(letters: List<String>, under: String?, onLetter: (String?) -> Unit) = BoxWithConstraints(Modifier.width(28.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(LocalPalette.current.card)) {
    val colours = LocalPalette.current
    val every = (LEAST_LETTER * letters.size / maxHeight).toInt() + 1 // where they don't all fit, some are only felt
    Column(Modifier.fillMaxSize().padding(vertical = 6.dp).pointerInput(letters) {
        fun at(y: Float) = letters[(y / size.height * letters.size).toInt().coerceIn(letters.indices)]
        awaitEachGesture {
            onLetter(at(awaitFirstDown().position.y))
            do {
                val touch = awaitPointerEvent().changes.first()
                touch.consume()
                if (touch.pressed) onLetter(at(touch.position.y))
            } while (touch.pressed)
            onLetter(null)
        }
    }) {
        letters.forEachIndexed { place, letter ->
            val here = letter == under
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (here) colours.accent else Color.Transparent).semantics { contentDescription = "Go to $letter"; onClick { onLetter(letter); true } }, contentAlignment = Alignment.Center) {
                if (place % every == 0) Text(letter, Modifier.clearAndSetSemantics {}, style = Type.heading.copy(lineHeight = 14.sp), color = if (here) colours.onAccent else colours.ink)
            }
        }
    }
}

private val LEAST_LETTER = 16.dp

/** The letter under the finger, large enough to see beside it. */
@Composable
private fun BigLetter(letter: String, modifier: Modifier) = Box(modifier.padding(end = 44.dp).size(104.dp).clip(RoundedCornerShape(50, 50, 12, 50)).background(LocalPalette.current.accent), contentAlignment = Alignment.Center) {
    Text(letter, style = Type.huge.copy(fontSize = 64.sp, lineHeight = 68.sp), color = LocalPalette.current.onAccent)
}

/** The list beside the person who was chosen from it. */
@Composable
internal fun PeopleAndPerson(view: View, drafts: Drafts, on: (Event) -> Unit) = Row(Modifier.fillMaxSize(), Arrangement.spacedBy(24.dp)) {
    Box(Modifier.widthIn(max = 400.dp).weight(1f)) { PeoplePage(view, drafts, on) }
    Box(Modifier.weight(if (LocalRoom.current == Room.WIDE) 1.6f else 1.1f).fillMaxHeight()) {
        if (view.current == null) Text("Choose someone from the list.", Modifier.align(Alignment.Center), style = Type.body, color = LocalPalette.current.soft)
        else PersonPane(view, on)
    }
}

/** The list to choose someone from: to join with the person on the screen, or to add to what another app sent. */
@Composable
internal fun ChoosePage(view: View, drafts: Drafts, on: (Event) -> Unit) = Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp)) {
    val joining = view.page == Page.JOIN
    BackRow(if (joining) view.current?.name.orEmpty() else "People") { on(Event.Back) }
    Title(if (joining) "Join with whom?" else if (view.page == Page.PHOTO_FOR) "Whose photo is this?" else "Add to whom?")
    if (view.page == Page.ADD_TO) WordButton("New person", Modifier.fillMaxWidth(), icon = Icons.plus) { on(Event.New(view.extra ?: Form())) }
    Field("", drafts.search.value.orEmpty(), hint = "Search") { drafts.search.value = it.ifEmpty { null }; on(Event.Search(it)) }
    FilterLine(view, on)
    PeopleList(if (joining) view.only { it.id != view.current?.id } else view.only { true }, menu = false, on = on)
}

/** The view with those people alone for whom [fits] holds, and without buttons to call. */
private fun View.only(fits: (Person) -> Boolean) = shown.zip(letters).filter { fits(it.first) }.let { kept -> copy(shown = kept.map { it.first }, letters = kept.map { it.second }, canCall = false) }

/** Lets the person choose someone for another app, and which of their numbers or addresses when it wants one [kind] of them. */
@Composable
fun PickScreen(view: View, kind: Kind?, photos: (String, Int) -> Bitmap?, on: (Event) -> Unit, picked: (Person, Detail?) -> Unit, onClose: () -> Unit) = Themed(view, photos) {
    var several by remember { mutableStateOf<Person?>(null) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp)) {
        BackRow("Cancel", onClose)
        Title("Choose a person")
        if (!view.allowed) WordButton("Allow contacts", Modifier.fillMaxWidth()) { on(Event.Allow) }
        var search by remember { mutableStateOf("") }
        Field("", search, hint = "Search") { search = it; on(Event.Search(it)) }
        FilterLine(view, on)
        PeopleList(view.only { kind == null || it.all(kind).isNotEmpty() }, menu = false) { event ->
            if (event is Event.Open) event.person.let { person -> if (kind == null) picked(person, null) else person.all(kind).singleOrNull()?.let { picked(person, it) } ?: run { several = person } }
        }
    }
    several?.let { person -> DetailDialog(person.name, person.all(kind!!), { several = null }) { picked(person, it) } }
}

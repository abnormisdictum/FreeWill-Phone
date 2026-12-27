package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import freewill.contracts.Days
import freewill.contracts.Detail
import freewill.contracts.Entry
import freewill.contracts.Event
import freewill.contracts.Kind
import freewill.contracts.Page
import freewill.contracts.Person
import freewill.contracts.View
import freewill.contracts.same

/** Where one card comes from, and how to split it. */
@Composable
internal fun SourcesPage(view: View, on: (Event) -> Unit) {
    val person = view.current ?: return
    val contacts = view.contacts ?: return
    val (own, apps) = person.entries.partition { contacts.account(it.place)?.own == true }
    SubPage(if (person.entries.size > 1) "Joined from ${person.entries.size} places" else "Kept in one place", person.name, { on(Event.Back) }, {
        if (own.isNotEmpty()) Part("Your own accounts") { own.forEach { EntryRow(it, person, view, on) } }
        if (apps.isNotEmpty()) Part("Added by apps") { apps.forEach { EntryRow(it, person, view, on) } }
        if (apps.isNotEmpty()) Small("What an app added is only read here. It goes away when you remove that app.")
        WordButton("Join with someone else", Modifier.fillMaxWidth(), Weight.SOFT, Icons.join, 56.dp) { on(Event.Go(Page.JOIN)) }
    })
}

@Composable
private fun EntryRow(entry: Entry, person: Person, view: View, on: (Event) -> Unit) {
    val account = view.contacts?.account(entry.place) ?: return
    val kept = person.details.filter { entry.id in it.entries && it.kind != Kind.NAME && it.kind != Kind.GROUP }.map { nameOf(it.kind) }.distinct().joinToString()
    val about = listOf(if (account.own) account.by else "Can only be read", kept).filter(String::isNotEmpty).joinToString(". ")
    TellRow(account.label, about) { if (person.entries.size > 1) WordButton("Split off", weight = Weight.LINE, tall = 48.dp) { on(Event.SplitOff(entry)) } }
}

/** Two cards beside each other: are they one person? */
@Composable
internal fun SamePage(view: View, on: (Event) -> Unit) {
    val match = view.match ?: return
    val one = view.contacts?.find(match.one) ?: return
    val other = view.contacts?.find(match.other) ?: return
    SubPage("Is this one person?", "Back", { on(Event.Back) }, {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf(one, other).forEach { Half(it, view, Modifier.weight(1f)) } }
    }, {
        Part("What the one card shows") { listOf(one, other).flatMap { person -> person.details.filter { it.kind !in setOf(Kind.NAME, Kind.GROUP, Kind.RELATION) }.map { it to person } }.distinctBy { it.first.kind to endOf(it.first) }.forEach { (detail, person) -> TellRow(if (detail.kind == Kind.BIRTHDAY) Days.said(detail.value) else detail.value, "${called(detail)}, from ${together(view.contacts?.sources(person, detail).orEmpty())}") { Icon(Icons.check, null, tint = LocalPalette.current.accent) } } }
        Small("Both accounts keep their own entry. You can undo this for 30 days.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WordButton("Keep both", weight = Weight.LINE, tall = 64.dp) { on(Event.KeepApart(match)) }
            WordButton("Make it one", Modifier.weight(1f), tall = 64.dp) { on(Event.Join(match)) }
        }
    })
}

private fun endOf(detail: Detail) = if (detail.kind == Kind.NUMBER) freewill.contracts.endOf(detail.value) else detail.value.lowercase()

@Composable
private fun Half(person: Person, view: View, modifier: Modifier) = Column(modifier.clip(RoundedCornerShape(26.dp)).background(LocalPalette.current.card).padding(16.dp), Arrangement.spacedBy(6.dp)) {
    Portrait(person, 72.dp, view.choices.shapeOf(person))
    Text(person.name, style = Type.strong, color = LocalPalette.current.ink)
    person.numbers.firstOrNull()?.let { Small(it.value) }
    Small("In " + placesOf(person, view))
}

/** The people who may be in the contacts twice. */
@Composable
internal fun DoublesPage(view: View, on: (Event) -> Unit) = SubPage("Perhaps the same person", "Accounts and groups", { on(Event.Back) }, {
    val pairs = view.doubles.mapNotNull { match -> view.contacts?.find(match.one)?.let { one -> view.contacts?.find(match.other)?.let { Triple(match, one, it) } } }
    Small(if (pairs.isEmpty()) "Nobody seems to be in your contacts twice." else "They share a number, an address or a name.")
    Column { pairs.forEach { (match, one, other) -> TellRow("${one.name} and ${other.name}", placesOf(one.copy(entries = one.entries + other.entries), view), { on(Event.Compare(match)) }) } }
})

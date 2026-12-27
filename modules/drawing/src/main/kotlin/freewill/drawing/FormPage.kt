package freewill.drawing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import freewill.contracts.Detail
import freewill.contracts.Event
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.Origin
import freewill.contracts.Person
import freewill.contracts.View

/** The card to write in, for someone new or someone who is there already. */
@Composable
internal fun FormPage(view: View, drafts: Drafts, on: (Event) -> Unit) {
    val form = drafts.form.value ?: return
    val change = { new: Form -> drafts.form.value = new }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 1080.dp).fillMaxSize().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween) {
                WordButton("Cancel", weight = Weight.LINE, tall = 48.dp) { on(Event.Back) }
                WordButton("Save", tall = 48.dp) { on(Event.Save(form)) }
            }
            val first: @Composable ColumnScope.() -> Unit = { Who(form, view, change, on) }
            val second: @Composable ColumnScope.() -> Unit = { Details(form, view, change); Keeping(form, view, change); if (form.entry != null) Leaving(view, on) }
            if (LocalRoom.current == Room.NARROW) Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp), Arrangement.spacedBy(16.dp)) { first(); second() }
            else Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 32.dp), Arrangement.spacedBy(16.dp), content = first)
                Column(Modifier.weight(1.3f).verticalScroll(rememberScrollState()).padding(bottom = 32.dp), Arrangement.spacedBy(16.dp), content = second)
            }
        }
    }
}

@Composable
private fun Who(form: Form, view: View, change: (Form) -> Unit, on: (Event) -> Unit) {
    val person = form.entry?.let { view.contacts?.find(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        val shape = person?.let(view.choices::shapeOf) ?: form.shape ?: view.choices.shape
        Portrait(Person(0, "", form.name.ifBlank { "?" }, photo = person?.photo ?: form.photo), 96.dp, shape)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title(if (person == null) "New person" else "Change")
            WordButton("Change photo", weight = Weight.SOFT, icon = Icons.camera, tall = 48.dp) { on(Event.Picture(form)) }
        }
    }
    Field("Name", form.name, keyboard = NAMES) { change(form.copy(name = it)) }
    Field("What they are to you", form.relation, keyboard = NAMES, hint = "Brother, boss, dentist") { change(form.copy(relation = it)) }
}

private val NAMES = KeyboardOptions(capitalization = KeyboardCapitalization.Words)

@Composable
private fun Details(form: Form, view: View, change: (Form) -> Unit) {
    form.details.forEachIndexed { place, detail ->
        DetailField(detail, view, { new -> change(form.copy(details = form.details.toMutableList().also { it[place] = new })) }, { change(form.copy(details = form.details.filterIndexed { at, _ -> at != place })) })
    }
    Part("Add") {
        ChipRow { ADDED.filter { kind -> kind !in ONCE || form.details.none { it.kind == kind } }.forEach { kind -> Chip(nameOf(kind), false) { change(form.copy(details = form.details + Detail(kind, "", view.contacts?.labels?.get(kind)?.firstOrNull().orEmpty()))) } } }
    }
}

private val ADDED = listOf(Kind.NUMBER, Kind.EMAIL, Kind.ADDRESS, Kind.BIRTHDAY, Kind.COMPANY, Kind.WEBSITE, Kind.NOTE)

/** The kinds of which a card has one at most. */
private val ONCE = setOf(Kind.BIRTHDAY, Kind.NOTE)

@Composable
private fun DetailField(detail: Detail, view: View, change: (Detail) -> Unit, remove: () -> Unit) = Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val labels = view.contacts?.labels?.get(detail.kind).orEmpty()
        if (labels.isEmpty()) Heading(called(detail)) else LabelMenu(detail, labels) { change(detail.copy(label = it)) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Field("", detail.value, Modifier.weight(1f), keyboardFor(detail.kind), long = detail.kind == Kind.NOTE || detail.kind == Kind.ADDRESS, hint = if (detail.kind == Kind.BIRTHDAY || detail.kind == Kind.DATE) "3 May 1990, or 3 May" else nameOf(detail.kind)) { change(detail.copy(value = it)) }
        RoundButton(Icons.close, "Remove this ${nameOf(detail.kind).lowercase()}", onClick = remove)
    }
}

private fun keyboardFor(kind: Kind) = when (kind) {
    Kind.NUMBER -> KeyboardOptions(keyboardType = KeyboardType.Phone)
    Kind.EMAIL -> KeyboardOptions(keyboardType = KeyboardType.Email)
    Kind.WEBSITE -> KeyboardOptions(keyboardType = KeyboardType.Uri)
    Kind.NOTE, Kind.ADDRESS -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    else -> NAMES
}

/** What sort of number or address it is, to choose from the usual ones. */
@Composable
private fun LabelMenu(detail: Detail, labels: List<String>, onChoose: (String) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    val colours = LocalPalette.current
    Row(Modifier.heightIn(min = 48.dp).clip(ROUND).clickable(onClickLabel = "Choose another sort") { open = true }.padding(end = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Heading(listOf(nameOf(detail.kind), detail.label).filter(String::isNotEmpty).joinToString())
        Icon(Icons.down, null, Modifier.size(18.dp), tint = colours.soft)
    }
    DropdownMenu(open, { open = false }) { (labels + detail.label).filter(String::isNotEmpty).distinct().forEach { label -> DropdownMenuItem({ Text(label, style = Type.body, color = colours.ink) }, { open = false; onChoose(label) }) } }
}

/** Which account keeps a new person, and the groups. */
@Composable
private fun Keeping(form: Form, view: View, change: (Form) -> Unit) {
    val contacts = view.contacts ?: return
    val own = contacts.accounts.filter { it.own }
    if (form.entry == null && own.size > 1) Part("Keep in") {
        own.forEach { account ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(form.place == account.place, role = Role.RadioButton) { change(form.copy(place = account.place)) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                RadioButton(form.place == account.place, null, colors = RadioButtonDefaults.colors(selectedColor = LocalPalette.current.accent))
                Column { Text(account.label, style = Type.strong, color = LocalPalette.current.ink); Small(if (account.origin == Origin.SYNCED) "Syncs with ${account.by}" else "Stays on this device") }
            }
        }
    }
    if (contacts.groups.isNotEmpty()) Part("Groups") {
        contacts.groups.forEach { group ->
            val here = group in form.groups
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(here, role = Role.Checkbox) { change(form.copy(groups = if (it) form.groups + group else form.groups - group)) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Checkbox(here, null, colors = CheckboxDefaults.colors(checkedColor = LocalPalette.current.accent))
                Text(group, style = Type.strong, color = LocalPalette.current.ink)
            }
        }
    }
}

@Composable
private fun Leaving(view: View, on: (Event) -> Unit) {
    val person = view.current ?: return
    if (person.photo.isNotEmpty()) WordButton("Remove the photo", Modifier.fillMaxWidth(), Weight.LINE) { on(Event.RemovePicture(person)) }
    WordButton("Delete ${person.name}", Modifier.fillMaxWidth(), Weight.LINE) { on(Event.Delete(person)) }
    Small("You can undo this for 30 days.")
}

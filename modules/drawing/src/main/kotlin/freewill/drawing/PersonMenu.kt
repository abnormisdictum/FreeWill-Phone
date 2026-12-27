package freewill.drawing

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import freewill.contracts.Account
import freewill.contracts.Entry
import freewill.contracts.Event
import freewill.contracts.Person
import freewill.contracts.View

/** What can be done with someone without opening their card. It appears where they were held. */
@Composable
internal fun PersonMenu(person: Person, view: View, open: Boolean, onClose: () -> Unit, on: (Event) -> Unit) {
    var moving by remember { mutableStateOf(false) }
    val own = person.entries.filter { view.contacts?.own(it) == true }
    Menu(open, onClose) { item ->
        if (view.canCall && person.numbers.isNotEmpty()) item("Call", Icons.phone) { on(Event.Call(person)) }
        if (view.canText && person.numbers.isNotEmpty()) item("Text", Icons.text) { on(Event.Text(person)) }
        item("Edit", Icons.pencil) { on(Event.Change(person)) }
        if (person.favourite) item("Take out of favourites", Icons.starred) { on(Event.Favourite(person, false)) } else item("Make a favourite", Icons.star) { on(Event.Favourite(person, true)) }
        item("Share", Icons.share) { on(Event.Share(person)) }
        item("Join with someone", Icons.join) { on(Event.JoinWith(person)) }
        if (own.any { targets(it, view).isNotEmpty() }) item("Move to another account", Icons.move) { moving = true }
        item("Hide", Icons.hide) { on(Event.Hide(person, true)) }
        if (own.isNotEmpty()) item("Delete", Icons.bin) { on(Event.Delete(person)) }
    }
    if (moving) MoveDialog(person, own, view, { moving = false }) { entry, to -> moving = false; on(Event.Move(person, entry, to.place)) }
}

/** A menu where someone was held. [content] is handed what draws one line of it; tapping a line closes the menu. */
@Composable
internal fun Menu(open: Boolean, onClose: () -> Unit, content: @Composable (@Composable (String, ImageVector, () -> Unit) -> Unit) -> Unit) = DropdownMenu(open, onClose, containerColor = LocalPalette.current.card) {
    content { name, icon, onClick -> Item(name, icon) { onClose(); onClick() } }
}

@Composable
private fun Item(name: String, icon: ImageVector, onClick: () -> Unit) {
    val colour = LocalPalette.current.ink
    DropdownMenuItem({ Text(name, style = Type.strong, color = colour) }, onClick, leadingIcon = { Icon(icon, null, tint = colour) })
}

/** The accounts that [entry] could move to. */
private fun targets(entry: Entry, view: View): List<Account> = view.contacts?.accounts.orEmpty().filter { it.own && it.place != entry.place }

/** Asks where someone should be kept. Whoever is kept in several accounts is moved out of one of them. */
@Composable
private fun MoveDialog(person: Person, own: List<Entry>, view: View, onClose: () -> Unit, onMove: (Entry, Account) -> Unit) {
    var chosen by remember { mutableStateOf(own.singleOrNull()) }
    val entry = chosen
    if (entry == null) ChoiceDialog("Move ${person.name} out of which account?", own.map { it to view.contacts?.account(it.place) }, { (_, account) -> account?.label.orEmpty() to account?.by.orEmpty() }, onClose) { chosen = it.first }
    else ChoiceDialog("Move ${person.name} to", targets(entry, view), { it.label to it.by }, onClose) { onMove(entry, it) }
}

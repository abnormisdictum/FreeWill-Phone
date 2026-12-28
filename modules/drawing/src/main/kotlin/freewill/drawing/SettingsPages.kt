package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import freewill.contracts.Accent
import freewill.contracts.Account
import freewill.contracts.Choices
import freewill.contracts.Event
import freewill.contracts.Filter
import freewill.contracts.Page
import freewill.contracts.Theme
import freewill.contracts.Undo
import freewill.contracts.View

/** The settings, and above all how the list of people looks, with the first of them to see it on. */
@Composable
internal fun ShownPage(view: View, on: (Event) -> Unit) {
    val choices = view.choices
    val choose = { new: Choices -> on(Event.Choose(new)) }
    SubPage("Settings", nameOf(view.trail.dropLast(1).last()), { on(Event.Back) }, {
        Sample(view)
        TellRow("Theme and colours", "Light, dark, and eight accent colours", { on(Event.Go(Page.LOOK)) })
        Part("View") { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Option("List", !choices.grid, Icons.list) { choose(choices.copy(grid = false)) }; Option("Grid", choices.grid, Icons.grid) { choose(choices.copy(grid = true)) } } }
        Part("Sort and group by") { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Option("First name", !choices.byLast) { choose(choices.copy(byLast = false)) }; Option("Last name", choices.byLast) { choose(choices.copy(byLast = true)) } } }
    }, {
        Part("Photos") { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Option("Show", choices.photos) { choose(choices.copy(photos = true)) }; Option("Hide", !choices.photos) { choose(choices.copy(photos = false)) } } }
        Part("Photo shape") { Shapes(choices.shape) { choose(choices.copy(shape = it, shapes = emptyMap())) } }
        SwitchRow("Show where details come from", on = choices.sources, line = false) { choose(choices.copy(sources = it)) }
        WordButton("Accounts and groups", Modifier.fillMaxWidth(), Weight.SOFT, Icons.person) { on(Event.Go(Page.ACCOUNTS)) }
        if (!view.isPhoneApp && view.canBePhoneApp) BecomePhoneApp(view, on)
        WordButton("Undo a change", Modifier.fillMaxWidth(), Weight.LINE, Icons.undo) { on(Event.Go(Page.UNDO)) }
        WordButton("What the launcher may do", Modifier.fillMaxWidth(), Weight.LINE, Icons.wave) { on(Event.Go(Page.LAUNCHER)) }
        UpdateChoice(choices, on)
        Part("This app") { TellRow("Debug log", if (choices.verbose) "Verbose: every step is noted" else "Share it when something fails", { on(Event.Go(Page.LOG)) }) }
    })
}

/** The main pages, by the names at the bottom of the screen. */
private fun nameOf(page: Page) = page.name.lowercase().replaceFirstChar(Char::uppercase)

@Composable
private fun Sample(view: View) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(LocalPalette.current.card).padding(horizontal = 18.dp, vertical = 12.dp)) {
    if (view.choices.grid) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        view.shown.take(4).forEach { person ->
            Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
                if (view.choices.photos) Portrait(person, 64.dp, view.choices.shapeOf(person))
                Text(if (view.choices.byLast) person.listed.substringBefore(", ") else person.short, style = Type.heading, color = LocalPalette.current.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    } else view.shown.take(3).forEach { PersonLine(it, view, Modifier.fillMaxWidth()) {} }
}

/** The accounts and groups, and which of them are shown. */
@Composable
internal fun AccountsPage(view: View, on: (Event) -> Unit) {
    val contacts = view.contacts ?: return
    val choices = view.choices
    val people = { account: Account -> contacts.people.count { person -> person.entries.any { it.place == account.place } } }
    val show = { account: Account, shown: Boolean -> on(Event.Choose(choices.copy(hidden = if (shown) choices.hidden - account.place else choices.hidden + account.place))) }
    val (own, apps) = contacts.accounts.partition { it.own }
    SubPage("Accounts and groups", "Settings", { on(Event.Back) }, {
        Part("Accounts to show") { own.forEach { account -> SwitchRow(account.label, "${account.by}, ${people(account).let { if (it == 1) "1 person" else "$it people" }}", account.place !in choices.hidden) { show(account, it) } } }
        if (apps.isNotEmpty()) Part("Added by apps") {
            apps.forEach { TellRow(it.label, "On ${people(it).let { count -> if (count == 1) "1 card" else "$count cards" }}") {} }
            SwitchRow("Show people who are only in these apps", "Such as someone from a WhatsApp group", choices.onlyInApps) { on(Event.Choose(choices.copy(onlyInApps = it))) }
        }
        val away = contacts.people.count(choices::isAway)
        if (away > 0) TellRow("Hidden people", if (away == 1) "1 person" else "$away people", { on(Event.Go(Page.HIDDEN)) })
        Small("What you hide here is hidden in People and Favourites alike.")
    }, {
        Part("Groups, across all accounts") {
            contacts.groups.forEach { group -> TellRow(group, contacts.people.count { group in it.groups }.let { if (it == 1) "1 person" else "$it people" }, { on(Event.Show(Filter(group = group))); on(Event.Go(Page.PEOPLE)) }) }
            NewGroup(on)
        }
        TellRow("Find people who are here twice", "And make them one card", { on(Event.Go(Page.DOUBLES)) })
        if (view.davx5) WordButton("Open DAVx5", Modifier.fillMaxWidth(), Weight.SOFT, Icons.sync) { on(Event.OpenDavx5) }
    })
}

/** The people who were hidden one by one, each with a way back into the lists. */
@Composable
internal fun HiddenPage(view: View, on: (Event) -> Unit) = SubPage("Hidden people", "Accounts and groups", { on(Event.Back) }, {
    val people = view.contacts?.people.orEmpty().filter(view.choices::isAway)
    if (people.isEmpty()) Small("Nobody is hidden. Hold someone in the list to hide them.")
    people.forEach { person ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            PersonLine(person, view, Modifier.weight(1f)) { on(Event.Open(person)) }
            WordButton("Show", weight = Weight.SOFT, tall = 48.dp) { on(Event.Hide(person, false)) }
        }
    }
})

@Composable
private fun NewGroup(on: (Event) -> Unit) {
    var name by remember { mutableStateOf<String?>(null) }
    val written = name
    if (written == null) WordButton("New group", Modifier.padding(top = 12.dp).fillMaxWidth(), Weight.LINE, Icons.plus) { name = "" }
    else Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Field("", written, Modifier.weight(1f), hint = "Name of the group") { name = it }
        WordButton("Add") { if (written.isNotBlank()) on(Event.NewGroup(written)); name = null }
    }
}

/** The theme and the accent colour. The page itself shows how they look. */
@Composable
internal fun LookPage(view: View, on: (Event) -> Unit) = SubPage("Look", "Settings", { on(Event.Back) }, {
    Sample(view)
    Part("Theme") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Theme.entries.chunked(2).forEach { pair -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { theme -> ThemeButton(theme, theme == view.choices.theme) { on(Event.Choose(view.choices.copy(theme = theme))) } } } } }
    }
}, {
    if (view.choices.theme != Theme.WALLPAPER) Part("Accent colour") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Accent.entries.chunked(4).forEach { four -> Row { four.forEach { accent -> AccentDot(accent, view) { on(Event.Choose(view.choices.copy(accent = accent))) } } } } }
        Small("Orange isn’t in the list, because it marks the launcher.")
    }
})

@Composable
private fun RowScope.ThemeButton(theme: Theme, chosen: Boolean, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val (name, about) = when (theme) {
        Theme.PHONE -> "Like the phone" to "Light by day, dark by night"
        Theme.LIGHT -> "Light" to "Always light"
        Theme.DARK -> "Dark" to "Always dark"
        Theme.BLACK -> "Black" to "Saves battery on OLED"
        Theme.CONTRAST -> "High contrast" to "Strongest text and lines"
        Theme.WALLPAPER -> "Wallpaper colours" to "Android 12 or newer"
    }
    Column(Modifier.weight(1f).heightIn(min = 76.dp).clip(RoundedCornerShape(18.dp)).background(if (chosen) colours.tint else Color.Transparent).border(2.dp, if (chosen) colours.accent else colours.line, RoundedCornerShape(18.dp)).selectable(chosen, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.Center) {
        Text(name, style = Type.button, color = colours.ink)
        Text(about, style = Type.tiny, color = colours.ink)
    }
}

@Composable
private fun RowScope.AccentDot(accent: Accent, view: View, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val chosen = accent == view.choices.accent
    Column(Modifier.weight(1f).heightIn(min = 72.dp).clip(ROUND).selectable(chosen, role = Role.RadioButton, onClick = onClick), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).border(3.dp, if (chosen) colours.ink else Color.Transparent, CircleShape).padding(7.dp).clip(CircleShape).background(paletteOf(view.choices.copy(accent = accent)).accent))
        OneLine(accent.name.lowercase().replaceFirstChar(Char::uppercase), Type.small, colours.ink)
    }
}

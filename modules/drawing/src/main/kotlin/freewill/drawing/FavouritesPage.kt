package freewill.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import freewill.contracts.Event
import freewill.contracts.Page
import freewill.contracts.Person
import freewill.contracts.View

/** The favourites as large photos, each with a button to call and one to text. Held and carried, they change places. */
@Composable
internal fun FavouritesPage(view: View, on: (Event) -> Unit) {
    val low = LocalRoom.current == Room.LOW
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!low) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Title("Favourites", Modifier.weight(1f), huge = true)
            RoundButton(Icons.gear, "Settings") { on(Event.Go(Page.SHOWN)) }
            if (LocalRoom.current != Room.WIDE) LauncherRing { on(Event.Go(Page.LAUNCHER)) }
        }
        val people = view.favourites
        if (view.contacts != null && people.isEmpty()) Text("Nobody yet. Open someone under People and tap the star.", style = Type.body, color = LocalPalette.current.soft)
        BoxWithConstraints(Modifier.weight(1f)) {
            val columns = (maxWidth / 200.dp).toInt().coerceIn(2, 4)
            val rows = ((people.size + columns - 1) / columns).coerceAtLeast(2)
            val tall = ((maxHeight - GAP * (rows - 1)) / rows).coerceIn(160.dp, 300.dp)
            var order by remember(people) { mutableStateOf(people) }
            var held by remember { mutableStateOf<Long?>(null) }
            val grid = rememberLazyGridState()
            val place = { now: List<Person> -> on(Event.Choose(view.choices.copy(order = ordered(now, view.choices.order)))) }
            val current by rememberUpdatedState(place)
            val dragging = remember(people) {
                Dragging(grid, { one, other -> order = order.carried(order.first { it.id == one }, order.first { it.id == other }) }) { key, moved -> if (moved) current(order) else held = key as Long }
            }
            LaunchedEffect(dragging.carried) { dragging.scrollAtEdges() }
            LazyVerticalGrid(GridCells.Fixed(columns), Modifier.then(dragging.follow), grid, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(GAP)) {
                itemsIndexed(order, key = { _, person -> person.id }) { at, person ->
                    val carried = dragging.carried == person.id
                    val moves = listOfNotNull(order.getOrNull(at - 1)?.let { "Move forward" to it }, order.getOrNull(at + 1)?.let { "Move back" to it }).map { (name, other) -> CustomAccessibilityAction(name) { place(order.carried(person, other)); true } }
                    Box(
                        if (carried) Modifier.zIndex(1f).graphicsLayer { val way = dragging.shift(person.id); translationX = way.x; translationY = way.y; scaleX = 1.04f; scaleY = 1.04f; alpha = .92f }
                        else Modifier.animateItem(),
                    ) {
                        FavouriteTile(person, view, Modifier.height(tall).semantics { customActions = moves }, { dragging.lift(person.id) }, on)
                        PersonMenu(person, view, held == person.id, { held = null }, on)
                    }
                }
            }
        }
    }
}

private val GAP = 14.dp

/** [people] as they are kept in order, with those of [before] who aren't on the page, such as hidden ones, after them. */
private fun ordered(people: List<Person>, before: List<Long>): List<Long> = people.map { it.entries.first().id } + before.filter { entry -> people.none { it.has(entry) } }

@Composable
private fun FavouriteTile(person: Person, view: View, modifier: Modifier, onHold: () -> Unit, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(26.dp)).combinedClickable(onClickLabel = "Open", onLongClickLabel = "More", onLongClick = onHold) { on(Event.Open(person)) }) {
            Face(person.photo, person.name, 200.dp)
            Text(person.short, Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(14.dp)).background(colours.nameBack).padding(horizontal = 12.dp, vertical = 5.dp), style = Type.heading.copy(fontSize = 15.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (view.canCall || view.canText) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (view.canCall) ReachButton(Icons.phone, "Call ${person.name}", true) { on(Event.Call(person)) }
            if (view.canText) ReachButton(Icons.text, "Text ${person.name}", false) { on(Event.Text(person)) }
        }
    }
}

@Composable
private fun RowScope.ReachButton(icon: ImageVector, named: String, strong: Boolean, onClick: () -> Unit) {
    val colours = LocalPalette.current
    Box(Modifier.weight(1f).height(48.dp).clip(ROUND).background(if (strong) colours.accent else colours.tint).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = named }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (strong) colours.onAccent else colours.ink)
    }
}

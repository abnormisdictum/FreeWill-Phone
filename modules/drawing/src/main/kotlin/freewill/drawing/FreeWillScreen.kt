package freewill.drawing

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import freewill.contracts.Choices
import freewill.contracts.Event
import freewill.contracts.Form
import freewill.contracts.Framing
import freewill.contracts.Notice
import freewill.contracts.Page
import freewill.contracts.PhoneEvent
import freewill.contracts.Sim
import freewill.contracts.nameOf
import freewill.contracts.View
import kotlinx.coroutines.delay

/** How much room the app has. It depends on the window, not on what kind of device it is. */
internal enum class Room {
    /** A phone upright: one thing at a time, and the parts of the app at the bottom. */
    NARROW,

    /** A phone sideways: two halves, and the parts at the side. */
    LOW,

    /** A tablet upright: the list beside the person, and the parts at the bottom. */
    MIDDLE,

    /** A tablet sideways: the list beside the person, and the parts at the side. */
    WIDE;

    val twoPanes get() = this == MIDDLE || this == WIDE
}

internal fun roomFor(width: Dp, height: Dp): Room = when {
    width < 560.dp -> Room.NARROW
    height < 480.dp -> Room.LOW
    width < 840.dp -> Room.MIDDLE
    else -> Room.WIDE
}

internal val LocalRoom = compositionLocalOf { Room.NARROW }

/** What is being written or moved right now. It lives above the layouts, so turning the phone loses none of it. */
internal class Drafts(val form: MutableState<Form?>, val framing: MutableState<Framing>, val search: MutableState<String?>, val typed: MutableState<String>, val sim: MutableState<Sim?>)

/** Draws [view], and nothing it isn't given; what the person does on it goes to [on]. */
@Composable
fun FreeWillScreen(view: View, photos: (String, Int) -> Bitmap?, on: (Event) -> Unit) = Themed(view, photos) {
    val drafts = Drafts(remember(view.form) { mutableStateOf(view.form) }, remember(view.picture) { mutableStateOf(Framing()) }, remember { mutableStateOf(null) }, remember(view.given) { mutableStateOf(view.given?.number.orEmpty()) }, remember(view.page) { mutableStateOf(null) })
    PageOnScreen(view, drafts, on)
    view.which?.let { WhichNumberDialog(it, on) }
    view.notice?.let { NoticeBar(it, on) }
    view.update?.let { UpdateDialog(it, on) }
}

/** The theme, the photos and the room that everything on the screen uses. */
@Composable
internal fun Themed(view: View, photos: (String, Int) -> Bitmap?, content: @Composable () -> Unit) {
    val palette = paletteOf(view.choices)
    val source = remember(view.contacts) { PhotoSource(view.contacts, photos) }
    StatusBar(palette.dark)
    MaterialTheme(scheme(palette)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(palette.ground).imePadding()) {
            CompositionLocalProvider(LocalPalette provides palette, LocalPhotos provides source, LocalRoom provides roomFor(maxWidth, maxHeight)) { content() }
        }
    }
}

@Composable
internal fun paletteOf(choices: Choices): Palette {
    val (dark, context) = isSystemInDarkTheme() to LocalContext.current
    return remember(choices.theme, choices.accent, dark) { palette(choices.theme, choices.accent, dark, context) }
}

@Composable
private fun PageOnScreen(view: View, drafts: Drafts, on: (Event) -> Unit) {
    val twoPanes = LocalRoom.current.twoPanes
    // The person's page draws its photo up to the edge, so it keeps clear of the camera and the bars itself.
    if (view.page == Page.PERSON && !twoPanes) return PersonPage(view, on)
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (view.page) {
            Page.WELCOME -> WelcomePage(on)
            Page.FAVOURITES -> Framed(view, on) { FavouritesPage(view, on) }
            Page.PEOPLE, Page.PERSON -> Framed(view, on) { if (twoPanes) PeopleAndPerson(view, drafts, on) else PeoplePage(view, drafts, on) }
            Page.RECENT -> Framed(view, on) { RecentPage(view, on) }
            Page.KEYPAD -> Framed(view, on) { KeypadPage(view, drafts, on) }
            Page.VOICEMAIL -> VoicemailPage(view, on)
            Page.SOURCES -> SourcesPage(view, on)
            Page.JOIN, Page.ADD_TO, Page.PHOTO_FOR -> ChoosePage(view, drafts, on)
            Page.SAME -> SamePage(view, on)
            Page.DOUBLES -> DoublesPage(view, on)
            Page.FORM -> FormPage(view, drafts, on)
            Page.PHOTO -> PhotoPage(view, drafts, on)
            Page.SHOWN -> ShownPage(view, on)
            Page.ACCOUNTS -> AccountsPage(view, on)
            Page.HIDDEN -> HiddenPage(view, on)
            Page.LOOK -> LookPage(view, on)
            Page.LAUNCHER -> LauncherPage(view, on)
            Page.DEEDS -> DeedsPage(view, on)
            Page.UNDO -> UndoPage(view, on)
            Page.LOG -> LogPage(view, on)
        }
    }
}

/** A main page with the parts of the app at its bottom or side. */
@Composable
private fun Framed(view: View, on: (Event) -> Unit, page: @Composable () -> Unit) {
    val room = LocalRoom.current
    if (room == Room.NARROW || room == Room.MIDDLE) Column(Modifier.fillMaxSize().padding(horizontal = if (room == Room.NARROW) 24.dp else 32.dp)) {
        Broken(view, on)
        BackToCall(view, on)
        Box(Modifier.weight(1f).padding(top = 8.dp)) { page() }
        Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 14.dp).widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(LocalPalette.current.card).padding(6.dp), Arrangement.spacedBy(4.dp)) { Parts(view, on, Modifier.weight(1f)) }
    } else Row(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = if (room == Room.LOW) 8.dp else 24.dp), Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(104.dp).fillMaxHeight().clip(RoundedCornerShape(28.dp)).background(LocalPalette.current.card).padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Parts(view, on, Modifier.fillMaxWidth())
            Box(Modifier.weight(1f))
            LauncherRing { on(Event.Go(Page.LAUNCHER)) }
        }
        Column(Modifier.weight(1f)) { Broken(view, on); BackToCall(view, on); page() }
    }
}

@Composable
private fun Parts(view: View, on: (Event) -> Unit, modifier: Modifier) {
    PartButton("Favourites", Icons.star, view.page == Page.FAVOURITES, modifier) { on(Event.Go(Page.FAVOURITES)) }
    if (view.canCall || view.canBePhoneApp) PartButton("Recent", Icons.clock, view.page == Page.RECENT, modifier) { on(Event.Go(Page.RECENT)) }
    PartButton("People", Icons.person, view.page == Page.PEOPLE || view.page == Page.PERSON, modifier) { on(Event.Go(Page.PEOPLE)) }
    if (view.canCall || view.canBePhoneApp) PartButton("Keypad", Icons.keypad, view.page == Page.KEYPAD, modifier) { on(Event.Go(Page.KEYPAD)) }
}

@Composable
private fun PartButton(name: String, icon: ImageVector, here: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colours = LocalPalette.current
    val front = if (here) colours.onAccent else colours.ink
    Column(modifier.heightIn(min = 60.dp).clip(RoundedCornerShape(20.dp)).background(if (here) colours.accent else colours.card).selectable(here, role = Role.Tab, onClick = onClick).padding(4.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(22.dp), tint = front)
        OneLine(name, Type.heading, front)
    }
}

/** The call that goes on behind this page, and the way back to it. */
@Composable
private fun BackToCall(view: View, on: (Event) -> Unit) {
    val call = view.calls.first ?: return
    WordButton("Back to the call with ${nameOf(call, view.contacts)}", Modifier.fillMaxWidth().padding(vertical = 4.dp), icon = Icons.phone, tall = 48.dp) { on(PhoneEvent.ShowCall) }
}

/** The modules that stopped working, and a way to start them again. The rest of the app goes on. */
@Composable
private fun Broken(view: View, on: (Event) -> Unit) = view.broken.forEach { name ->
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text("“$name” stopped working.", Modifier.weight(1f), style = Type.small, color = LocalPalette.current.ink)
        WordButton("Try again", weight = Weight.LINE, tall = 48.dp) { on(Event.TryAgain(name)) }
    }
}

/** Says what happened, for a while, over the bottom of the page. */
@Composable
private fun NoticeBar(notice: Notice, on: (Event) -> Unit) {
    val colours = LocalPalette.current
    LaunchedEffect(notice) { delay(if (notice.undo == null) 6_000 else 10_000); on(Event.ReadNotice) }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colours.ink).clickable(onClickLabel = "Close") { on(Event.ReadNotice) }.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            Text(notice.text, Modifier.weight(1f).padding(vertical = 8.dp), style = Type.body, color = colours.ground)
            notice.undo?.let { id -> Box(Modifier.heightIn(min = 48.dp).clip(ROUND).clickable(role = Role.Button) { on(Event.ReadNotice); on(Event.TakeBack(id)) }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text("Undo", style = Type.button, color = colours.ground) } }
        }
    }
}

@Composable
private fun WelcomePage(on: (Event) -> Unit) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
        Icon(Icons.person, null, Modifier.size(64.dp), tint = LocalPalette.current.accent)
        Title("Gjallarhorn Phone", huge = true)
        Text("It shows and changes the contacts on this phone, also those that DAVx5 syncs. They never leave the phone through this app: it has no way to the internet, except to look for a new version of itself if you turn that on.", style = Type.body, color = LocalPalette.current.soft, textAlign = TextAlign.Center)
        WordButton("Allow contacts", Modifier.fillMaxWidth()) { on(Event.Allow) }
    }
}

/** Android's own icons at the top stay readable on every theme. */
@Composable
private fun StatusBar(dark: Boolean) {
    val root = LocalView.current
    SideEffect {
        val window = (root.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, root).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
    }
}

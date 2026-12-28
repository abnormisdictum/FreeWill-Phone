package freewill.contracts

enum class Page { WELCOME, FAVOURITES, RECENT, PEOPLE, KEYPAD, VOICEMAIL, PERSON, SOURCES, JOIN, ADD_TO, PHOTO_FOR, SAME, DOUBLES, FORM, PHOTO, SHOWN, ACCOUNTS, HIDDEN, LOOK, LAUNCHER, DEEDS, UNDO, LOG }

/** Whom the list shows: those in one account, in one group, or in both. Without either it is everyone. */
data class Filter(val place: Place? = null, val group: String? = null)

/** How many people each choice of the filter would leave: the accounts within the chosen group, and the groups within the chosen account. */
data class Counts(val places: Map<Place, Int> = emptyMap(), val anyPlace: Int = 0, val groups: Map<String, Int> = emptyMap(), val anyGroup: Int = 0)

/** A card being written: of the person with [entry], or a new one that is kept in [place]. */
data class Form(
    val entry: Long? = null,
    val name: String = "",
    val details: List<Detail> = emptyList(),
    val relation: String = "",
    val groups: Set<String> = emptySet(),
    val place: Place? = null,
    /** Where the picture for a new person waits. */
    val photo: String = "",
    /** How that picture is cut out, if not like everyone's. */
    val shape: Shape? = null,
)

/** Two cards that may be one person. */
data class Match(val one: Long, val other: Long)

/** A question which of someone's numbers to use, to call or to text. */
data class WhichNumber(val person: Person, val text: Boolean)

/** A short word about what happened, perhaps with a way to take it back. */
data class Notice(val text: String, val undo: String? = null)

/** Everything there is to see. The screen draws this and nothing else. */
data class View(
    /** The pages that were opened one after another. The last is the one on the screen. */
    val trail: List<Page> = listOf(Page.PEOPLE),
    val allowed: Boolean = true,
    /** Null until they were read. */
    val contacts: Contacts? = null,
    val choices: Choices = Choices(),
    /** The people to list: those not hidden, in order. */
    val shown: List<Person> = emptyList(),
    /** The same people as in a dictionary: under which letter each of [shown] stands. */
    val letters: List<String> = emptyList(),
    /** The favourites among those not hidden, in order. */
    val favourites: List<Person> = emptyList(),
    val filter: Filter = Filter(),
    val counts: Counts = Counts(),
    /** What is written in the search, or nothing. */
    val query: String = "",
    /** The person on the screen, by one of their entries, which stays the same when cards are joined or split. */
    val person: Long? = null,
    val match: Match? = null,
    val doubles: List<Match> = emptyList(),
    val form: Form? = null,
    /** What another app sent to be added to someone, until it is clear to whom. */
    val extra: Form? = null,
    /** The picture being cut out, or nothing before one was chosen. */
    val picture: String = "",
    /** The entries of the person on the screen that have a photo, such as those of other apps. */
    val pictured: List<Entry> = emptyList(),
    /** A picture that another app sent, until it is clear whose it is. */
    val sent: String = "",
    val which: WhichNumber? = null,
    val deeds: List<Deed> = emptyList(),
    val undos: List<Undo> = emptyList(),
    val notice: Notice? = null,
    /** Whether this is the phone app that the person chose in Android, and whether it can be. */
    val isPhoneApp: Boolean = false,
    val canBePhoneApp: Boolean = false,
    /** Whether it was asked for and didn't become it. Android then may need to be told more. */
    val refused: Boolean = false,
    val sims: List<Sim> = emptyList(),
    /** The SIM that Android calls with when none is chosen; null when it asks every time. */
    val usualSim: Sim? = null,
    /** Whether Android has a page to change that. */
    val canSetSim: Boolean = false,
    /** The SIMs for which voicemail waits. */
    val voicemail: Set<Sim> = emptySet(),
    val calls: Calls = Calls(),
    /** The calls that were, the last one first. */
    val past: List<Past> = emptyList(),
    /** What another app wants to have on the keypad. */
    val given: Given? = null,
    /** Whom the number on the keypad fits. */
    val dialled: List<Dialled> = emptyList(),
    val canCall: Boolean = true,
    val canText: Boolean = true,
    val davx5: Boolean = false,
    /** A newer version of this app, while the person is asked about it. */
    val update: Update? = null,
    /** The debug log, while its page is open. */
    val log: String = "",
    /** The modules that are off after they stopped working. */
    val broken: List<String> = emptyList(),
) {
    val page get() = trail.last()
    val current get() = person?.let { contacts?.find(it) }
}

/** What the person does on the screen. */
sealed interface Event {
    data class Go(val page: Page) : Event
    data object Back : Event
    data object Allow : Event
    data class Show(val filter: Filter) : Event
    data class Search(val query: String) : Event
    data class Open(val person: Person) : Event
    data class Call(val person: Person, val number: String? = null) : Event
    data class Text(val person: Person, val number: String? = null) : Event
    /** An answer to [WhichNumber]; [always] makes it the main one. */
    data class Use(val number: Detail, val always: Boolean) : Event
    data object CloseWhich : Event
    data class MakeMain(val number: Detail) : Event
    /** Opens a detail in the app for it: an email address, a place on the map, a website. */
    data class Follow(val detail: Detail) : Event
    data class Into(val reach: Reach) : Event
    data class Favourite(val person: Person, val on: Boolean) : Event
    data class New(val form: Form = Form()) : Event
    data class Change(val person: Person) : Event
    data class Save(val form: Form) : Event
    data class Delete(val person: Person) : Event
    /** Another picture for the person on the screen, or for the new one in [form]. */
    data class Picture(val form: Form? = null) : Event
    data class PickPicture(val camera: Boolean) : Event
    data class SavePicture(val framing: Framing, val shape: Shape, val everyone: Boolean) : Event
    /** Takes the photo that [entry] has, to cut it out anew. */
    data class PictureOf(val entry: Entry) : Event
    data class RemovePicture(val person: Person) : Event
    data class Move(val person: Person, val entry: Entry, val to: Place) : Event
    data class Hide(val person: Person, val on: Boolean) : Event
    data class Share(val person: Person) : Event
    data class JoinWith(val person: Person) : Event
    data class SplitOff(val entry: Entry) : Event
    data class Compare(val match: Match) : Event
    data class Join(val match: Match) : Event
    data class KeepApart(val match: Match) : Event
    data class NewGroup(val name: String) : Event
    data class Choose(val choices: Choices) : Event
    data class TakeBack(val id: String) : Event
    data object ReadNotice : Event
    data object ClearDeeds : Event
    data object OpenDavx5 : Event
    data object LookForUpdate : Event
    data object TakeUpdate : Event
    /** Not now: also stops one that is on its way. */
    data object LeaveUpdate : Event
    data object ShareLog : Event
    data object ClearLog : Event
    data class TryAgain(val module: String) : Event
}

/** What the person does about calls, outside of a call itself. */
sealed interface PhoneEvent : Event {
    /** Asks Android to make this the phone app. */
    data object BecomePhoneApp : PhoneEvent
    /** Android's page about this app. */
    data object ShowAppInfo : PhoneEvent
    data class Type(val typed: String) : PhoneEvent
    data class Dial(val number: String, val sim: Sim? = null) : PhoneEvent
    data class CallVoicemail(val sim: Sim?) : PhoneEvent
    data class Write(val number: String) : PhoneEvent
    /** Puts a number on a card, a new one or someone's. */
    data class KeepNumber(val number: String) : PhoneEvent
    data class Forget(val calls: List<Past>) : PhoneEvent
    data object ForgetAll : PhoneEvent
    data object ShowBlocked : PhoneEvent
    /** Opens Android's page for the SIM that calls are made with. Only the person can change that, and only there. */
    data object ChangeUsualSim : PhoneEvent
    /** Goes back to the call that is going on. */
    data object ShowCall : PhoneEvent
}

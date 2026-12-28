package freewill.contracts

/** How far a call is. A call without a SIM yet waits until the person says which one. */
enum class Stage { RINGING, WHICH_SIM, CALLING, TALKING, HELD, ENDED }

/** Where the voice of the other one comes out. */
enum class Route { EAR, SPEAKER, HEADSET, BLUETOOTH }

/** A SIM, or another way that Android has to call. [id] is what [simId] makes of Android's own name for it. */
data class Sim(val id: String, val name: String)

fun simId(component: String, id: String) = component + BETWEEN + id
fun componentOf(sim: Sim) = sim.id.substringBefore(BETWEEN)
fun idOf(sim: Sim) = sim.id.substringAfter(BETWEEN)
private const val BETWEEN = "\u001f"

/**
 * One call. [number] is empty when it is withheld, and [name] is what the network says about it.
 * [since] is when they began to talk. [together] marks several calls that were made one.
 */
data class Call(
    val id: String,
    val number: String,
    val stage: Stage,
    val name: String = "",
    val sim: String = "",
    val since: Long = 0,
    val canHold: Boolean = false,
    val canText: Boolean = false,
    val canJoin: Boolean = false,
    val together: Boolean = false,
    /** Why there was no call, in Android's words, such as that the phone is in flight mode. */
    val trouble: String = "",
    /** Whether it rang until the caller gave up. */
    val missed: Boolean = false,
)

/** All calls that there are now, and how the phone sounds. */
data class Calls(val all: List<Call> = emptyList(), val muted: Boolean = false, val route: Route = Route.EAR, val routes: List<Route> = emptyList(), val sims: List<Sim> = emptyList()) {
    /** The one to show large: whoever rings, or else whoever can be heard. */
    val first get() = all.minByOrNull { it.stage }

    /** The one that waits meanwhile. */
    val second get() = all.filter { it != first }.minByOrNull { it.stage }
}

/** What the person does in a call. It takes effect at once, whatever else the app is doing. */
sealed interface Act {
    /** [loud] puts it on the speaker. */
    data class Answer(val call: String, val loud: Boolean = false) : Act

    /** Doesn't answer, and has the phone text [words], if any. */
    data class Decline(val call: String, val words: String? = null) : Act
    data class HangUp(val call: String) : Act
    data class Hold(val call: String, val on: Boolean) : Act
    data class Join(val call: String) : Act
    data class Tone(val call: String, val key: Char) : Act
    data class With(val call: String, val sim: Sim) : Act
    data class Mute(val on: Boolean) : Act
    data class Through(val route: Route) : Act
}

/** Whoever wants to know about calls. The app itself is one, as Android starts it for a call without any screen. */
interface CallListener {
    fun onCalls(calls: Calls)

    /** The ringing was silenced, by the person or by this app. */
    fun onSilenced()
    fun act(act: Act)
}

enum class How { CAME, WENT, MISSED, DECLINED }

/** A call that was. [seconds] is how long they talked, [unseen] marks a missed one that nobody looked at yet, and [sim] is the id of the SIM. */
data class Past(val id: Long, val number: String, val at: Long, val seconds: Long, val how: How, val unseen: Boolean = false, val sim: String = "")

/** Someone whose [number] fits what was typed on the keypad. */
data class Dialled(val person: Person, val number: Detail)

/** A number that another app or a card handed to the keypad. Each is one of its own, also when it is the same number again. */
class Given(val number: String)

/** The keys of a phone, with the letters on them. */
val KEYS: Map<Char, String> = linkedMapOf('1' to "", '2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '*' to "", '0' to "+", '#' to "")

/** What to call whoever is in [call]: as on their card, or as the network says, or else their number. */
fun nameOf(call: Call, contacts: Contacts?): String = if (call.together) "Several people" else contacts?.who(call.number)?.name ?: call.name.ifEmpty { call.number.ifEmpty { "Number withheld" } }

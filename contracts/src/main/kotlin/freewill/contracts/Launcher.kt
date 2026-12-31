package freewill.contracts

/** A value for a tool. All are texts, except [number]s. One that is [optional] is empty when it isn't given. */
data class Need(val name: String, val about: String, val oneOf: List<String> = emptyList(), val number: Boolean = false, val optional: Boolean = false)

/** From [since] up to, but not at, [until], in milliseconds. */
data class Span(val since: Long, val until: Long) {
    operator fun contains(moment: Long) = moment in since until until
}

/** Something the launcher can ask this app to do. */
data class Tool(
    val name: String,
    val title: String,
    val about: String,
    val needs: List<Need>,
    /** The switch that it is behind. */
    val ability: Switch,
    /** Whether it only looks. Everything else needs the person's yes each time. */
    val looks: Boolean = false,
    /** Whether something is overwritten or deleted. */
    val destroys: Boolean = false,
    /** Whether it is for the launcher itself, and never named to the agent. */
    val launcherOnly: Boolean = false,
) {
    /** Which part of the phone it belongs to. */
    val part get() = if (ability.ofCalls) "calls" else "contacts"
}

/** What the person answered when they were asked. */
enum class Said { YES, NO, NOTHING }

/** How far the person's yes to a call of a tool is. */
sealed interface Consent {
    /** The launcher asked the person itself, as it did before this app could. */
    data object Given : Consent

    /** Nobody was asked yet. The launcher can pass a question on. */
    data object Missing : Consent

    /** What the person [said] to the question with this [code]. */
    data class Answered(val code: String, val said: Said) : Consent
}

/** The launcher wants [tool] done with [values], of which something may be [wrong]. [chat] marks the chat that it comes from, if the launcher says so. */
data class Asked(val tool: Tool, val values: Map<String, String>, val consent: Consent, val wrong: String? = null, val chat: String = "")

/** What the launcher gets for something [Asked]. */
sealed interface Reply

/** The launcher is to put this [text] to the person. Their answer comes back under the [code]. */
data class Question(val code: String, val text: String) : Reply

/** What came of a tool: a sentence that can be spoken, [data] made of maps, lists, texts, numbers and yes or no, and a [code] if it failed. */
data class Outcome(val sentence: String, val data: Map<String, Any> = emptyMap(), val code: Code? = null) : Reply

/** Who answers the launcher's messages. */
fun interface Answerer {
    /** The answer to [message] from the app [caller] that runs as [uid], or null when it needs none. */
    fun answer(caller: String?, uid: Int, message: String): String?
}

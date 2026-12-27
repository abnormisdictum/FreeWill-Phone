package freewill.contracts

/** A value that a tool needs. All are texts, except [number]s. */
data class Need(val name: String, val about: String, val oneOf: List<String> = emptyList(), val number: Boolean = false)

/** Something the launcher can ask this app to do. */
data class Tool(
    val name: String,
    val title: String,
    val about: String,
    val needs: List<Need>,
    /** The switch that it is behind. */
    val ability: Ability,
    /** Whether it only looks. Everything else gets the launcher's yes first. */
    val looks: Boolean = false,
    /** Whether something is overwritten or deleted. */
    val destroys: Boolean = false,
    /** Whether it is for the launcher itself, and never named to the agent. */
    val launcherOnly: Boolean = false,
)

/** What came of a tool: a sentence that can be spoken, [data] made of maps, lists, texts, numbers and yes or no, and a [code] if it failed. */
data class Outcome(val sentence: String, val data: Map<String, Any> = emptyMap(), val code: Code? = null)

/** Who answers the launcher's messages. */
fun interface Answerer {
    /** The answer to [message] from the app [caller] that runs as [uid]. */
    fun answer(caller: String?, uid: Int, message: String): String
}

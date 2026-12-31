package freewill.contracts

/** What the launcher can be told as soon as it happens, each with a switch of its own. [uri] is its name in the messages. */
enum class News(val uri: String, val title: String) : Switch {
    RINGING("freewill://phone/ringing", "Someone calls"),
    MISSED("freewill://phone/missed", "A missed call");

    override val ofCalls get() = true
}

/** That the launcher wants to hear [of] some news, and whether it wants to hear when other news or other tools can be had. [id] is the mark it gave this, as JSON. */
data class Listening(val id: String, val of: Set<News>, val ofChoice: Boolean, val ofTools: Boolean = false)

/** Knows the news and who listens. */
interface Newsroom {
    /** The news that are switched on. */
    fun open(): Set<News>

    /** What there is to say about [news] now. */
    fun read(news: News): Map<String, String>

    /** Who listens; null is nobody. There is one listener at most. */
    var listening: Listening?
}

/** The name under which the mark of the ringing call comes with the values of a tool. Only the launcher itself can give it, never its agent. */
const val CALL_ID = "callId"

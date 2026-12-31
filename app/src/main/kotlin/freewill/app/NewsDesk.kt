package freewill.app

import freewill.announcing.LauncherLine
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Contacts
import freewill.contracts.Listening
import freewill.contracts.News
import freewill.contracts.Newsroom
import freewill.contracts.Problem
import freewill.contracts.Stage
import freewill.security.Security
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Tells the launcher that something happened, if it listens and the person allowed it. The app never waits for it, and does the same without it. */
class NewsDesk(private val modules: () -> Modules, private val door: (Boolean) -> Unit, private val now: () -> Calls) : Newsroom {
    private val sending = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** The last call that rang, and the last that was missed, with when that was. */
    @Volatile private var rang: Call? = null
    @Volatile private var missed: Pair<Call, Long>? = null

    /** The last thing of each kind in the log, so that it isn't written again each time the launcher asks. */
    private val said = ConcurrentHashMap<String, String>()

    override fun open(): Set<News> {
        val chosen = modules().choices().switches.filterIsInstance<News>().toSet()
        val open = if (chosen.isNotEmpty() && modules().telephone.use { it.isPhoneApp }) chosen else emptySet()
        noteOnce("The launcher may hear", "$open, switched on: $chosen")
        return open
    }

    override var listening: Listening?
        get() = modules().line.use { it.listening }
        set(value) {
            modules().line.use { it.listening = value }
            noteOnce("The launcher listens", value?.let { "for ${it.of}" } ?: "no more")
        }

    private fun noteOnce(what: String, now: String) { if (said.put(what, now) != now) modules().note("$what: $now") }

    override fun read(news: News): Map<String, String> {
        val (whole, open) = contacts()
        val told = modules().newsTelling.use { telling ->
            when (news) {
                News.RINGING -> rang.let { call -> telling.ringing(call, call != null && rings(call.id), whole, open) }
                News.MISSED -> missed.let { telling.missed(it?.first, it?.second ?: 0, whole, open) }
            }
        }
        note(news, told)
        modules().note("The launcher asked about $news: ${told["state"] ?: "missed"}, with a name: ${told.getValue("name").isNotEmpty()}")
        return told
    }

    /** Whether the call with this [id] rings now. */
    fun rings(id: String) = now().all.any { it.id == id && it.stage == Stage.RINGING }

    /** All contacts, and those that the launcher may know. Without them, everyone who calls is "Someone". */
    private fun contacts(): Pair<Contacts?, Contacts?> = try {
        modules().contacts.use { it.read() }.let { it to Security.forLauncher(it, modules().choices()) }
    } catch (_: Problem) {
        null to null
    }

    private fun note(news: News, told: Map<String, String>) {
        val name = told.getValue("name")
        if (name.isEmpty() || told["state"] == "over") return
        try { modules().diary.use { it.note(if (news == News.RINGING) "Heard who calls" else "Heard whom you missed", name) } } catch (_: Problem) { }
    }

    /** The calls are other ones now than [before]. */
    fun changed(before: Calls, after: Calls) {
        val (old, new) = ringing(before) to ringing(after)
        if (new != null) rang = new
        if (old?.id != new?.id) tell(News.RINGING, if (new != null) "It rings" else "It rings no more")
        after.all.find { it.missed && before.all.none { known -> known.id == it.id && known.missed } }?.let { missed = it to System.currentTimeMillis(); tell(News.MISSED, "A call was missed") }
    }

    private fun ringing(calls: Calls) = calls.all.find { it.stage == Stage.RINGING }

    /** Tells the launcher about [news], and leaves in the log that [what] happened and whether it was told. */
    private fun tell(news: News, what: String) = later {
        val listening = listening
        val why = when {
            news !in open() -> "that is off here"
            listening == null -> "it hasn't asked to hear anything"
            news !in listening.of -> "it hasn't asked to hear this"
            else -> send(modules().mcp.use { it.changed(listening, news) })
        }
        modules().note("$what. " + if (why == null) "The launcher was told" else "The launcher wasn't told: $why")
    }

    /**
     * Something that the person set may be another way now: what the launcher may do or hear here. It is told so, and its door is
     * open while it may do anything at all. The last news go out before the door shuts, and nothing works behind it meanwhile.
     */
    fun settled() = later {
        val mayDo = modules().choices().switches.isNotEmpty()
        if (mayDo) door(true)
        quietly { tellTools() }
        quietly { tellChoice() }
        if (!mayDo) door(false)
    }

    private fun tellTools() {
        if (!modules().line.use { it.isOther("tools", modules().mcp.use { mcp -> mcp.offer() }) }) return
        val listening = listening
        val why = if (listening?.ofTools != true) "it doesn't want to hear that" else send(modules().mcp.use { it.toolsChanged(listening) })
        noteTold("The launcher has other tools now", why)
    }

    /** A launcher that doesn't listen yet is told too, so that it asks at once. */
    private fun tellChoice() {
        val news = open()
        if (!modules().line.use { it.isOther("news", "$news") }) return
        val listening = listening
        val why = if (listening?.ofChoice == false) "it doesn't want to hear that" else send(modules().mcp.use { it.choiceChanged(listening) })
        noteTold("The launcher may hear $news now", why)
    }

    private fun noteTold(what: String, whyNot: String?) = modules().note("$what. " + if (whyNot == null) "It was told" else "It wasn't told: $whyNot")

    /** Hands [message] to the launcher. Gives why that couldn't be done, or null when it was. */
    private fun send(message: String): String? {
        if (!modules().security.use { it.isLaunchers(LauncherLine.DOOR) }) return "its door for news is closed, or it isn't the real launcher"
        modules().line.use { it.send(message) }
        return null
    }

    private fun later(job: () -> Unit) { sending.launch { quietly(job) } }

    /** Whatever goes wrong with the launcher is no matter of the person's. */
    private inline fun quietly(job: () -> Unit) = try {
        job()
    } catch (fault: Exception) {
        modules().note("The launcher couldn't be told", fault)
    }
}

package freewill.app

import freewill.announcing.LauncherLine
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Choices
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

/** Tells the launcher that something happened, if it listens and the person allowed it. The app never waits for it, and does the same without it. */
class NewsDesk(private val modules: () -> Modules, private val now: () -> Calls) : Newsroom {
    private val sending = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** The last call that rang, and the last that was missed, with when that was. */
    @Volatile private var rang: Call? = null
    @Volatile private var missed: Pair<Call, Long>? = null

    override fun open(): Set<News> = modules().choices().news.let { news -> if (news.isNotEmpty() && modules().telephone.use { it.isPhoneApp }) news else emptySet() }

    override var listening: Listening?
        get() = modules().line.use { it.listening }
        set(value) = modules().line.use { it.listening = value }

    override fun read(news: News): Map<String, String> {
        val (whole, open) = contacts()
        val told = modules().newsTelling.use { telling ->
            when (news) {
                News.RINGING -> rang.let { call -> telling.ringing(call, call != null && rings(call.id), whole, open) }
                News.MISSED -> missed.let { telling.missed(it?.first, it?.second ?: 0, whole, open) }
            }
        }
        note(news, told)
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
        if (old?.id != new?.id) tell(News.RINGING)
        after.all.find { it.missed && before.all.none { known -> known.id == it.id && known.missed } }?.let { missed = it to System.currentTimeMillis(); tell(News.MISSED) }
    }

    private fun ringing(calls: Calls) = calls.all.find { it.stage == Stage.RINGING }

    private fun tell(news: News) = send { listening -> if (news in listening.of && news in open()) modules().mcp.use { it.changed(listening, news) } else null }

    /** The person changed what the launcher may hear. Once it may do nothing here at all, nobody listens any more. */
    fun chosen(before: Choices, after: Choices) {
        if (after.news.isEmpty() && after.abilities.isEmpty()) sending.launch { quietly { listening = null } }
        else if (before.news != after.news) send { listening -> if (listening.ofChoice) modules().mcp.use { it.choiceChanged(listening) } else null }
    }

    private fun send(message: (Listening) -> String?) {
        sending.launch {
            quietly {
                val words = listening?.let(message) ?: return@quietly
                if (modules().security.use { it.isLaunchers(LauncherLine.DOOR) }) { modules().line.use { it.send(words) }; modules().detail("Told the launcher") }
            }
        }
    }

    /** Whatever goes wrong with the launcher is no matter of the person's. */
    private inline fun quietly(job: () -> Unit) = try {
        job()
    } catch (fault: Exception) {
        modules().detail("The launcher wasn't told: ${fault.javaClass.name}")
    }
}

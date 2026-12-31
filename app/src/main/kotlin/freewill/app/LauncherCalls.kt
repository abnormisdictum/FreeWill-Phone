package freewill.app

import freewill.contracts.Ability
import freewill.contracts.Act
import freewill.contracts.CALL_ID
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Kind
import freewill.contracts.Outcome
import freewill.contracts.Past
import freewill.contracts.Problem
import freewill.contracts.Sim
import freewill.contracts.Span
import freewill.contracts.Stage
import freewill.contracts.Tool
import freewill.contracts.same
import freewill.security.Security
import freewill.tools.Asking

/** Plans for the launcher what has to do with calls. [LauncherDesk] has checked before that it may. [now] are the calls that go on. */
class LauncherCalls(private val modules: () -> Modules, private val now: () -> Calls) {

    /** What [tool] will do. What else is in the contacts is only told if the launcher [mayRead] them. */
    fun plan(tool: Tool, values: Map<String, String>, mayRead: Boolean): Plan = when (tool.name) {
        "missed_calls" -> past("missed", "", "", "")
        "recent_calls" -> past(values.getValue("kind"), values.getValue("person"), values.getValue("since"), values.getValue("until"))
        "list_sims" -> Plan { sims() }
        "call" -> call(values.getValue("person"), simCalled(values["sim"].orEmpty()), values["speaker"] == "yes", mayRead)
        "call_voicemail" -> voicemail(simCalled(values["sim"].orEmpty()))
        "pause_ringing" -> pause(ringing(values[CALL_ID]))
        "answer_call" -> answer(ringing(values[CALL_ID]), values["speaker"] == "yes")
        "end_call" -> hangUp()
        "decline_call" -> decline(ringing(values[CALL_ID]), values.getValue("message"))
        "block_number" -> block(values.getValue("number"), values.getValue("what") == "block")
        else -> throw Problem("Gjallarhorn Phone can't do that.")
    }

    // The calls that were.

    /** The calls of a [kind], with whoever is [said], from [since] to [until], but never further back than the launcher may look. */
    private fun past(kind: String, said: String, since: String, until: String): Plan {
        val moment = System.currentTimeMillis()
        val span = modules().times.use { it.span(since, until, moment) }
        return Plan { past(kind, said, span, moment) }
    }

    private fun past(kind: String, said: String, span: Span, moment: Long): Outcome {
        val (whole, choices) = modules().contacts.use { it.read() } to modules().choices()
        val open = Security.forLauncher(whole, choices)
        val isMeant = whoIsMeant(said, open)
        val calls = modules().callPicking.use { it.pick(modules().log.use { log -> log.read() }, kind, span, choices.callDays, moment) { call -> whole.who(call.number)?.let(choices::isSecret) == true } }.filter(isMeant)
        val sims = if (Ability.SIMS in choices.abilities || kind == "missed") modules().telephone.use { it.sims() } else emptyList()
        return modules().callTelling.use { it.calls(calls, kind.takeIf { it != "all" }.orEmpty(), sims, moment) { number -> open.who(number)?.name } }
    }

    /** Tells which calls are with whoever is [said]: everyone when nobody is. */
    private fun whoIsMeant(said: String, open: Contacts): (Past) -> Boolean {
        if (said.isBlank()) return { true }
        if (isNumber(said)) return { same(Kind.NUMBER, it.number, said) }
        val people = modules().finding.use { it.find(said, open.people) }.ifEmpty { throw Problem("There is nobody like “$said” in the contacts.", Code.NOT_FOUND) }
        return { call -> people.any { person -> person.numbers.any { same(Kind.NUMBER, it.value, call.number) } } }
    }

    private fun sims(): Outcome {
        val (sims, usual) = modules().telephone.use { it.sims() to it.usualSim() }
        return modules().callTelling.use { it.sims(sims, usual) }
    }

    // Calling.

    private fun call(said: String, sim: Sim?, speaker: Boolean, mayRead: Boolean): Plan {
        val (name, number) = whomToCall(said, mayRead)
        return Plan(modules().asking.use { it.call(name, number, sim?.name, speaker) }) { call(name, number, sim, speaker) }
    }

    private fun call(name: String, number: String, sim: Sim?, speaker: Boolean): Outcome {
        val asks = sim == null && modules().telephone.use { it.sims().size > 1 && it.usualSim() == null }
        val hints = hints()
        modules().telephone.use { it.call(number, sim, speaker) }
        return Outcome("Calling ${listOf(name, number).filter(String::isNotEmpty).joinToString(", ")}${with(sim)}." + (if (asks) " Choose the SIM on the screen." else "") + hints)
    }

    private fun voicemail(sim: Sim?) = Plan(modules().asking.use { it.voicemail(sim?.name) }) {
        val hints = hints()
        modules().telephone.use { it.callVoicemail(sim) }
        Outcome("Calling your voicemail${with(sim)}.$hints")
    }

    /** What may keep a new call from working. It is looked up before that call is there itself. */
    private fun hints() = modules().callTelling.use { telling -> telling.hints(modules().telephone.use { it.isInFlightMode }, now().all.any { it.stage != Stage.ENDED }) }

    /** The name and the number of whoever is [said]. Nobody is called while it isn't clear who or where. */
    private fun whomToCall(said: String, mayRead: Boolean): Pair<String, String> {
        val open = open()
        if (isNumber(said)) return open.who(said)?.name.orEmpty() to modules().dialling.use { it.plain(said) }
        val found = modules().finding.use { it.find(said, open.people, bySound = false) }
        val mayLook = mayRead && Ability.FIND in modules().choices().abilities
        val person = modules().dialling.use { it.person(said, found, mayLook) }
        return person.name to modules().dialling.use { it.plain(it.number(person, mayLook)) }
    }

    /** The SIM that is [called] so; null when none is named. */
    private fun simCalled(called: String): Sim? {
        if (called.isBlank()) return null
        val sims = modules().telephone.use { it.sims() }
        return sims.find { it.name.equals(called.trim(), ignoreCase = true) } ?: sims.singleOrNull { it.name.contains(called.trim(), ignoreCase = true) }
            ?: throw Problem("There is no SIM called “$called”. There is ${sims.joinToString(" and ") { it.name }.ifEmpty { "none" }}.", Code.BAD_REQUEST)
    }

    private fun with(sim: Sim?) = sim?.let { " with ${it.name}" }.orEmpty()

    // In a call.

    /**
     * Whether [tool] is what the person just told the launcher to do with a ringing call: to pause, answer or decline the one that
     * the launcher names by its mark. That works on a locked phone too, and needs no other yes. If the call doesn't ring any more, [ringing] refuses.
     * Words to be sent are another matter.
     */
    fun isForRinging(tool: Tool, values: Map<String, String>): Boolean =
        !values[CALL_ID].isNullOrEmpty() && (tool.name == "answer_call" || tool.name == "pause_ringing" || tool.name == "decline_call" && values["message"].isNullOrBlank())

    /** The call that rings now. It must be the one with this [mark], if there is one. */
    private fun ringing(mark: String?): Call {
        val rings = now().all.filter { it.stage == Stage.RINGING }
        return if (mark == null) rings.firstOrNull() ?: throw Problem("Nobody is calling now.", Code.NOT_FOUND)
        else rings.find { it.id == mark } ?: throw Problem("That call no longer rings.", Code.CHANGED)
    }

    private fun pause(call: Call) = Plan { Outcome(if (modules().ringing.use { it.pause(call.id, call.number) }) "The ringing is paused." else "The ringing wasn't paused: the phone rings without a sound, or it was paused long enough.") }

    private fun answer(call: Call, speaker: Boolean) = Plan(modules().asking.use { it.answer(known(call), speaker) }) {
        act(Act.Answer(call.id, speaker))
        Outcome("You are talking to ${nameOf(call)}.")
    }

    /** Hangs up on whoever can be heard, or else on whoever is on hold. */
    private fun hangUp(): Plan {
        val call = now().all.filter { it.stage != Stage.ENDED && it.stage != Stage.RINGING }.minByOrNull { it.stage }
            ?: throw Problem(if (now().all.any { it.stage == Stage.RINGING }) "The call only rings. Use decline_call." else "There is no call now.", Code.NOT_FOUND)
        return Plan(modules().asking.use { it.hangUp(known(call)) }) {
            act(Act.HangUp(call.id))
            Outcome("The call with ${nameOf(call)} is over.")
        }
    }

    private fun decline(call: Call, said: String): Plan {
        val words = Asking.plain(said, lines = true) // what is sent is what the person reads in the question
        if (words.isNotEmpty() && !call.canText) throw Problem("${nameOf(call)} can't be sent a text.")
        return Plan(modules().asking.use { it.decline(known(call), words) }) {
            act(Act.Decline(call.id, words.ifEmpty { null }))
            Outcome("The call from ${nameOf(call)} is declined" + if (words.isEmpty()) "." else ", with the text “$words”.")
        }
    }

    private fun act(act: Act) = modules().telephone.use { it.act(act) }

    /** Whom the launcher may name for this [call]; null when the number is withheld. */
    private fun known(call: Call): String? = open().who(call.number)?.name ?: call.number.ifEmpty { null }
    private fun nameOf(call: Call) = known(call) ?: "a hidden number"

    // Blocking.

    private fun block(said: String, on: Boolean): Plan {
        if (!isNumber(said)) throw Problem("That isn't a phone number.", Code.BAD_REQUEST)
        val number = modules().dialling.use { it.plain(said) }
        val blocked = modules().blocking.use { it.isBlocked(number) }
        if (blocked == on) return Plan { Outcome(if (on) "$number is blocked already." else "$number isn't blocked.") }
        return Plan(modules().asking.use { it.block(open().who(number)?.name.orEmpty(), number, on) }) {
            modules().blocking.use { if (on) it.block(number) else it.unblock(number) }
            Outcome(if (on) "$number is blocked, for calls and texts." else "$number isn't blocked any more.")
        }
    }

    /** The contacts as the launcher may see them, as they are at this moment. */
    private fun open(): Contacts = Security.forLauncher(modules().contacts.use { it.read() }, modules().choices())

    private fun isNumber(said: String) = modules().dialling.use { it.isNumber(said) }
}

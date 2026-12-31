package freewill.app

import freewill.contracts.AskToRead
import freewill.contracts.Asked
import freewill.contracts.Choices
import freewill.contracts.Code
import freewill.contracts.Consent
import freewill.contracts.Outcome
import freewill.contracts.Problem
import freewill.contracts.Question
import freewill.contracts.Reply
import freewill.contracts.Said
import freewill.contracts.Theme
import freewill.contracts.Tool

/**
 * Decides whether something is done for Alfodr Launcher. The order of the checks is that of the link's description, 14.4: what is
 * switched off is refused before anything else is said about it, and the person is never asked about what can't work.
 * [changed] is told when the choices are others now.
 */
class LauncherDesk(private val modules: () -> Modules, private val people: LauncherPeople, private val calls: LauncherCalls, private val notes: LauncherNotes, private val changed: (Choices) -> Unit) {

    /** Does what is [asked], or gives the question that the person has to answer first. */
    fun answer(asked: Asked): Reply {
        val reply = try {
            checked(asked)
        } catch (problem: Problem) {
            Outcome(problem.message, code = problem.code)
        }
        notes.note(asked, reply)
        return reply
    }

    private fun checked(asked: Asked): Reply {
        val agreed = (asked.consent as? Consent.Answered)?.let { agreed(asked, it) }
        checkAllowed(asked)
        val plan = plan(asked)
        val question = if (asked.tool.looks) modules().asking.use { if (inChat(asked)) it.readAll(asked.tool.part) else it.read(asked.tool.name, asked.values) } else plan.question
        if (agreed != null && agreed != question) throw Problem("It is no longer what the user said yes to. Nothing was done. Look it up again.", Code.CHANGED)
        if (agreed == null && question != null && needsYes(asked)) return Question(modules().codes.use { it.make(asked.tool.name, asked.values, question) }, question)
        if (agreed != null && asked.tool.looks && inChat(asked)) modules().readers.use { it.allow(asked.chat, asked.tool.part) }
        return plan.act()
    }

    /** The question that the person said yes to. The code is used up here, whatever they said. */
    private fun agreed(asked: Asked, answered: Consent.Answered): String {
        val question = modules().codes.use { it.take(answered.code, asked.tool.name, asked.values) } ?: throw Problem("That yes is no longer valid. Nothing was done now. Tell the user.", Code.EXPIRED)
        return when (answered.said) {
            Said.YES -> question
            Said.NO -> throw Problem("The user said no. Nothing was done. Do not ask again unless the user brings it up.", Code.DECLINED)
            Said.NOTHING -> throw Problem("The user did not answer. Nothing was done. Do not try again by yourself.", Code.NO_ANSWER)
        }
    }

    private fun checkAllowed(asked: Asked) {
        val tool = asked.tool
        if (tool.ability !in modules().choices().switches) throw denied(tool.title)
        if (modules().security.use { it.isLocked } && !calls.isForRinging(tool, asked.values)) throw Problem("Unlock your phone first.", Code.LOCKED)
        if (tool.ability.ofCalls && !modules().telephone.use { it.isPhoneApp }) throw Problem("Make Gjallarhorn Phone your phone app first.", Code.NO_ACCESS)
        asked.wrong?.let { throw Problem(it, Code.BAD_REQUEST) }
    }

    private fun needsYes(asked: Asked): Boolean = when {
        asked.consent == Consent.Given || asked.tool.launcherOnly -> false
        asked.tool.looks -> !mayRead(asked, asked.tool.part)
        else -> !calls.isForRinging(asked.tool, asked.values)
    }

    /** Whether the person lets the assistant read a [part] without another question. */
    private fun mayRead(asked: Asked, part: String): Boolean = asked.consent == Consent.Given || modules().choices().askToRead == AskToRead.NEVER || inChat(asked) && modules().readers.use { it.may(asked.chat, part) }

    /** Whether one yes to reading is for the whole chat. */
    private fun inChat(asked: Asked) = asked.chat.isNotEmpty() && modules().choices().askToRead == AskToRead.ONCE_PER_CHAT

    private fun plan(asked: Asked): Plan = when {
        asked.tool.name == "set_theme" -> Plan { theme(asked.values.getValue("theme")) }
        asked.tool.ability.ofCalls -> calls.plan(asked.tool, asked.values, mayRead(asked, "contacts"))
        else -> people.plan(asked.tool, asked.values)
    }

    private fun theme(name: String): Outcome {
        val choices = modules().choices().copy(theme = Theme.valueOf(name.uppercase()))
        modules().settings.use { it.write(choices) }
        changed(choices)
        return Outcome("Gjallarhorn Phone has the theme $name now.")
    }
}

/** What to say when the person has switched off [what]. It is said so that an agent doesn't look for a way around it. */
fun denied(what: String) = Problem("Access denied. The user has switched off “$what” in Gjallarhorn Phone. Do not try again or look for another way. Tell the user.", Code.OFF)

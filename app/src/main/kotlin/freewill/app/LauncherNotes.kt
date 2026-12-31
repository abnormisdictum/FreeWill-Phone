package freewill.app

import freewill.contracts.Ability
import freewill.contracts.Asked
import freewill.contracts.Code
import freewill.contracts.Consent
import freewill.contracts.News
import freewill.contracts.Outcome
import freewill.contracts.Problem
import freewill.contracts.Question
import freewill.contracts.Reply
import freewill.contracts.Tool

/** Notes what the launcher asked and what came of it: in "What it did" for the person, and without any names in the debug log. */
class LauncherNotes(private val modules: () -> Modules) {

    fun note(asked: Asked, reply: Reply) {
        log(asked, reply)
        if (asked.tool.ability == Ability.THEME) return
        try {
            modules().diary.use { if (reply is Question) it.note("Asked you, ${short(reply.code)}", reply.text.take(MOST_LETTERS)) else it.note(titleOf(asked.tool, asked.values), resultOf(asked, reply as Outcome).take(MOST_LETTERS)) }
        } catch (_: Problem) {
            // What was done is done. The launcher must hear so, even when no note of it could be kept.
        }
    }

    private fun log(asked: Asked, reply: Reply) {
        val answer = (asked.consent as? Consent.Answered)?.let { ", ${short(it.code)}: ${it.said}" }.orEmpty()
        val what = "The launcher's ${asked.tool.name}$answer"
        when {
            reply is Question -> modules().note("$what waits for a yes, ${short(reply.code)}")
            reply is Outcome && reply.code != null -> modules().note("$what failed: ${reply.code}" + if (reply.code == Code.BAD_REQUEST && asked.wrong != null) ". ${asked.wrong}" else "")
            answer.isNotEmpty() || asked.tool.ability.ofCalls -> modules().note("$what is done")
            else -> modules().detail("$what is done")
        }
    }

    /** What came of it, as the person reads it. The sentences for the agent aren't always for them. */
    private fun resultOf(asked: Asked, outcome: Outcome): String {
        val code = (asked.consent as? Consent.Answered)?.let { short(it.code) }
        return when (outcome.code) {
            Code.DECLINED -> "You said no, $code. Nothing was done."
            Code.NO_ANSWER -> "You didn’t answer, $code. Nothing was done."
            Code.EXPIRED -> "The code $code isn’t valid any more. Nothing was done."
            Code.OFF -> "Refused: it is switched off."
            null -> before(asked, code) + outcome.sentence
            else -> (if (code == null) "" else "You said yes, $code. ") + "Refused: ${outcome.sentence}"
        }
    }

    private fun before(asked: Asked, code: String?) = when {
        code != null -> "You said yes, $code. "
        asked.consent == Consent.Given && !asked.tool.looks && asked.tool.ability !in WHEN_SAID -> "After your yes: "
        else -> ""
    }

    private fun titleOf(tool: Tool, values: Map<String, String>) = when (tool.name) {
        "missed_calls" -> "See your missed calls"
        "recent_calls" -> "See your call history" + values["person"].orEmpty().let { if (it.isEmpty()) "" else ", for “$it”" }
        "list_sims" -> "See your SIM cards"
        "call" -> "Call ${values["person"]}"
        "call_voicemail" -> "Call your voicemail"
        "answer_call" -> "Answer a call"
        "pause_ringing" -> "Pause the ringing"
        "end_call" -> "Hang up"
        "decline_call" -> "Decline a call" + values["message"].orEmpty().let { if (it.isEmpty()) "" else ", with “$it”" }
        "block_number" -> "${if (values["what"] == "block") "Block" else "Unblock"} ${values["number"]}"
        "find_contact" -> "Look for “${values["person"]}”"
        "find_doubles" -> "Look for doubles"
        "upcoming_birthdays" -> "Look for birthdays"
        "add_contact" -> "Add ${values["name"]}"
        "change_contact" -> "Change ${values["person"]}"
        "undo_change" -> "Undo: ${values["what"]}"
        "join_contacts" -> "Join ${values["person"]} and ${values["other"]}"
        "delete_contact" -> "Delete ${values["person"]}"
        else -> tool.title
    }.take(MOST_LETTERS)

    /** As much of a code as is enough to find it again in the launcher's log. */
    private fun short(code: String) = code.take(8)

    private companion object {
        const val MOST_LETTERS = 300

        /** What the person says while a call waits is the yes itself. */
        val WHEN_SAID = setOf(Ability.ANSWER, Ability.HANG_UP, News.RINGING)
    }
}

package freewill.app

import freewill.contracts.Ability
import freewill.contracts.Choices
import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.News
import freewill.contracts.Outcome
import freewill.contracts.Problem
import freewill.contracts.Theme
import freewill.contracts.Tool
import freewill.security.Security
import java.time.LocalDate

/** Serves Alfodr Launcher: it checks what may be done, has the modules do it, and notes it. [changed] is told when the choices are others now. */
class LauncherDesk(private val modules: () -> Modules, private val changer: () -> Changer, private val calls: LauncherCalls, private val changed: (Choices) -> Unit) {

    /** Does what [tool] is for. What the launcher asked is noted either way. */
    fun run(tool: Tool, values: Map<String, String>): Outcome {
        val outcome = try {
            allowed(tool, values)
            work(tool, values)
        } catch (problem: Problem) {
            Outcome(problem.message, code = problem.code)
        }
        if (tool.ability != Ability.THEME) note(tool, values, outcome)
        if (outcome.code != null) modules().note("The launcher's ${tool.name} failed: ${outcome.code}") else "The launcher's ${tool.name} is done".let { if (tool.ability.ofCalls) modules().note(it) else modules().detail(it) }
        return outcome
    }

    private fun allowed(tool: Tool, values: Map<String, String>) {
        if (modules().security.use { it.isLocked } && !calls.worksLocked(tool, values)) throw Problem("Unlock your phone first.", Code.LOCKED)
        if (tool.ability !in modules().choices().switches) throw Problem("“${tool.title}” is switched off in Gjallarhorn Phone.", Code.OFF)
        if (tool.ability.ofCalls && !modules().telephone.use { it.isPhoneApp }) throw Problem("Make Gjallarhorn Phone your phone app first.", Code.NO_ACCESS)
    }

    private fun work(tool: Tool, values: Map<String, String>): Outcome = if (tool.ability.ofCalls) calls.work(tool, values) else when (tool.name) {
        "find_contact" -> find(values.getValue("person"))
        "find_doubles" -> open().let { open -> modules().telling.use { it.doubles(modules().finding.use { finding -> finding.doubles(open, open.people) }, open) } }
        "upcoming_birthdays" -> open().let { open -> modules().telling.use { it.birthdays(values.getValue("days").toInt(), open.people, LocalDate.now()) } }
        "add_contact" -> add(values)
        "change_contact" -> change(values)
        "undo_change" -> Outcome("Undone: ${changer().takeBack(values.getValue("undo_id"))}.")
        "join_contacts" -> join(values)
        "delete_contact" -> delete(values)
        "set_theme" -> theme(values.getValue("theme"))
        else -> throw Problem("Gjallarhorn Phone can't do that.")
    }

    /** The contacts as the launcher may see them, as they are at this moment. */
    private fun open(): Contacts = Security.forLauncher(modules().contacts.use { it.read() }, modules().choices())

    private fun find(said: String): Outcome {
        val open = open()
        val found = modules().finding.use { it.find(said, open.people) }
        return modules().telling.use { it.people(said, found, open, modules().choices().abilities) }
    }

    private fun add(values: Map<String, String>): Outcome {
        val choices = modules().choices()
        val offered = open().accounts.filter { it.own && it.place in choices.launcherIn }
        val wanted = values.getValue("account")
        val account = (if (wanted.isEmpty()) offered.find { it.place == choices.newIn } ?: offered.firstOrNull() else offered.find { it.label.equals(wanted, ignoreCase = true) })
            ?: throw Problem("The launcher may not use ${wanted.ifEmpty { "any account" }} in Gjallarhorn Phone.", if (wanted.isEmpty()) Code.OFF else Code.BAD_REQUEST)
        val details = listOf(Detail(Kind.NUMBER, values.getValue("number"), "Mobile"), Detail(Kind.EMAIL, values.getValue("email"), "Home")).filter { it.value.isNotBlank() }
        val added = changer().add(Form(name = values.getValue("name"), details = details), account.place)
        return Outcome("${values.getValue("name").trim()} is in ${account.label} now.", mapOf("undo_id" to added.undo, "id" to "${added.entry}"))
    }

    private fun change(values: Map<String, String>): Outcome {
        val open = open()
        val person = modules().telling.use { it.person(values.getValue("person_id"), values.getValue("person"), open) }
        val form = modules().telling.use { it.changed(modules().editing.use { editing -> editing.form(person, open) }, person, values.getValue("field"), values.getValue("old"), values.getValue("new")) }
        val undo = changer().change(person, open, form) ?: return Outcome("That is how it was already.")
        val new = values.getValue("new")
        return Outcome(if (new.isBlank()) "${person.name}’s ${values["field"]} is gone." else "${person.name}’s ${values["field"]} is now $new.", mapOf("undo_id" to undo))
    }

    private fun join(values: Map<String, String>): Outcome {
        val open = open()
        val one = modules().telling.use { it.person(values.getValue("person_id"), values.getValue("person"), open) }
        val other = modules().telling.use { it.person(values.getValue("other_id"), values.getValue("other"), open) }
        if (one.id == other.id) throw Problem("They are one card already.", Code.BAD_REQUEST)
        return Outcome("${one.name} and ${other.name} are one card now.", mapOf("undo_id" to changer().join(one, other)))
    }

    private fun delete(values: Map<String, String>): Outcome {
        val open = open()
        val person = modules().telling.use { it.person(values.getValue("person_id"), values.getValue("person"), open) }
        return Outcome("${person.name} is deleted. You can undo it for 30 days.", mapOf("undo_id" to changer().delete(person, open)))
    }

    private fun theme(name: String): Outcome {
        val choices = modules().choices().copy(theme = Theme.valueOf(name.uppercase()))
        modules().settings.use { it.write(choices) }
        changed(choices)
        return Outcome("Gjallarhorn Phone has the theme $name now.")
    }

    private fun note(tool: Tool, values: Map<String, String>, outcome: Outcome) {
        val result = if (outcome.code != null) "Refused: ${outcome.sentence}" else if (tool.looks || tool.ability in WHEN_SAID) outcome.sentence else "After your yes: ${outcome.sentence}"
        try {
            modules().diary.use { it.note(asked(tool, values), result.take(MOST_LETTERS)) }
        } catch (_: Problem) {
            // What was done is done. The launcher must hear so, even when no note of it could be kept.
        }
    }

    private fun asked(tool: Tool, values: Map<String, String>) = when (tool.name) {
        "missed_calls" -> "Saw your missed calls"
        "recent_calls" -> "Saw your call history" + values["person"].orEmpty().let { if (it.isEmpty()) "" else ", for “$it”" }
        "list_sims" -> "Saw your SIM cards"
        "call" -> "Call ${values["person"]}"
        "call_voicemail" -> "Call your voicemail"
        "answer_call" -> "Answer a call"
        "pause_ringing" -> "Paused the ringing"
        "end_call" -> "Hang up"
        "decline_call" -> "Decline a call" + values["message"].orEmpty().let { if (it.isEmpty()) "" else ", with “$it”" }
        "block_number" -> "${if (values["what"] == "block") "Block" else "Unblock"} ${values["number"]}"
        "find_contact" -> "Looked for “${values["person"]}”"
        "find_doubles" -> "Looked for doubles"
        "upcoming_birthdays" -> "Looked for birthdays"
        "add_contact" -> "Add ${values["name"]}"
        "change_contact" -> "Change ${values["person"]}"
        "undo_change" -> "Undo: ${values["what"]}"
        "join_contacts" -> "Join ${values["person"]} and ${values["other"]}"
        "delete_contact" -> "Delete ${values["person"]}"
        else -> tool.title
    }.take(MOST_LETTERS)

    private companion object {
        const val MOST_LETTERS = 300

        /** What the person says while a call waits is the yes itself. */
        val WHEN_SAID = setOf(Ability.ANSWER, Ability.HANG_UP, News.RINGING)
    }
}

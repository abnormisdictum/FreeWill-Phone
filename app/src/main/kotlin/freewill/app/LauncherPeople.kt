package freewill.app

import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.Outcome
import freewill.contracts.Person
import freewill.contracts.Problem
import freewill.contracts.Tool
import freewill.security.Security
import java.time.LocalDate

/** Plans for the launcher what has to do with people. [LauncherDesk] has checked before that it may. */
class LauncherPeople(private val modules: () -> Modules, private val changer: () -> Changer) {

    fun plan(tool: Tool, values: Map<String, String>): Plan = when (tool.name) {
        "find_contact" -> Plan { find(values.getValue("person")) }
        "find_doubles" -> Plan { open().let { open -> modules().telling.use { it.doubles(modules().finding.use { finding -> finding.doubles(open, open.people) }, open) } } }
        "upcoming_birthdays" -> Plan { modules().telling.use { it.birthdays(values.getValue("days").toInt(), open().people, LocalDate.now()) } }
        "add_contact" -> add(values)
        "change_contact" -> change(values)
        "undo_change" -> undo(values.getValue("undo_id"))
        "join_contacts" -> join(values)
        "delete_contact" -> delete(values)
        else -> throw Problem("Gjallarhorn Phone can't do that.")
    }

    /** The contacts as the launcher may see them, as they are at this moment. */
    private fun open(): Contacts = Security.forLauncher(modules().contacts.use { it.read() }, modules().choices())

    /** The person with the id in [idIn], who must have the name in [nameIn]. */
    private fun person(values: Map<String, String>, idIn: String, nameIn: String, open: Contacts): Person = modules().telling.use { it.person(values.getValue(idIn), values.getValue(nameIn), open) }

    private fun find(said: String): Outcome {
        val open = open()
        val found = modules().finding.use { it.find(said, open.people) }
        return modules().telling.use { it.people(said, found, open, modules().choices().abilities) }
    }

    private fun add(values: Map<String, String>): Plan {
        val choices = modules().choices()
        val offered = open().accounts.filter { it.own && it.place in choices.launcherIn }.ifEmpty { throw denied("all accounts") }
        val wanted = values.getValue("account")
        val account = (if (wanted.isEmpty()) offered.find { it.place == choices.newIn } ?: offered.first() else offered.find { it.label.equals(wanted, ignoreCase = true) })
            ?: throw Problem("The launcher may not use $wanted in Gjallarhorn Phone.", Code.BAD_REQUEST)
        val given = listOf(Detail(Kind.NUMBER, values.getValue("number"), "Mobile"), Detail(Kind.EMAIL, values.getValue("email"), "Home")).filter { it.value.isNotBlank() }
        val form = Form(name = values.getValue("name").trim(), details = given)
        val details = modules().editing.use { it.details(form) }.filter { it.kind != Kind.NAME }
        return Plan(modules().asking.use { it.add(form.name, details, account) }) {
            val added = changer().add(form, account.place)
            Outcome("${form.name} is in ${account.label} now.", mapOf("undo_id" to added.undo, "id" to "${added.entry}"))
        }
    }

    private fun change(values: Map<String, String>): Plan {
        val open = open()
        val person = person(values, "person_id", "person", open)
        val (field, old, new) = Triple(values.getValue("field"), values.getValue("old"), values.getValue("new"))
        val now = modules().editing.use { it.form(person, open) }
        val form = modules().telling.use { it.changed(now, person, field, old, new) }
        if (modules().editing.use { it.edits(person, open, form) }.isEmpty()) return Plan { Outcome("That is how it was already.") }
        val was = modules().telling.use { it.value(now, person, field, old) }
        return Plan(modules().asking.use { it.change(person, field, was, new) }) {
            val undo = changer().change(person, open, form).orEmpty()
            Outcome(if (new.isBlank()) "${person.name}’s $field is gone." else "${person.name}’s $field is now $new.", mapOf("undo_id" to undo))
        }
    }

    private fun undo(id: String): Plan {
        val undo = modules().undo.use { it.find(id) } ?: throw Problem("That can't be undone any more.", Code.NOT_FOUND)
        return Plan(modules().asking.use { it.undo(undo.what) }) { Outcome("Undone: ${changer().takeBack(id)}.") }
    }

    private fun join(values: Map<String, String>): Plan {
        val open = open()
        val (one, other) = person(values, "person_id", "person", open) to person(values, "other_id", "other", open)
        if (one.id == other.id) throw Problem("They are one card already.", Code.BAD_REQUEST)
        return Plan(modules().asking.use { it.join(one, other) }) { Outcome("${one.name} and ${other.name} are one card now.", mapOf("undo_id" to changer().join(one, other))) }
    }

    private fun delete(values: Map<String, String>): Plan {
        val open = open()
        val person = person(values, "person_id", "person", open)
        return Plan(modules().asking.use { it.delete(person) }) { Outcome("${person.name} is deleted. You can undo it for 30 days.", mapOf("undo_id" to changer().delete(person, open))) }
    }
}

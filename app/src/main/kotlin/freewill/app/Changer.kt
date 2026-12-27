package freewill.app

import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Edit
import freewill.contracts.Entry
import freewill.contracts.Form
import freewill.contracts.Person
import freewill.contracts.Place
import freewill.contracts.Problem
import freewill.contracts.Undoing

/**
 * Changes contacts, and keeps how to take each change back. The person's own changes and the launcher's go the same way.
 * [renumbered] hears when entries get new numbers, so that what the person chose for them stays with them.
 */
class Changer(private val modules: Modules, private val renumbered: (Map<Long, Long>) -> Unit = {}) {

    /** The number of a new entry, and the name under which it can be undone. */
    class Added(val entry: Long, val undo: String)

    fun add(form: Form, place: Place): Added {
        val details = modules.editing.use { it.details(form) }
        val entry = modules.contacts.use { it.add(place, details) }
        return Added(entry, keep("Added ${form.name.trim()}", Undoing.Remove(listOf(entry))))
    }

    /** Makes [person] what is in [form]. Null when there was nothing to change. */
    fun change(person: Person, contacts: Contacts, form: Form): String? {
        val edits = modules.editing.use { it.edits(person, contacts, form) }
        if (edits.isEmpty()) return null
        modules.contacts.use { it.edit(edits) }
        return keep("Changed ${person.name}", Undoing.Change(edits.map(Edit::reversed).reversed()))
    }

    /** Deletes what the person's own accounts have of [person]. An app's entry isn't ours to delete. */
    fun delete(person: Person, contacts: Contacts): String {
        val own = person.entries.filter(contacts::own).ifEmpty { throw Problem("An app added ${person.name}, so only that app can delete them.") }
        val kept = modules.contacts.use { it.delete(own) }
        return keep("Deleted ${person.name}", Undoing.PutBack(kept))
    }

    /** Moves [entry] of [person] to another account: written there first, and only then deleted here. */
    fun move(person: Person, entry: Entry, to: Place, contacts: Contacts): String {
        val beside = person.entries.map(Entry::id) - entry.id
        val apart = contacts.apart.mapNotNull { (one, other) -> if (one == entry.id) other else if (other == entry.id) one else null }
        val new = modules.contacts.use { it.copy(entry, to) }
        val kept = modules.contacts.use { it.delete(listOf(entry)) }.single()
        settle(entry.id, new, beside, apart)
        return keep("Moved ${person.name}", Undoing.Return(new, kept, beside))
    }

    /** Gives the entry that was [old] and is now [new] the same card and the same choices again. */
    private fun settle(old: Long, new: Long, beside: List<Long>, apart: List<Long> = emptyList()) {
        renumbered(mapOf(old to new))
        modules.contacts.use { all -> all.bind(beside.map { it to new }, true); all.bind(apart.map { it to new }, false) }
    }

    fun join(one: Person, other: Person): String = bind("Joined ${one.name} and ${other.name}", between(one.entries, other.entries), true)
    fun keepApart(one: Person, other: Person): String = bind("Kept ${one.name} and ${other.name} apart", between(one.entries, other.entries), false)
    fun splitOff(entry: Entry, person: Person): String = bind("Split ${person.name}", between(listOf(entry), person.entries - entry), false)

    private fun bind(what: String, pairs: List<Pair<Long, Long>>, together: Boolean): String {
        modules.contacts.use { it.bind(pairs, together) }
        return keep(what, Undoing.Bind(pairs, !together))
    }

    /** Gives [person] details of their own beside what an app knows of them. */
    fun addTo(person: Person, details: List<Detail>, place: Place): String {
        val entry = modules.contacts.use { it.add(place, details) }
        modules.contacts.use { it.bind(person.entries.map { known -> known.id to entry }, true) }
        return keep("Changed ${person.name}", Undoing.Remove(listOf(entry)))
    }

    /** Takes back the change called [id]. Gives what it was, in words. */
    fun takeBack(id: String): String {
        val undo = modules.undo.use { it.find(id) } ?: throw Problem("That can't be undone any more.", Code.NOT_FOUND)
        when (val how = undo.how) {
            is Undoing.Remove -> modules.contacts.use { it.remove(how.entries) }
            is Undoing.PutBack -> putBack(how)
            is Undoing.Return -> giveBack(how)
            is Undoing.Change -> modules.contacts.use { it.edit(how.edits) }
            is Undoing.Bind -> modules.contacts.use { it.bind(how.pairs, how.together) }
        }
        modules.undo.use { it.forget(id) }
        return undo.what
    }

    /** Entries that were on one card come back on one card. */
    private fun putBack(how: Undoing.PutBack) {
        val entries = modules.contacts.use { it.putBack(how.entries) }
        renumbered(how.entries.map { it.entry }.zip(entries).toMap())
        modules.contacts.use { it.bind(entries.drop(1).map { other -> entries.first() to other }, true) }
    }

    private fun giveBack(how: Undoing.Return) {
        val entry = modules.contacts.use { it.putBack(listOf(how.kept)) }.single()
        modules.contacts.use { it.remove(listOf(how.added)) }
        settle(how.added, entry, how.beside)
    }

    private fun between(some: List<Entry>, others: List<Entry>) = some.flatMap { one -> others.map { one.id to it.id } }
    private fun keep(what: String, how: Undoing) = modules.undo.use { it.keep(what, how) }
}

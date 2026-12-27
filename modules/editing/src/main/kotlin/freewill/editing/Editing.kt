package freewill.editing

import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Days
import freewill.contracts.Detail
import freewill.contracts.Edit
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.Problem
import freewill.contracts.fault

/** Turns a card into a form to write in, and what was written there into edits. It changes nothing itself. */
class Editing {

    /** The form for [person], with the details that are in accounts of their own. */
    fun form(person: Person, contacts: Contacts): Form {
        val own = own(person, contacts)
        return Form(
            entry = person.entries.first().id,
            name = person.name,
            details = person.details.filter { it.kind in WRITTEN && it.entries.any(own::contains) }.map { if (it.kind in DAYS) it.copy(value = Days.said(it.value)) else it },
            relation = person.relation,
            groups = person.groups.toSet(),
            place = person.entries.find { it.id in own }?.place,
        )
    }

    /** Everything in [form] for a new entry. */
    fun details(form: Form): List<Detail> {
        val name = form.name.trim().ifEmpty { throw Problem("Give this person a name first.", Code.BAD_REQUEST) }
        val written = listOf(Detail(Kind.NAME, name), Detail(Kind.RELATION, form.relation.trim())) + form.details.map(::clean) + form.groups.map { Detail(Kind.GROUP, it) }
        return written.filter { it.value.isNotEmpty() }.map { it.copy(entries = emptyList(), id = 0) }.onEach(::check)
    }

    /** What to change so that [person] becomes what is in [form]. New details go to the first entry that is their own. */
    fun edits(person: Person, contacts: Contacts, form: Form): List<Edit> {
        val own = own(person, contacts)
        val first = own.firstOrNull() ?: throw Problem("An app added this person, so only that app can change them.")
        val wanted = details(form)
        val kept = form.details.filter { it.id != 0L }.associate { it.id to clean(it) }
        val old = person.details.filter { it.kind in WRITTEN }.flatMap { was -> was.entries.filter(own::contains).mapNotNull { entry -> changed(entry, was, kept[was.id]) } }
        val new = form.details.filter { it.id == 0L }.map(::clean).filter { it.value.isNotEmpty() }.map { Edit(first, null, it) }
        return named(person, own, wanted) + related(person, own, wanted) + grouped(person, own, form.groups) + old + new
    }

    private fun own(person: Person, contacts: Contacts) = person.entries.filter(contacts::own).map { it.id }

    private fun changed(entry: Long, was: Detail, now: Detail?): Edit? = when {
        now == null || now.value.isEmpty() -> Edit(entry, was, null)
        now.value == was.value && now.label == was.label -> null
        else -> Edit(entry, was, now)
    }

    /** Every entry gets the new name, as Android could otherwise show another one's. */
    private fun named(person: Person, own: List<Long>, wanted: List<Detail>): List<Edit> {
        val name = wanted.first { it.kind == Kind.NAME }
        if (name.value == person.name) return emptyList()
        return own.map { entry -> Edit(entry, person.all(Kind.NAME).find { entry in it.entries }, name) }
    }

    private fun related(person: Person, own: List<Long>, wanted: List<Detail>): List<Edit> {
        val now = wanted.find { it.kind == Kind.RELATION }
        if (now?.value.orEmpty() == person.relation) return emptyList()
        val old = person.all(Kind.RELATION).flatMap { was -> was.entries.filter(own::contains).map { Edit(it, was, now) } }
        return old.ifEmpty { listOfNotNull(now?.let { Edit(own.first(), null, it) }) }
    }

    private fun grouped(person: Person, own: List<Long>, wanted: Set<String>): List<Edit> {
        val left = person.all(Kind.GROUP).filter { it.value !in wanted }.flatMap { was -> was.entries.filter(own::contains).map { Edit(it, was, null) } }
        return left + (wanted - person.groups.toSet()).map { Edit(own.first(), null, Detail(Kind.GROUP, it)) }
    }

    private fun clean(detail: Detail) = detail.value.trim().let { value -> detail.copy(value = if (detail.kind in DAYS) Days.kept(value) ?: value else value) }

    private fun check(detail: Detail) { fault(detail.kind, detail.value)?.let { throw Problem(it, Code.BAD_REQUEST) } }

    companion object {
        /** The kinds that a form has a line for each of. */
        val WRITTEN = listOf(Kind.NUMBER, Kind.EMAIL, Kind.ADDRESS, Kind.BIRTHDAY, Kind.COMPANY, Kind.WEBSITE, Kind.NOTE, Kind.DATE)
        private val DAYS = setOf(Kind.BIRTHDAY, Kind.DATE)
    }
}

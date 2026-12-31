package freewill.tools

import freewill.contracts.Ability
import freewill.contracts.Contacts
import freewill.contracts.Days
import freewill.contracts.Detail
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.Code
import freewill.contracts.Match
import freewill.contracts.Outcome
import freewill.contracts.Person
import freewill.contracts.Problem
import freewill.contracts.same
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Puts into words and data what the launcher asked for. It sees only the people that it is handed. */
class Telling {

    /** What to say about [found], the people that [said] can mean. */
    fun people(said: String, found: List<Person>, contacts: Contacts, abilities: Set<Ability>): Outcome {
        val told = found.take(MOST_PEOPLE)
        if (told.isEmpty()) throw Problem("There is nobody like “$said” in the contacts.", Code.NOT_FOUND)
        val sentence = told.singleOrNull()?.let(::one) ?: "${found.size} people fit: ${told.joinToString { it.name }}."
        return Outcome(sentence, listed("people", told.map { data(it, contacts, abilities) }, found.size > told.size))
    }

    private fun one(person: Person) = listOfNotNull(person.name, person.relation.ifEmpty { null }?.let { "your ${it.lowercase()}" }, person.numbers.firstOrNull()?.let { "${it.label} ${it.value}".trim() }).joinToString(", ") + "."

    private fun data(person: Person, contacts: Contacts, abilities: Set<Ability>): Map<String, Any> {
        val seen = person.details.filter { detail -> Toolbox.SEEN_WITH[detail.kind].let { it == null || it in abilities } }
        fun of(kind: Kind, called: String) = seen.filter { it.kind == kind }.take(MOST_DETAILS).map { data(it, called, person, contacts) }
        fun texts(kind: Kind, most: Int = MOST_LETTERS) = seen.filter { it.kind == kind }.take(MOST_DETAILS).map { it.value.take(most) }
        val always = mapOf("id" to idOf(person), "name" to person.name.take(MOST_LETTERS))
        val sometimes = mapOf("relation" to listOf(person.relation).filter(String::isNotEmpty), "numbers" to of(Kind.NUMBER, "number"), "emails" to of(Kind.EMAIL, "email"), "accounts" to person.entries.mapNotNull { contacts.account(it.place)?.label }.distinct(), "company" to texts(Kind.COMPANY), "addresses" to texts(Kind.ADDRESS), "birthday" to texts(Kind.BIRTHDAY).map(Days::said), "notes" to texts(Kind.NOTE, MOST_IN_NOTES).take(1))
        return always + sometimes.filterValues { it.isNotEmpty() }
    }

    private fun data(detail: Detail, called: String, person: Person, contacts: Contacts) =
        mapOf(called to detail.value.take(MOST_LETTERS), "kind" to detail.label, "account" to contacts.sources(person, detail).joinToString()).filterValues { it.isNotEmpty() } + if (detail.main) mapOf("main" to true) else emptyMap()

    fun doubles(found: List<Match>, contacts: Contacts): Outcome {
        val pairs = found.mapNotNull { match -> contacts.find(match.one)?.let { one -> contacts.find(match.other)?.let { one to it } } }
        val told = pairs.take(MOST_PAIRS)
        val sentence = if (told.isEmpty()) "Nobody is in the contacts twice." else "Perhaps the same person: " + told.take(MOST_NAMED).joinToString("; ") { "${it.first.name} and ${it.second.name}" } + "."
        return Outcome(sentence, listed("pairs", told.map { (one, other) -> mapOf("person_id" to idOf(one), "person" to one.name, "other_id" to idOf(other), "other" to other.name) }, pairs.size > told.size))
    }

    fun birthdays(days: Int, people: List<Person>, today: LocalDate): Outcome {
        if (days !in 0..MOST_DAYS) throw Problem("Ask for 0 to $MOST_DAYS days.", Code.BAD_REQUEST)
        val coming = people.flatMap { person -> person.all(Kind.BIRTHDAY).take(1).mapNotNull { kept -> Days.next(kept.value, today)?.let { Triple(it, person, Days.age(kept.value, it)) } } }
            .filter { ChronoUnit.DAYS.between(today, it.first) <= days }.sortedBy { it.first }
        val told = coming.take(MOST_PAIRS)
        val sentence = if (told.isEmpty()) "No birthdays in the next $days days." else told.take(MOST_NAMED).joinToString("; ") { (day, person, age) -> "${person.name} on ${Days.said(day.toString().drop(4).let { "-$it" })}" + (age?.let { ", turns $it" } ?: "") } + "."
        return Outcome(sentence, listed("birthdays", told.map { (day, person, age) -> mapOf("id" to idOf(person), "name" to person.name, "day" to "$day") + if (age == null) emptyMap() else mapOf("age" to age) }, coming.size > told.size))
    }

    private fun listed(name: String, list: List<Any>, cut: Boolean): Map<String, Any> = mapOf(name to list) + if (cut) mapOf("cut" to true) else emptyMap()

    /** The person with [id], who must still be called [name]: that is what the owner of the phone said yes to. */
    fun person(id: String, name: String, contacts: Contacts): Person {
        val person = id.toLongOrNull()?.let(contacts::find) ?: throw Problem("$name is no longer in the contacts.", Code.NOT_FOUND)
        if (person.name != name) throw Problem("That card belongs to someone else now. Look them up again.", Code.CHANGED)
        return person
    }

    /** The value of a [field] as it is written on the card, which must be the [old] one. Empty if there is none. */
    fun value(form: Form, person: Person, field: String, old: String): String = when (val kind = Toolbox.FIELDS.getValue(field)) {
        Kind.NAME -> if (old == person.name) old else throw outdated()
        Kind.RELATION -> if (old.equals(person.relation, ignoreCase = true)) person.relation else throw outdated()
        else -> if (old.isEmpty()) "" else kept(form, kind, old).value
    }

    /** [form] with the [old] value of a [field] made [new]. */
    fun changed(form: Form, person: Person, field: String, old: String, new: String): Form {
        value(form, person, field, old)
        return when (val kind = Toolbox.FIELDS.getValue(field)) {
            Kind.NAME -> form.copy(name = new)
            Kind.RELATION -> form.copy(relation = new)
            else -> form.copy(details = if (old.isEmpty()) form.details + added(kind, new) else kept(form, kind, old).let { was -> form.details.map { if (it === was) it.copy(value = new) else it } })
        }
    }

    private fun added(kind: Kind, value: String) = if (value.isBlank()) throw Problem("There is nothing to change.", Code.BAD_REQUEST) else Detail(kind, value, if (kind == Kind.NUMBER) "Mobile" else "Home")

    private fun kept(form: Form, kind: Kind, old: String): Detail =
        form.details.find { it.kind == kind && (same(kind, it.value, old) || it.value.startsWith(old) && old.length == MOST_LETTERS) } ?: throw outdated()

    private fun outdated() = Problem("That isn't the value any more. Look them up again.", Code.CHANGED)

    companion object {
        /** The name of a card for the launcher: one of its entries, which stays when cards are joined. */
        fun idOf(person: Person) = "${person.entries.first().id}"

        private const val MOST_PEOPLE = 10
        private const val MOST_DETAILS = 10
        private const val MOST_PAIRS = 30
        private const val MOST_NAMED = 5
        private const val MOST_LETTERS = 200
        private const val MOST_IN_NOTES = 2_000
        private const val MOST_DAYS = 366
    }
}

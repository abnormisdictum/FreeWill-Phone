package freewill.finding

import freewill.contracts.Choices
import freewill.contracts.Contacts
import freewill.contracts.Filter
import freewill.contracts.Kind
import freewill.contracts.Dialled
import freewill.contracts.KEYS
import freewill.contracts.Match
import freewill.contracts.Person
import freewill.contracts.same
import java.text.Collator
import java.text.Normalizer

/** Finds, sorts and compares people. It only thinks: it reads nothing itself. */
class Finding {

    /** The people that the list shows, in order. */
    fun shown(contacts: Contacts, choices: Choices, filter: Filter, query: String = ""): List<Person> = sorted(contacts.people.filter { isShown(it, contacts, choices) && passes(it, filter) && fits(it, query) }, choices.byLast)

    /** The favourites whom the list shows, in the person's own order. New ones come last. */
    fun favourites(contacts: Contacts, choices: Choices): List<Person> = shown(contacts, choices, Filter.Everyone).filter { it.favourite }.sortedBy { person -> choices.order.indexOfFirst(person::has).let { if (it < 0) choices.order.size else it } }

    /** Under which letter each of [people] stands. */
    fun letters(people: List<Person>, byLast: Boolean): List<String> = people.map { letter(nameIn(it, byLast)) }

    /** Someone is hidden when the person hid them, or when everything known about them is in hidden places. */
    private fun isShown(person: Person, contacts: Contacts, choices: Choices): Boolean =
        !choices.isAway(person) && person.entries.any { it.place !in choices.hidden } && (choices.onlyInApps || !contacts.onlyInApps(person))

    private fun passes(person: Person, filter: Filter) = when (filter) {
        Filter.Everyone -> true
        is Filter.In -> person.entries.any { it.place == filter.place }
        is Filter.Group -> filter.name in person.groups
    }

    /** Whether each word of [query] begins one of the person's, or its digits are in a number of theirs. */
    private fun fits(person: Person, query: String): Boolean {
        val wanted = simple(query)
        if (wanted.isEmpty()) return true
        val digits = query.filter(Char::isDigit)
        if (digits.length >= 2 && query.none(Char::isLetter) && person.numbers.any { digits in it.value.filter(Char::isDigit) }) return true
        val words = person.details.filter { it.kind in SEARCHED }.flatMap { simple(it.value).split(' ') } + simple(person.name).split(' ')
        return wanted.split(' ').all { word -> words.any { it.startsWith(word) } }
    }

    /** By the first or the last name, with names that begin with no letter at the end. */
    private fun sorted(people: List<Person>, byLast: Boolean): List<Person> {
        val order = Collator.getInstance()
        return people.map { it to nameIn(it, byLast) }.sortedWith(compareBy<Pair<Person, String>> { letter(it.second) == NO_LETTER }.then { one, other -> order.compare(one.second, other.second) }).map { it.first }
    }

    /**
     * Whom [said] can mean, the closest kind of match alone: the exact name before a part of it, before one
     * that sounds alike. What they are to the owner ("my brother") and their number find them too.
     */
    fun find(said: String, people: List<Person>): List<Person> {
        val wanted = simple(said).removePrefix("my ")
        if (wanted.isEmpty()) return emptyList()
        if (isNumber(said)) return people.filter { person -> person.numbers.any { same(Kind.NUMBER, it.value, said) } }
        val ranked = people.mapNotNull { person -> rank(wanted, person)?.let { it to person } }
        val best = ranked.minOfOrNull { it.first }
        return ranked.filter { it.first == best }.map { it.second }
    }

    /** Whom [typed] on a keypad can mean: their number has it in it, or a word of their name is spelled by those keys. */
    fun dialled(typed: String, people: List<Person>): List<Dialled> {
        val digits = typed.filter(Char::isDigit)
        if (digits.length < 2) return emptyList()
        val national = digits.trimStart('0').ifEmpty { digits } // the zero falls away behind a country code
        val byNumber = people.flatMap { person -> person.numbers.filter { national in it.value.filter(Char::isDigit) }.map { Dialled(person, it) } }
        val byName = people.filter { person -> simple(person.name).split(' ').any { keys(it).startsWith(digits) } }.flatMap { person -> person.numbers.map { Dialled(person, it) } }
        return (byNumber + byName).distinct()
    }

    /** The keys that spell [word]: "sam" is 726. */
    private fun keys(word: String) = word.map { letter -> KEYS.entries.find { letter.uppercaseChar() in it.value }?.key ?: letter }.joinToString("")

    /** Pairs of cards that may be the same person: they share a number or an address, or one name has the other in it. */
    fun doubles(contacts: Contacts, people: List<Person>): List<Match> {
        val pairs = shared(people) + similar(people)
        return pairs.filter { (one, other) -> !apart(one, other, contacts) }.map { (one, other) -> Match(one.entries.first().id, other.entries.first().id) }.distinct()
    }

    private fun shared(people: List<Person>): List<Pair<Person, Person>> {
        val reached = people.flatMap { person -> person.details.filter { it.kind == Kind.NUMBER || it.kind == Kind.EMAIL }.map { reachOf(it.kind, it.value) to person } }
        // A number that many people share is an office's, and says nothing.
        return reached.groupBy({ it.first }, { it.second }).values.map { it.distinct() }.filter { it.size == 2 }.map { it[0] to it[1] }
    }

    private fun reachOf(kind: Kind, value: String) = if (kind == Kind.NUMBER) freewill.contracts.endOf(value).ifEmpty { value } else value.trim().lowercase()

    private fun similar(people: List<Person>): List<Pair<Person, Person>> {
        val words = people.map { it to simple(it.name).split(' ').toSet() }.filter { it.second.size >= 2 }
        val byWord = words.flatMap { named -> named.second.map { it to named } }.groupBy({ it.first }, { it.second })
        return words.flatMap { (one, own) -> own.flatMap { byWord.getValue(it) }.distinct().filter { (other, its) -> other.id != one.id && its.containsAll(own) && (its != own || one.id < other.id) }.map { one to it.first } }
    }

    private fun apart(one: Person, other: Person, contacts: Contacts) = one.entries.any { first -> other.entries.any { second -> minOf(first.id, second.id) to maxOf(first.id, second.id) in contacts.apart } }

    private fun isNumber(said: String) = said.count(Char::isDigit) >= 3 && said.none(Char::isLetter)

    private fun rank(wanted: String, person: Person): Int? {
        val name = simple(person.name)
        val parts = name.split(' ')
        return when {
            name == wanted || simple(person.relation) == wanted -> 0
            " $wanted " in " $name " -> 1
            wanted.length >= 3 && parts.any { it.startsWith(wanted) } -> 2
            person.all(Kind.COMPANY).any { wanted in simple(it.value) } -> 3
            sound(wanted) == sound(name) || parts.any { sound(it) == sound(wanted) } -> 4
            else -> null
        }
    }

    companion object {
        private val SEARCHED = setOf(Kind.NAME, Kind.COMPANY, Kind.EMAIL, Kind.RELATION, Kind.GROUP)
        const val NO_LETTER = "#"

        fun nameIn(person: Person, byLast: Boolean) = if (byLast) person.listed else person.name

        /** Under which letter [name] stands: "Élodie" under E. */
        fun letter(name: String): String = Normalizer.normalize(name.trim().take(2), Normalizer.Form.NFD).firstOrNull()?.takeIf(Char::isLetter)?.uppercase() ?: NO_LETTER

        /** Lower case, without accents and punctuation: "Lucía Marín" becomes "lucia marin". */
        internal fun simple(name: String): String = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

        /** How a name sounds, roughly: "Catherine" and "Kathryn" are the same, "Sam" and "Tom" are not. */
        internal fun sound(name: String): String {
            val same = SOUNDS.fold(name) { text, (written, spoken) -> text.replace(written, spoken) }
            return same.take(1) + same.drop(1).replace(Regex("[aeiouyhw ]"), "").replace(Regex("(.)\\1+"), "$1")
        }

        private val SOUNDS = listOf("ph" to "f", "ck" to "k", "gh" to "g", "th" to "t", "sch" to "s", "sh" to "s", "c" to "k", "q" to "k", "z" to "s", "j" to "g", "x" to "ks", "v" to "f")
    }
}

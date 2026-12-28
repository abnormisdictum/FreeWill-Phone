package freewill.finding

import freewill.contracts.Choices
import freewill.contracts.Contacts
import freewill.contracts.Counts
import freewill.contracts.Filter
import freewill.contracts.Kind
import freewill.contracts.Dialled
import freewill.contracts.Match
import freewill.contracts.Person
import freewill.contracts.Place
import freewill.contracts.same
import java.text.Normalizer

/** Finds, sorts and compares people. It only thinks: it reads nothing itself. */
class Finding {
    @Volatile private var book = Book(emptyList())

    /** What was worked out about [people] is kept until the contacts change, so that a search has nothing left to prepare. */
    private fun bookOf(people: List<Person>): Book = book.takeIf { it.people === people } ?: Book(people).also { book = it }

    /** The people that can be listed, in order: those with whole words of [query] first, then by name. */
    fun shown(contacts: Contacts, choices: Choices, query: String = ""): List<Person> {
        val shown = bookOf(contacts.people).sorted(choices.byLast).filter { isShown(it.person, contacts, choices) }
        return searched(shown, query).map { it.person }
    }

    /** Those of [people] who fit [query], the ones with the most whole words of it first. "Greg" finds Greg before Gregory. */
    private fun searched(people: List<Known>, query: String): List<Known> {
        val wanted = simple(query).split(' ').filter(String::isNotEmpty)
        val digits = if (query.none(Char::isLetter)) query.filter(Char::isDigit) else ""
        return people.filter { it.fits(wanted) || it.hasNumber(digits) }.sortedBy { known -> wanted.count { it !in known.words } }
    }

    /** The favourites whom the list shows, in the person's own order. New ones come last. */
    fun favourites(contacts: Contacts, choices: Choices): List<Person> = shown(contacts, choices).filter { it.favourite }.sortedBy { person -> choices.order.indexOfFirst(person::has).let { if (it < 0) choices.order.size else it } }

    /** Under which letter each of [people] stands. */
    fun letters(people: List<Person>, byLast: Boolean): List<String> = people.map { letter(nameIn(it, byLast)) }

    /** Someone is hidden when the person hid them, or when everything known about them is in hidden places. */
    private fun isShown(person: Person, contacts: Contacts, choices: Choices): Boolean =
        !choices.isAway(person) && person.entries.any { it.place !in choices.hidden } && (choices.onlyInApps || !contacts.onlyInApps(person))

    /** Those of [people] whom [filter] leaves. */
    fun filtered(people: List<Person>, filter: Filter): List<Person> = people.filter { isIn(it, filter.place) && isIn(it, filter.group) }

    private fun isIn(person: Person, place: Place?) = place == null || person.entries.any { it.place == place }
    private fun isIn(person: Person, group: String?) = group == null || group in person.groups

    /** How many of [people] each choice would leave, next to what [filter] has chosen on the other side. */
    fun counts(people: List<Person>, filter: Filter): Counts {
        val (inGroup, inPlace) = people.filter { isIn(it, filter.group) } to people.filter { isIn(it, filter.place) }
        return Counts(tally(inGroup) { person -> person.entries.map { it.place } }, inGroup.size, tally(inPlace) { it.groups }, inPlace.size)
    }

    private fun <T> tally(people: List<Person>, of: (Person) -> Iterable<T>): Map<T, Int> = people.flatMap { of(it).toSet() }.groupingBy { it }.eachCount()

    /**
     * Whom [said] can mean, the closest kind of match alone: the exact name before a part of it, before one
     * that sounds alike, unless [bySound] is off. What they are to the owner ("my brother") and their number find them too.
     */
    fun find(said: String, people: List<Person>, bySound: Boolean = true): List<Person> {
        val wanted = simple(said).removePrefix("my ")
        if (wanted.isEmpty()) return emptyList()
        if (isNumber(said)) return people.filter { person -> person.numbers.any { same(Kind.NUMBER, it.value, said) } }
        val ranked = people.mapNotNull { person -> rank(wanted, person)?.takeIf { bySound || it < BY_SOUND }?.let { it to person } }
        val best = ranked.minOfOrNull { it.first }
        return ranked.filter { it.first == best }.map { it.second }
    }

    /** Whom [typed] on a keypad can mean: their number has it in it, or a word of their name is spelled by those keys. */
    fun dialled(typed: String, people: List<Person>): List<Dialled> {
        val digits = typed.filter(Char::isDigit)
        if (digits.length < 2) return emptyList()
        val national = digits.trimStart('0').ifEmpty { digits } // the zero falls away behind a country code
        val known = bookOf(people).known
        val byNumber = known.filter { it.hasNumber(national) }.flatMap { one -> one.person.numbers.filter { national in it.value.filter(Char::isDigit) }.map { Dialled(one.person, it) } }
        val byName = known.filter { one -> one.keys.any { it.startsWith(digits) } }.flatMap { one -> one.person.numbers.map { Dialled(one.person, it) } }
        return (byNumber + byName).distinct()
    }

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
            begun(wanted, parts) -> 2
            person.all(Kind.COMPANY).map { simple(it.value) }.any { wanted in it || begun(wanted, parts + it.split(' ')) } -> 3
            sound(wanted) == sound(name) || parts.any { sound(it) == sound(wanted) } -> BY_SOUND
            else -> null
        }
    }

    /** Whether each word of [wanted] begins one of [words], in any order: "Sam ABB" fits "Sam Smith, ABB automation". */
    private fun begun(wanted: String, words: List<String>) = wanted.length >= 3 && wanted.split(' ').all { word -> words.any { it.startsWith(word) } }

    companion object {
        const val NO_LETTER = "#"
        private const val BY_SOUND = 4

        fun nameIn(person: Person, byLast: Boolean) = if (byLast) person.listed else person.name

        /** Under which letter [name] stands: "Élodie" under E. */
        fun letter(name: String): String = Normalizer.normalize(name.trim().take(2), Normalizer.Form.NFD).firstOrNull()?.takeIf(Char::isLetter)?.uppercase() ?: NO_LETTER

        /** Lower case, without accents and punctuation: "Lucía Marín" becomes "lucia marin". */
        internal fun simple(name: String): String = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD).replace(ACCENTS, "").replace(SIGNS, " ").trim()

        private val ACCENTS = Regex("\\p{M}+")
        private val SIGNS = Regex("[^\\p{L}\\p{N}]+")

        /** How a name sounds, roughly: "Catherine" and "Kathryn" are the same, "Sam" and "Tom" are not. */
        internal fun sound(name: String): String {
            val same = SOUNDS.fold(name) { text, (written, spoken) -> text.replace(written, spoken) }
            return same.take(1) + same.drop(1).replace(Regex("[aeiouyhw ]"), "").replace(Regex("(.)\\1+"), "$1")
        }

        private val SOUNDS = listOf("ph" to "f", "ck" to "k", "gh" to "g", "th" to "t", "sch" to "s", "sh" to "s", "c" to "k", "q" to "k", "z" to "s", "j" to "g", "x" to "ks", "v" to "f")
    }
}

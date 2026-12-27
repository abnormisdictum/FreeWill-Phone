package freewill.finding

import freewill.contracts.KEYS
import freewill.contracts.Kind
import freewill.contracts.Person
import java.text.Collator

/** [people], with all that a search needs to know of them worked out once. */
internal class Book(val people: List<Person>) {
    val known = people.map(::Known)
    private val byFirstName by lazy { inOrder(byLast = false) }
    private val byLastName by lazy { inOrder(byLast = true) }

    fun sorted(byLast: Boolean) = if (byLast) byLastName else byFirstName

    /** By the first or the last name, with names that begin with no letter at the end. */
    private fun inOrder(byLast: Boolean): List<Known> {
        val order = Collator.getInstance()
        return known.map { it to Finding.nameIn(it.person, byLast) }
            .map { (one, name) -> Triple(one, Finding.letter(name) == Finding.NO_LETTER, order.getCollationKey(name)) }
            .sortedWith(compareBy({ it.second }, { it.third })).map { it.first }
    }
}

/** A [person] with their words and numbers as they are compared. */
internal class Known(val person: Person) {
    private val name = Finding.simple(person.name).split(' ')
    val words: Set<String> = (name + person.details.filter { it.kind in SEARCHED }.flatMap { Finding.simple(it.value).split(' ') }).toSet()
    private val numbers = person.numbers.map { it.value.filter(Char::isDigit) }

    /** The keys of a keypad that spell each word of the name. */
    val keys by lazy { name.map(::keysOf) }

    /** Whether each of [wanted] begins one of the person's words. */
    fun fits(wanted: List<String>) = wanted.all { word -> words.any { it.startsWith(word) } }

    fun hasNumber(digits: String) = digits.length >= 2 && numbers.any { digits in it }

    /** "sam" is 726. */
    private fun keysOf(word: String) = word.map { letter -> KEYS.entries.find { letter.uppercaseChar() in it.value }?.key ?: letter }.joinToString("")

    private companion object {
        val SEARCHED = setOf(Kind.NAME, Kind.COMPANY, Kind.EMAIL, Kind.RELATION, Kind.GROUP)
    }
}

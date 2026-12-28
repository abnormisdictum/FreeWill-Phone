package freewill.tools

import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Person
import freewill.contracts.Problem
import freewill.contracts.endOf

/** Settles which number the launcher means. While that isn't clear nothing is dialled. */
class Dialling {
    fun isNumber(said: String) = said.count(Char::isDigit) >= 2 && said.none(Char::isLetter)

    /** [number], unless it is a code: one with * or # can change how the phone or the SIM works. */
    fun plain(number: String): String = number.trim().takeIf(PLAIN::matches) ?: throw Problem("That isn't a plain phone number. Codes with * or # can only be dialled by hand.", Code.BAD_REQUEST)

    /** The one person among those [found] for what was [said]. Who else there is, is only told if the launcher [mayLook]. */
    fun person(said: String, found: List<Person>, mayLook: Boolean): Person = found.singleOrNull() ?: throw when {
        found.isEmpty() -> Problem("There is nobody called “$said” in the contacts.", Code.NOT_FOUND)
        else -> Problem("More than one person fits “$said”${listed(found.map(Person::name), mayLook)}. Say which.", Code.BAD_REQUEST)
    }

    /** The main number of [person], or their only one. */
    fun number(person: Person, mayLook: Boolean): String {
        val numbers = person.numbers.distinctBy { endOf(it.value) }
        return (numbers.find(Detail::main) ?: numbers.singleOrNull())?.value ?: throw when {
            numbers.isEmpty() -> Problem("There is no number for ${person.name}.", Code.NOT_FOUND)
            else -> Problem("${person.name} has several numbers${listed(numbers.map { "${it.label} ${it.value}".trim() }, mayLook)}. Say which number.", Code.BAD_REQUEST)
        }
    }

    private fun listed(choices: List<String>, mayLook: Boolean) = if (mayLook) ": ${choices.take(MOST_NAMED).joinToString()}" else ""

    private companion object {
        const val MOST_NAMED = 5
        val PLAIN = Regex("\\+?[\\d\\s()./-]+")
    }
}

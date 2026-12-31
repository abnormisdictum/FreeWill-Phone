package freewill.tools

import freewill.contracts.Account
import freewill.contracts.Detail
import freewill.contracts.Kind
import freewill.contracts.Person

/**
 * Words the questions that the person answers with yes or no. The first line is the whole question, as it is said aloud.
 * They tell what will really happen: they are made of what the app found, not of what the agent called it.
 */
class Asking {

    // Calls.

    fun call(name: String, number: String, sim: String?, speaker: Boolean) = "Call ${if (name.isEmpty()) plain(number) else "${quoted(name)} at ${plain(number)}"}${with(sim)}${on(speaker)}?"
    fun voicemail(sim: String?) = "Call your voicemail${with(sim)}?"
    fun answer(name: String?, speaker: Boolean) = "Answer the call from ${who(name)}${on(speaker)}?"
    fun hangUp(name: String?) = "Hang up the call with ${who(name)}?"

    fun decline(name: String?, words: String) = when {
        words.isBlank() -> "Decline the call from ${who(name)}?"
        fits(words) -> "Decline the call from ${who(name)}, and text them ${quoted(words)}?"
        else -> "Decline the call from ${who(name)}, and text them the message below?\n${quoted(words, lines = true)}"
    }

    fun block(name: String, number: String, on: Boolean) = "${if (on) "Block" else "Unblock"} ${if (name.isEmpty()) plain(number) else "${quoted(name)}, ${plain(number)}"}, for calls and texts?"

    private fun with(sim: String?) = sim?.let { " with ${quoted(it)}" }.orEmpty()
    private fun on(speaker: Boolean) = if (speaker) ", on the speaker" else ""
    private fun who(name: String?) = name?.let(::quoted) ?: "a hidden number"

    // People.

    fun add(name: String, details: List<Detail>, to: Account) =
        "Add ${quoted(name)} to your contacts?" + details.joinToString("") { "\n${titleOf(it.kind)}: ${quoted(it.value)}" } + "\nAccount: ${quoted(to.label)}"

    /** [old] and [new] are the values of a [field], empty when there is none. */
    fun change(person: Person, field: String, old: String, new: String): String {
        val name = quoted(person.name)
        return when {
            !fits(old) || !fits(new) -> "Change the $field of $name as below?\nBefore: ${quoted(old, lines = true)}\nAfter: ${quoted(new, lines = true)}"
            old.isBlank() -> "Add the $field ${quoted(new)} to $name?"
            new.isBlank() -> "Remove the $field ${quoted(old)} from $name?"
            else -> "Change the $field of $name from ${quoted(old)} to ${quoted(new)}?"
        }
    }

    fun undo(what: String) = "Undo this change: ${quoted(what)}?"
    fun join(one: Person, other: Person) = "Show ${quoted(one.name)} and ${quoted(other.name)} as one person?" + known(one) + known(other) + CAN_UNDO
    fun delete(person: Person) = "Delete ${quoted(person.name)} from your contacts?" + known(person) + CAN_UNDO

    /** What tells [person] from another one of the same name. */
    private fun known(person: Person) = (person.numbers.ifEmpty { person.all(Kind.EMAIL) }).take(MOST_NAMED).joinToString { plain(it.value) }.let { if (it.isEmpty()) "" else "\n${quoted(person.name)}: $it" }

    private fun titleOf(kind: Kind) = kind.name.lowercase().replaceFirstChar(Char::uppercase)

    // Reading.

    /** Whether everything of a [part] may be read in one chat. */
    fun readAll(part: String) = "Let the assistant read your ${if (part == "calls") "calls and SIM cards" else "contacts"} in this chat?"

    /** Whether [tool] may read what it is for this once. */
    fun read(tool: String, values: Map<String, String>) = "Let the assistant " + when (tool) {
        "missed_calls" -> "see your missed calls"
        "recent_calls" -> "see your call history" + values["person"].orEmpty().let { if (it.isBlank()) "" else ", for ${quoted(it.take(FIRST_LINE))}" }
        "list_sims" -> "see your SIM cards"
        "find_contact" -> "look for ${quoted(values["person"].orEmpty().take(FIRST_LINE))} in your contacts"
        "find_doubles" -> "look for people who are in your contacts twice"
        "upcoming_birthdays" -> "see the birthdays in your contacts"
        else -> "read this: $tool"
    } + "?"

    private fun fits(words: String) = words.length <= FIRST_LINE && words.none { it == '\n' || it == '\r' }

    companion object {
        private const val FIRST_LINE = 200
        private const val MOST_NAMED = 5
        private const val CAN_UNDO = "\nYou can undo it for 30 days."

        /** What others wrote, so that it can't look like a part of the question. Only a long text keeps its [lines]. */
        fun quoted(text: String, lines: Boolean = false) = "“" + plain(text, lines).replace('“', '\'').replace('”', '\'') + "”"

        /** [text] without the signs that nobody sees, but that change how the rest is shown. */
        fun plain(text: String, lines: Boolean = false): String = text.map { if (it == '\n' && lines || !isHidden(it)) it else ' ' }.joinToString("").trim()

        private fun isHidden(sign: Char) = sign.isISOControl() || sign in '\u2028'..'\u202e' || sign in '\u2066'..'\u2069'
    }
}

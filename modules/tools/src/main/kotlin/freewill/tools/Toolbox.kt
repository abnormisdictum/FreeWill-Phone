package freewill.tools

import freewill.contracts.Ability
import freewill.contracts.Kind
import freewill.contracts.Need
import freewill.contracts.News
import freewill.contracts.Switch
import freewill.contracts.Theme
import freewill.contracts.Tool

/** What the launcher can ask this app to do. Which of it, the person decides with one [Switch] for each ability, and how many days back it may look in the calls. */
class Toolbox {

    /** The tools that are switched on, always in the same order. */
    fun on(abilities: Set<Switch>, callDays: Int): List<Tool> = all(abilities, callDays).filter { it.ability in abilities }

    /** The tool called [name], also when it is off. */
    fun find(name: String, abilities: Set<Switch>, callDays: Int): Tool? = all(abilities, callDays).find { it.name == name }

    private fun all(abilities: Set<Switch>, callDays: Int): List<Tool> = calls(abilities, callDays) + listOf(
        Tool("find_contact", "Find a contact", "Look up a person's numbers, email and relation.", listOf(Need("person", "name, relation or number")), Ability.FIND, looks = true),
        Tool("find_doubles", "Find doubles", "List people who are in the contacts twice.", emptyList(), Ability.FIND, looks = true),
        Tool("upcoming_birthdays", "See birthdays", "List the birthdays of the next days.", listOf(Need("days", "how many days ahead", number = true)), Ability.ADDRESSES, looks = true),
        Tool("add_contact", "Add a contact", "Add a new person to the contacts.", listOf(Need("name", "full name"), Need("number", "phone number, empty if none"), Need("email", "email, empty if none"), Need("account", "account to keep it in, empty for the usual one")), Ability.CHANGE),
        Tool("change_contact", "Change a contact", "Change one detail of a contact.", PERSON + listOf(Need("field", "what to change", fields(abilities)), Need("old", "value now, empty if none"), Need("new", "new value, empty to remove it")), Ability.CHANGE, destroys = true),
        Tool("undo_change", "Undo a change", "Take back a change made to the contacts.", listOf(Need("undo_id", "undo_id from the change's answer"), Need("what", "what was done")), Ability.CHANGE, destroys = true),
        Tool("join_contacts", "Join two contacts", "Show two contacts as one person.", PERSON + listOf(Need("other_id", "id of the second"), Need("other", "the name with that id")), Ability.JOIN),
        Tool("delete_contact", "Delete a contact", "Delete a person from the contacts.", PERSON, Ability.JOIN, destroys = true),
        Tool("set_theme", "Change the theme", "Set the theme of this app.", listOf(Need("theme", "the theme", Theme.entries.map { it.name.lowercase() })), Ability.THEME, launcherOnly = true),
    )

    /** The SIM can only be named by someone who may see which there are. */
    private fun calls(abilities: Set<Switch>, days: Int): List<Tool> = (if (Ability.SIMS in abilities) listOf(SIM) else emptyList()).let { sim ->
        listOf(
            Tool("missed_calls", "See missed calls", "List the calls the user missed lately.", emptyList(), Ability.MISSED, looks = true),
            Tool("recent_calls", "See call history", "List calls of a time frame in the last ${if (days == 1) "24 hours" else "$days days"}.", listOf(Need("person", "name, part of a name, or number; leave out for everyone", optional = true), Need("kind", "which calls", listOf("all", "missed", "received", "made"), optional = true), SINCE, UNTIL), Ability.HISTORY, looks = true),
            Tool("list_sims", "See SIM cards", "List the SIM cards for calls.", emptyList(), Ability.SIMS, looks = true),
            Tool("call", "Make a call", "Call or ring someone.", listOf(Need("person", "name, relation or number")) + sim + SPEAKER, Ability.CALL),
            Tool("call_voicemail", "Call your voicemail", "Call the voicemail.", sim, Ability.CALL),
            Tool("pause_ringing", "Pause the ringing", "Pause the ringing for some seconds.", emptyList(), News.RINGING, launcherOnly = true),
            Tool("answer_call", "Answer the call", "Pick up the ringing call.", listOf(SPEAKER), Ability.ANSWER),
            Tool("end_call", "Hang up", "Hang up the call that goes on.", emptyList(), Ability.HANG_UP),
            Tool("decline_call", "Decline the call", "Decline the ringing call, with a text if wanted.", listOf(Need("message", "exact words to text the caller; leave out for none", optional = true)), Ability.HANG_UP),
            Tool("block_number", "Block or unblock a number", "Block or unblock a phone number.", listOf(Need("number", "phone number"), Need("what", "which of them", listOf("block", "unblock"))), Ability.BLOCK, destroys = true),
        )
    }

    /** What can be changed: nothing that the launcher may not see. */
    private fun fields(abilities: Set<Switch>) = FIELDS.filterValues { kind -> SEEN_WITH[kind].let { it == null || it in abilities } }.keys.toList()

    companion object {
        private val SIM = Need("sim", "name of the SIM; only if named", optional = true)
        private val SPEAKER = Need("speaker", "yes or no", listOf("yes", "no"), optional = true)
        private val SINCE = Need("since", "like 5 hours, 2 days, today, yesterday or 2026-12-31 18:00", optional = true)
        private val UNTIL = Need("until", "the same way; leave out for now", optional = true)
        private val PERSON = listOf(Need("person_id", "id from find_contact"), Need("person", "the name with that id"))

        val FIELDS = mapOf("name" to Kind.NAME, "number" to Kind.NUMBER, "email" to Kind.EMAIL, "relation" to Kind.RELATION, "company" to Kind.COMPANY, "address" to Kind.ADDRESS, "birthday" to Kind.BIRTHDAY, "note" to Kind.NOTE)

        /** The kinds of detail that need a switch of their own. */
        val SEEN_WITH = mapOf(Kind.ADDRESS to Ability.ADDRESSES, Kind.BIRTHDAY to Ability.ADDRESSES, Kind.DATE to Ability.ADDRESSES, Kind.NOTE to Ability.NOTES)
    }
}

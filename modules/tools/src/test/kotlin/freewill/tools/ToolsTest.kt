package freewill.tools

import freewill.contracts.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ToolsTest {
    private val family = Place("davx5", "family")
    private val sam = Person(
        1, "k", "Sam Frostberg", entries = listOf(Entry(7, family, "Sam")),
        details = listOf(Detail(Kind.NUMBER, "+44 7700 900112", "Mobile", true, listOf(7), 1), Detail(Kind.RELATION, "Brother"), Detail(Kind.ADDRESS, "12 Mill Lane"), Detail(Kind.BIRTHDAY, "1990-01-03"), Detail(Kind.NOTE, "Owes me a tent")),
    )
    private val contacts = Contacts(listOf(sam), listOf(Account(family, "Family", "DAVx5", Origin.SYNCED)))
    private val telling = Telling()
    private val toolbox = Toolbox()

    @Test fun `names only what is switched on`() {
        assertEquals(emptyList<Tool>(), toolbox.on(emptySet(), 30))
        assertEquals(listOf("find_contact", "find_doubles"), toolbox.on(setOf(Ability.FIND), 30).map { it.name })
        assertEquals(18, toolbox.on(Ability.entries.toSet(), 30).size)
        assertEquals(setOf("missed_calls", "recent_calls", "list_sims", "find_contact", "find_doubles", "upcoming_birthdays"), toolbox.on(Ability.entries.toSet(), 30).filter { it.looks }.map { it.name }.toSet())
    }

    @Test fun `what may not be seen can't be changed either`() {
        fun fields(vararg abilities: Ability) = toolbox.find("change_contact", abilities.toSet(), 30)!!.needs.first { it.name == "field" }.oneOf
        assertFalse("address" in fields(Ability.CHANGE) || "note" in fields(Ability.CHANGE))
        assertTrue("address" in fields(Ability.CHANGE, Ability.ADDRESSES))
    }

    @Test fun `every tool is short, and an id always comes with its name`() = toolbox.on(Ability.entries.toSet(), 30).forEach { tool ->
        assertTrue(tool.name, tool.about.split(' ').size < 12)
        tool.needs.filter { it.name.endsWith("_id") }.forEach { id -> assertTrue(tool.name, tool.needs.any { it.name == id.name.removeSuffix("_id") || id.name == "undo_id" && it.name == "what" }) }
    }

    @Test fun `tells only what its switches allow`() {
        val plain = telling.people("Sam", listOf(sam), contacts, setOf(Ability.FIND))
        assertEquals("Sam Frostberg, your brother, Mobile +44 7700 900112.", plain.sentence)
        assertFalse("Mill" in "${plain.data}" || "1990" in "${plain.data}" || "tent" in "${plain.data}")
        val all = "${telling.people("Sam", listOf(sam), contacts, Ability.entries.toSet()).data}"
        assertTrue("Mill" in all && "3 January 1990" in all && "tent" in all)
        assertEquals(Code.NOT_FOUND, assertThrows(Problem::class.java) { telling.people("X", emptyList(), contacts, emptySet()) }.code)
    }

    @Test fun `leaves empty fields out`() = assertFalse("[]" in "${telling.people("Sam", listOf(sam), contacts, setOf(Ability.FIND)).data}")

    @Test fun `tells the coming birthdays`() {
        assertEquals("Sam Frostberg on 3 January, turns 37.", telling.birthdays(10, listOf(sam), LocalDate.of(2026, 12, 27)).sentence)
        assertEquals("No birthdays in the next 2 days.", telling.birthdays(2, listOf(sam), LocalDate.of(2026, 12, 27)).sentence)
        assertThrows(Problem::class.java) { telling.birthdays(-1, listOf(sam), LocalDate.of(2026, 12, 27)) }
    }

    @Test fun `says how far back the launcher may look`() {
        fun about(days: Int) = toolbox.find("recent_calls", emptySet(), days)!!.about
        assertTrue("last 7 days" in about(7) && "last 24 hours" in about(1))
    }

    @Test fun `an id counts only with the right name`() {
        assertEquals(sam, telling.person("7", "Sam Frostberg", contacts))
        assertEquals(Code.CHANGED, assertThrows(Problem::class.java) { telling.person("7", "Ada", contacts) }.code)
        assertEquals(Code.NOT_FOUND, assertThrows(Problem::class.java) { telling.person("8", "Sam Frostberg", contacts) }.code)
    }

    @Test fun `changes a value only if the old one is right`() {
        val form = Form(7, "Sam Frostberg", sam.details.take(1), "Brother")
        assertEquals("1", telling.changed(form, sam, "number", "07700900112", "1").details.single().value)
        assertEquals("+44 7700 900112", telling.value(form, sam, "number", "07700900112"))
        assertEquals("" to "Brother", telling.value(form, sam, "email", "") to telling.value(form, sam, "relation", "brother"))
        assertEquals(2, telling.changed(form, sam, "number", "", "1").details.size)
        assertEquals("Boss", telling.changed(form, sam, "relation", "brother", "Boss").relation)
        assertEquals(Code.CHANGED, assertThrows(Problem::class.java) { telling.changed(form, sam, "number", "999", "1") }.code)
        assertEquals(Code.CHANGED, assertThrows(Problem::class.java) { telling.changed(form, sam, "name", "Ada", "Eve") }.code)
    }
}

package freewill.tools

import freewill.contracts.Ability
import freewill.contracts.Detail
import freewill.contracts.How
import freewill.contracts.Kind
import freewill.contracts.Past
import freewill.contracts.Person
import freewill.contracts.Problem
import freewill.contracts.Sim
import freewill.contracts.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class CallToolsTest {
    private val now = at("2026-12-28T12:00")
    private val personal = Sim("a", "Personal")
    private val work = Sim("b", "Work")
    private val calls = listOf(
        Past(4, "111", at("2026-12-28T10:00"), 0, How.MISSED, true, "a"),
        Past(3, "222", at("2026-12-27T09:30"), 60, How.CAME, sim = "b"),
        Past(2, "333", at("2026-12-20T09:30"), 60, How.WENT),
        Past(1, "111", at("2026-10-01T09:30"), 0, How.MISSED),
    )
    private val always = Span(0, now + 1)

    private fun at(time: String) = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun person(name: String, vararg numbers: Detail) = Person(1, name, name, details = numbers.toList())
    private fun picked(kind: String = "", span: Span = always, days: Int = 30, secret: String = "") = CallPicking().pick(calls, kind, span, days, now) { it.number == secret }.map(Past::id)

    @Test fun `never looks further back than allowed`() {
        assertEquals(listOf(4L, 3L, 2L), picked())
        assertEquals(listOf(4L), picked(days = 1))
        assertEquals(listOf(4L, 3L, 2L, 1L), picked(days = 365))
    }

    @Test fun `picks by kind and time, and leaves out secret people`() {
        assertEquals(listOf(4L), picked("missed"))
        assertEquals(listOf(3L), picked("received"))
        assertEquals(listOf(2L), picked("made"))
        assertEquals(listOf(3L), picked("all", Span(at("2026-12-27T00:00"), at("2026-12-28T00:00"))))
        assertEquals(listOf(3L, 2L), picked(secret = "111"))
    }

    @Test fun `tells the calls`() {
        val told = CallTelling(ZoneOffset.UTC).calls(calls.take(2), "", listOf(personal, work), now) { if (it == "111") "Sam" else null }
        assertEquals("2 calls: Sam today at 10:00; 222 yesterday at 09:30.", told.sentence)
        assertTrue("$told", told.data.toString().contains("sim=Personal"))
        assertEquals("There are no missed calls.", CallTelling(ZoneOffset.UTC).calls(emptyList(), "missed", emptyList(), now) { null }.sentence)
    }

    @Test fun `tells the SIMs and the usual one`() {
        assertEquals("The SIM cards are Personal and Work. Calls go out with Work.", CallTelling().sims(listOf(personal, work), work).sentence)
        assertEquals("The SIM cards are Personal and Work. The phone asks each time which to call with.", CallTelling().sims(listOf(personal, work), null).sentence)
    }

    @Test fun `warns of flight mode and of a call that goes on`() {
        assertEquals("", CallTelling().hints(false, false))
        assertEquals(" Flight mode is on, so this can only work over Wi-Fi. Another call is going on already.", CallTelling().hints(true, true))
    }

    @Test fun `what does something is never marked as only looking`() {
        val looks = Toolbox().on(Ability.entries.filter { it.ofCalls }.toSet(), 30).filter { it.looks }.map { it.name }
        assertEquals(listOf("missed_calls", "recent_calls", "list_sims"), looks)
    }

    @Test fun `never dials codes`() {
        listOf("*21*0123#", "#31#0123", "**62*123#", "tel:123", "12,34", "12;34").forEach { assertThrows(it, Problem::class.java) { Dialling().plain(it) } }
        assertEquals("+44 (0)7700 900-112", Dialling().plain(" +44 (0)7700 900-112"))
    }

    @Test fun `asks when it isn't clear who or which number`() {
        val both = listOf(person("Sam Smith"), person("Sam Jones"))
        assertTrue("Sam Jones" in assertThrows(Problem::class.java) { Dialling().person("Sam", both, true) }.message)
        assertFalse("Jones" in assertThrows(Problem::class.java) { Dialling().person("Sam", both, false) }.message)
        val two = arrayOf(Detail(Kind.NUMBER, "0111 222333", "Mobile"), Detail(Kind.NUMBER, "0444 555666", "Work"))
        assertFalse("0444" in assertThrows(Problem::class.java) { Dialling().number(person("Sam", *two), false) }.message)
        assertEquals("0444 555666", Dialling().number(person("Sam", two[0], two[1].copy(main = true)), false))
        assertEquals("0111 222333", Dialling().number(person("Sam", two[0]), false))
    }

    @Test fun `a SIM can only be named where SIMs may be seen`() {
        fun names(vararg abilities: Ability) = Toolbox().find("call", abilities.toSet(), 30)!!.needs.map { it.name }
        assertEquals(listOf("person", "speaker"), names(Ability.CALL))
        assertEquals(listOf("person", "sim", "speaker"), names(Ability.CALL, Ability.SIMS))
    }
}

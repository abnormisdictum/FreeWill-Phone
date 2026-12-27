package freewill.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ContractsTest {
    @Test fun `understands a birthday however it is written`() {
        listOf("3 May 1990", "3 may 1990", "May 3, 1990", "1990-05-03", "1990-05-03T00:00:00Z").forEach { assertEquals(it, "1990-05-03", Days.kept(it)) }
        listOf("3 May", "May 3", "--05-03").forEach { assertEquals(it, "--05-03", Days.kept(it)) }
        listOf("", "soon", "31 February 1990", "1990").forEach { assertNull(it, Days.kept(it)) }
        assertEquals("29 February", Days.said("--02-29"))
        assertEquals("sometime", Days.said("sometime"))
    }

    @Test fun `knows when a birthday comes round`() {
        val today = LocalDate.of(2026, 12, 27)
        assertEquals(today, Days.next("1990-12-27", today))
        assertEquals(LocalDate.of(2027, 5, 3), Days.next("--05-03", today))
        assertEquals(37, Days.age("1990-05-03", LocalDate.of(2027, 5, 3)))
        assertNull(Days.age("--05-03", today))
    }

    @Test fun `knows a number with and without its country code`() {
        assertTrue(same(Kind.NUMBER, "+44 7700 900112", "07700900112"))
        assertFalse(same(Kind.NUMBER, "+44 7700 900112", "07700900113"))
        assertFalse(same(Kind.NUMBER, "112", "0112"))
        assertTrue(same(Kind.EMAIL, "Sam@Example.org", "sam@example.org "))
    }

    @Test fun `says what is wrong with a detail`() {
        assertNull(fault(Kind.NUMBER, "+44 7700 900112"))
        assertNull(fault(Kind.NOTE, "One\nTwo"))
        listOf(Kind.NUMBER to "none", Kind.EMAIL to "sam", Kind.BIRTHDAY to "soon", Kind.NAME to "Sam\n", Kind.COMPANY to "x".repeat(501)).forEach { (kind, value) -> assertNotNull(value.take(9), fault(kind, value)) }
    }

    @Test fun `what was chosen for someone stays with them when their entry gets a new number`() {
        val before = Choices(shapes = mapOf(1L to Shape.LEAF), secret = setOf(1L, 2L), order = listOf(3L, 1L), away = setOf(1L))
        val after = before.followed(mapOf(1L to 9L))
        val moved = Person(5, "k", "Sam", entries = listOf(Entry(9, Place(), "Sam")))
        assertEquals(Shape.LEAF, after.shapeOf(moved))
        assertTrue(after.isSecret(moved) && after.isAway(moved))
        assertEquals(listOf(3L, 9L), after.order)
        assertEquals(before, before.followed(mapOf(7L to 8L)))
    }

    @Test fun `knows who calls, and what to call them`() {
        val sam = Person(1, "k", "Sam", details = listOf(Detail(Kind.NUMBER, "07700 900112"), Detail(Kind.NUMBER, "112")))
        val contacts = Contacts(listOf(sam))
        assertEquals(sam, contacts.who("+447700900112"))
        assertNull(contacts.who("+447700900113"))
        assertNull(contacts.who(""))
        assertEquals("Sam", nameOf(Call("1", "+447700900112", Stage.RINGING), contacts))
        assertEquals("+4420", nameOf(Call("1", "+4420", Stage.RINGING), null))
        assertEquals("Number withheld", nameOf(Call("1", "", Stage.RINGING), contacts))
    }

    @Test fun `shows the call that rings before the one that goes on`() {
        val calls = Calls(listOf(Call("1", "1", Stage.TALKING), Call("2", "2", Stage.RINGING)))
        assertEquals("2" to "1", calls.first?.id to calls.second?.id)
    }

    @Test fun `a picture always fills its window`() {
        assertEquals(Framing(zoom = 1f, x = .5f, y = 0f), Framing(zoom = 1f, x = 9f, y = 9f).kept(200, 100))
        assertEquals(Framing(zoom = 1f, x = 0f, y = .5f, turns = 1), Framing(zoom = 1f, x = 9f, y = 9f, turns = 1).kept(200, 100))
        assertEquals(.5f, Framing(zoom = 2f, x = 9f).kept(100, 100).x, .001f)
    }
}

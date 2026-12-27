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

    @Test fun `a picture always fills its window`() {
        assertEquals(Framing(zoom = 1f, x = .5f, y = 0f), Framing(zoom = 1f, x = 9f, y = 9f).kept(200, 100))
        assertEquals(Framing(zoom = 1f, x = 0f, y = .5f, turns = 1), Framing(zoom = 1f, x = 9f, y = 9f, turns = 1).kept(200, 100))
        assertEquals(.5f, Framing(zoom = 2f, x = 9f).kept(100, 100).x, .001f)
    }
}

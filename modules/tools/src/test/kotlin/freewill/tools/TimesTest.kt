package freewill.tools

import freewill.contracts.Problem
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TimesTest {
    private val past = Times(ZoneOffset.UTC)
    private fun at(time: String) = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val now = at("2026-12-28T01:30")
    private fun since(said: String) = past.span(said, "", now).since

    @Test fun `understands how long ago`() {
        listOf("5 hours", "5h", "last 5 hours", "The past 5 hours", "5 hours ago", " 5 hrs ").forEach { assertEquals(it, at("2026-12-27T20:30"), since(it)) }
        listOf("last hour", "an hour", "60 min", "1 hour").forEach { assertEquals(it, at("2026-12-28T00:30"), since(it)) }
        assertEquals(at("2026-12-26T01:30"), since("2 days"))
        assertEquals(at("2026-12-21T01:30"), since("last week"))
    }

    @Test fun `understands days and moments`() {
        assertEquals(at("2026-12-28T00:00"), since("today"))
        assertEquals(at("2026-12-27T18:00"), since("2026-12-27 18:00"))
        assertEquals(at("2026-12-27T18:00"), since("2026-12-27T18:00"))
        val yesterday = past.span("yesterday", "yesterday", now)
        assertEquals(at("2026-12-27T00:00") to at("2026-12-28T00:00"), yesterday.since to yesterday.until)
    }

    @Test fun `nothing said is all until now`() {
        val all = past.span("", "", now)
        assertEquals(true, 0L in all && now in all)
        assertEquals(now, past.span("1 hour", "now", now).until)
    }

    @Test fun `refuses what it can't read, and times the wrong way round`() {
        listOf("soon" to "", "5" to "", "2026-13-01" to "", "" to "later", "1 hour" to "2 hours", "2027-01-01" to "").forEach { (since, until) -> assertThrows("$since-$until", Problem::class.java) { past.span(since, until, now) } }
    }
}

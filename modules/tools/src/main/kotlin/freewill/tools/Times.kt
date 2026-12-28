package freewill.tools

import freewill.contracts.Code
import freewill.contracts.Problem
import freewill.contracts.Span
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Understands which time in the past someone means. "The last 5 hours" needs no clock on the side of the one who asks. */
class Times(private val zone: ZoneId = ZoneId.systemDefault()) {

    /** From [since] to [until], as said at [now]. Nothing said is from the very beginning, and until now. */
    fun span(since: String, until: String, now: Long): Span {
        val from = if (since.isBlank()) 0 else moment(since, now, ends = false)
        val to = if (until.isBlank()) now + 1 else moment(until, now, ends = true)
        if (from >= to) throw Problem("The time since has to be before now and before the time until.", Code.BAD_REQUEST)
        return Span(from, to)
    }

    /** The moment [said]. A whole day is meant from its start, or to its end when it [ends] the time. */
    private fun moment(said: String, now: Long, ends: Boolean): Long {
        val words = said.trim().lowercase()
        return now.takeIf { words == "now" } ?: ago(words, now) ?: day(words, now)?.let { startOf(if (ends) it.plusDays(1) else it) } ?: exact(words) ?: throw Problem("Write the time like 5 hours, 2 days, today, yesterday or 2026-12-31 18:00.", Code.BAD_REQUEST)
    }

    private fun ago(words: String, now: Long): Long? {
        val (count, unit) = AGO.matchEntire(words)?.destructured ?: return null
        return now - (count.toLongOrNull() ?: 1) * UNITS.getValue(unit.first())
    }

    private fun day(words: String, now: Long): LocalDate? {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (words) {
            "today" -> today
            "yesterday" -> today.minusDays(1)
            else -> parsed { LocalDate.parse(words) }
        }
    }

    private fun exact(words: String): Long? = parsed { LocalDateTime.parse(words.replace(' ', 'T').uppercase()) }?.atZone(zone)?.toInstant()?.toEpochMilli()

    private fun startOf(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun <T> parsed(read: () -> T): T? = try { read() } catch (_: DateTimeParseException) { null }

    private companion object {
        const val MINUTE_MS = 60_000L
        val AGO = Regex("(?:the )?(?:last |past )?(\\d{1,5}|an?|) ?(m|mins?|minutes?|h|hrs?|hours?|d|days?|w|weeks?)(?: ago)?")
        val UNITS = mapOf('m' to MINUTE_MS, 'h' to 60 * MINUTE_MS, 'd' to 24 * 60 * MINUTE_MS, 'w' to 7 * 24 * 60 * MINUTE_MS)
    }
}

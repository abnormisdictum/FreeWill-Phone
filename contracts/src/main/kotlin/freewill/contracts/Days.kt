package freewill.contracts

import java.time.DateTimeException
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

/** Birthdays: Android keeps them as "1990-05-03", or "--05-03" without a year; people write "3 May 1990". */
object Days {
    private val WITH_YEAR = listOf("d MMMM uuuu", "d MMM uuuu", "MMMM d uuuu", "MMM d uuuu", "uuuu-M-d").map(::format)
    private val WITHOUT_YEAR = listOf("d MMMM", "d MMM", "MMMM d", "MMM d", "--M-d").map(::format)

    private fun format(pattern: String) = DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)

    /** [written] as Android keeps it, or null when it isn't a day. */
    fun kept(written: String): String? = dayAndYear(written)?.let { (day, year) -> if (year == null) "--%02d-%02d".format(day.monthValue, day.dayOfMonth) else "%04d-%02d-%02d".format(year, day.monthValue, day.dayOfMonth) }

    /** [kept] as people write it. What can't be understood stays as it is. */
    fun said(kept: String): String = dayAndYear(kept)?.let { (day, year) -> day.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)) + (year?.let { " $it" } ?: "") } ?: kept

    /** The first time after yesterday that the day [kept] comes round. */
    fun next(kept: String, today: LocalDate): LocalDate? = dayAndYear(kept)?.first?.let { day -> day.atYear(today.year).takeIf { it >= today } ?: day.atYear(today.year + 1) }

    /** How old someone gets on [day]. */
    fun age(kept: String, day: LocalDate): Int? = dayAndYear(kept)?.second?.let { day.year - it }?.takeIf { it in 1..150 }

    private fun dayAndYear(text: String): Pair<MonthDay, Int?>? {
        // Some apps add a time, which says nothing here.
        val clean = text.trim().substringBefore('T').replace(",", "").replace(Regex("\\s+"), " ")
        return WITH_YEAR.firstNotNullOfOrNull { form -> parsed { LocalDate.parse(clean, form) } }?.let { MonthDay.from(it) to it.year }
            ?: WITHOUT_YEAR.firstNotNullOfOrNull { form -> parsed { MonthDay.parse(clean, form) } }?.let { it to null }
    }

    private fun <T> parsed(read: () -> T): T? = try {
        read()
    } catch (_: DateTimeException) {
        null
    }
}

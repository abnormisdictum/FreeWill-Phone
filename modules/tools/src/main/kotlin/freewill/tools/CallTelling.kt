package freewill.tools

import freewill.contracts.How
import freewill.contracts.Outcome
import freewill.contracts.Past
import freewill.contracts.Sim
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Puts into words and data what the launcher asked about calls. [nameOf] knows whom it may name. */
class CallTelling(private val zone: ZoneId = ZoneId.systemDefault()) {

    /** The [calls], the last one first, of which a [kind] is told, such as "missed". */
    fun calls(calls: List<Past>, kind: String, sims: List<Sim>, now: Long, nameOf: (String) -> String?): Outcome {
        val told = calls.take(MOST_CALLS)
        val what = listOf(kind, if (calls.size == 1) "call" else "calls").filter(String::isNotEmpty).joinToString(" ")
        val sentence = if (told.isEmpty()) "There are no $what." else "${calls.size} $what: " + told.take(MOST_NAMED).joinToString("; ") { "${who(it, nameOf)} ${said(it.at, now)}" } + if (calls.size > MOST_NAMED) " and more." else "."
        return Outcome(sentence, mapOf("calls" to told.map { data(it, sims, nameOf) }) + if (calls.size > told.size) mapOf("cut" to true) else emptyMap())
    }

    private fun who(call: Past, nameOf: (String) -> String?) = nameOf(call.number) ?: call.number.ifEmpty { "a hidden number" }

    private fun data(call: Past, sims: List<Sim>, nameOf: (String) -> String?): Map<String, Any> = mapOf(
        "name" to nameOf(call.number).orEmpty(), "number" to call.number, "time" to timeOf(call.at).format(EXACT), "kind" to nameOf(call.how), "sim" to sims.find { it.id == call.sim }?.name.orEmpty(),
    ).filterValues(String::isNotEmpty) + (if (call.seconds > 0) mapOf("seconds" to call.seconds) else emptyMap()) + if (call.unseen) mapOf("new" to true) else emptyMap()

    private fun nameOf(how: How) = when (how) {
        How.CAME -> "received"
        How.WENT -> "made"
        How.MISSED -> "missed"
        How.DECLINED -> "declined"
    }

    /** "yesterday at 14:12", as it is said [now]. */
    private fun said(at: Long, now: Long): String {
        val (moment, today) = timeOf(at) to timeOf(now).toLocalDate()
        return dayOf(moment.toLocalDate(), today) + " at " + moment.format(CLOCK)
    }

    private fun dayOf(day: LocalDate, today: LocalDate) = when (day) {
        today -> "today"
        today.minusDays(1) -> "yesterday"
        else -> "on " + day.format(DAY)
    }

    private fun timeOf(at: Long): LocalDateTime = Instant.ofEpochMilli(at).atZone(zone).toLocalDateTime()

    /** What to say after the words that a call is made. */
    fun hints(inFlightMode: Boolean, inCall: Boolean): String =
        (if (inFlightMode) " Flight mode is on, so this can only work over Wi-Fi." else "") + if (inCall) " Another call is going on already." else ""

    fun sims(sims: List<Sim>, usual: Sim?): Outcome {
        val sentence = when {
            sims.isEmpty() -> "There is no SIM card for calls."
            sims.size == 1 -> "There is one SIM card, ${sims.single().name}."
            else -> "The SIM cards are ${sims.joinToString(" and ") { it.name }}. " + if (usual == null) "The phone asks each time which to call with." else "Calls go out with ${usual.name}."
        }
        return Outcome(sentence, mapOf("sims" to sims.map { mapOf("name" to it.name) + if (it == usual || sims.size == 1) mapOf("usual" to true) else emptyMap() }))
    }

    private companion object {
        const val MOST_CALLS = 50
        const val MOST_NAMED = 5
        val EXACT: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.ENGLISH)
    }
}

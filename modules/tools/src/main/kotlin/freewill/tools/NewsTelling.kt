package freewill.tools

import freewill.contracts.Call
import freewill.contracts.Contacts
import freewill.contracts.Person
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Puts into words for the launcher who calls or called. A number is never said. */
class NewsTelling(private val zone: ZoneId = ZoneId.systemDefault()) {

    /** [call] is the last one that rang, and [rings] whether it still does. [open] are the contacts as the launcher may see them, [whole] all of them. */
    fun ringing(call: Call?, rings: Boolean, whole: Contacts?, open: Contacts?): Map<String, String> = mapOf(
        "id" to call?.id.orEmpty(), "name" to call?.let { nameOf(it, whole, open) }.orEmpty(), "relation" to call?.let { personOf(it, open)?.relation }.orEmpty(), "sim" to call?.sim.orEmpty(), "state" to if (rings) "ringing" else "over",
    )

    /** [call] was missed [at] that time, in milliseconds. */
    fun missed(call: Call?, at: Long, whole: Contacts?, open: Contacts?): Map<String, String> = mapOf(
        "id" to call?.id.orEmpty(), "name" to call?.let { nameOf(it, whole, open) }.orEmpty(), "time" to if (call == null) "" else DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(at).atZone(zone).truncatedTo(ChronoUnit.SECONDS)),
    )

    private fun personOf(call: Call, contacts: Contacts?): Person? = contacts?.who(call.number)

    /** Someone whom the launcher may not know, or whose card has only a number for a name, is "Someone". */
    private fun nameOf(call: Call, whole: Contacts?, open: Contacts?): String = when {
        call.number.isEmpty() -> "A hidden number"
        whole != null && personOf(call, whole) == null -> "Someone who isn’t in your contacts"
        else -> personOf(call, open)?.name?.takeIf { it.any(Char::isLetter) } ?: "Someone"
    }
}

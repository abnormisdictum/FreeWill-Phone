package freewill.consent

import android.os.SystemClock
import java.util.UUID

/** Keeps the questions that wait for the person's yes, each under a code that works once and not for long. They are only in memory, so after a restart no code works. */
class Codes(private val now: () -> Long = SystemClock::elapsedRealtime) {
    private class Waiting(val tool: String, val values: Map<String, String>, val question: String, val since: Long)

    private val waiting = LinkedHashMap<String, Waiting>()

    /** The new code for the [question] whether [tool] may be done with [values]. */
    @Synchronized fun make(tool: String, values: Map<String, String>, question: String): String {
        val code = UUID.randomUUID().toString()
        waiting[code] = Waiting(tool, values, question, now())
        if (waiting.size > MOST) waiting.remove(waiting.keys.first())
        return code
    }

    /** Uses up [code], whatever comes of it. Gives its question, or null when the code isn't one for [tool] with [values] now. */
    @Synchronized fun take(code: String, tool: String, values: Map<String, String>): String? =
        waiting.remove(code)?.takeIf { it.tool == tool && it.values == values && now() - it.since <= LIFE_MS }?.question

    companion object {
        const val LIFE_MS = 5 * 60 * 1000L
        const val MOST = 20
    }
}

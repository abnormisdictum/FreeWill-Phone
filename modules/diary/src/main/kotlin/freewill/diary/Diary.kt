package freewill.diary

import freewill.contracts.Deed
import java.io.File
import org.json.JSONObject

/** The list of what the launcher did here, kept for [DAYS] days in a [file] of this app. */
class Diary(private val file: File, private val now: () -> Long = System::currentTimeMillis) {

    @Synchronized fun note(what: String, result: String) = write(read() + Deed(now(), what, result))

    /** The deeds of the last days, the oldest first. */
    @Synchronized fun read(): List<Deed> = if (!file.exists()) emptyList() else file.readLines().filter(String::isNotBlank).map(::deed).filter { it.at > now() - KEPT_MS }.takeLast(MOST)

    @Synchronized fun clear() { file.delete() }

    private fun write(deeds: List<Deed>) = file.writeText(deeds.joinToString("\n") { JSONObject().put("at", it.at).put("what", it.what).put("result", it.result).toString() })

    private fun deed(line: String) = JSONObject(line).run { Deed(getLong("at"), getString("what"), getString("result")) }

    companion object {
        const val DAYS = 30
        private const val KEPT_MS = DAYS * 24 * 60 * 60 * 1000L
        private const val MOST = 2_000
    }
}

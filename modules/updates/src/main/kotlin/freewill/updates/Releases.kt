package freewill.updates

import freewill.contracts.Problem
import freewill.contracts.Release
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads what GitHub answers at [link] about the newest release, for the app in version [current].
 * Its APK has the name that [nameOf] makes of a version, and has to be somewhere under [files].
 */
class Releases(private val current: String, val link: String, private val files: String, private val nameOf: (String) -> String) {

    /** The release in [answer]; null when it isn't newer than this app. */
    fun newer(answer: String): Release? {
        val newest = JSONObject(answer)
        val version = newest.getString("tag_name").removePrefix("v")
        return if (isNewer(version, current)) release(version, newest.getJSONArray("assets")) else null
    }

    private fun release(version: String, assets: JSONArray): Release {
        val file = (0 until assets.length()).map(assets::getJSONObject).find { it.getString("name") == nameOf(version) } ?: throw Problem("Version $version is out, but it has no file for this app yet.")
        val link = file.getString("browser_download_url")
        val print = file.optString("digest").removePrefix("sha256:")
        if (!link.startsWith(files, ignoreCase = true) || !PRINT.matches(print)) throw Problem("Version $version can't be checked, so it isn't offered.")
        return Release(version, link, file.getLong("size"), print)
    }

    private companion object {
        val PRINT = Regex("[0-9a-f]{64}")
    }
}

/** Whether version [one] comes after [other], number by number: 0.2.10 comes after 0.2.9. */
internal fun isNewer(one: String, other: String): Boolean {
    val (first, second) = numbers(one) to numbers(other)
    val at = (0 until maxOf(first.size, second.size)).find { first.getOrElse(it) { 0 } != second.getOrElse(it) { 0 } } ?: return false
    return first.getOrElse(at) { 0 } > second.getOrElse(at) { 0 }
}

private fun numbers(version: String) = version.split('.').map { it.toIntOrNull() ?: 0 }

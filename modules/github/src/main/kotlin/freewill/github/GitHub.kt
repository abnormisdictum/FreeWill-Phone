package freewill.github

import freewill.contracts.Problem
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The app's only way to the internet, which leads to GitHub and nowhere else. [allowed] says which addresses it may open. */
class GitHub(private val allowed: (URL) -> Boolean = { it.protocol == "https" && it.host in HOSTS }) {

    /** Downloads [link] into [to]; [onBytes] hears how much of it is here. */
    suspend fun fetch(link: String, to: File, onBytes: (Long) -> Unit = {}) = withContext(Dispatchers.IO) {
        var address = link
        repeat(MOST_HOPS) {
            val connection = open(address)
            address = whileWanted(connection) { onwards(connection).also { next -> if (next == null) save(connection, to, onBytes) } } ?: return@withContext
        }
        throw Problem("GitHub leads in circles. Please try again later.")
    }

    private fun open(address: String): HttpURLConnection {
        val url = URL(address)
        if (!allowed(url)) throw Problem("GitHub leads on to ${url.host}. The app doesn't follow it there.")
        return (url.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = CONNECT_MS
            readTimeout = READ_MS
            // Android's own would tell which phone this is.
            setRequestProperty("User-Agent", "Gjallarhorn-Phone")
        }
    }

    /** Where the answer sends us on to; null when it is the file itself. */
    private fun onwards(answer: HttpURLConnection): String? = if (answer.responseCode in 300..399) URI(answer.url.toString()).resolve(answer.getHeaderField("Location").orEmpty()).toString() else null

    private fun save(answer: HttpURLConnection, to: File, onBytes: (Long) -> Unit) {
        val code = answer.responseCode
        if (code !in 200..299) throw Problem(if (code == 404) "There is no release on GitHub yet." else "GitHub answered with an error ($code). Please try again later.")
        val piece = ByteArray(1 shl 16)
        var bytes = 0L
        val source = answer.inputStream
        to.outputStream().use { file ->
            while (true) {
                val more = source.read(piece)
                if (more < 0) break
                file.write(piece, 0, more)
                bytes += more
                onBytes(bytes)
            }
        }
    }

    /** Runs [work], and closes [connection] the moment it is cancelled: a blocked read notices nothing else. */
    private suspend fun <T> whileWanted(connection: HttpURLConnection, work: () -> T): T = coroutineScope {
        val closer = launch(start = CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { connection.disconnect() } }
        try {
            work()
        } catch (failure: IOException) {
            ensureActive() // closed because it is no longer wanted: that is no failure
            throw Problem("GitHub can't be reached, or the connection was lost. Please try again later.", cause = failure)
        } finally {
            closer.cancel()
        }
    }

    private companion object {
        /** GitHub itself, and where it keeps the files of releases. */
        val HOSTS = setOf("api.github.com", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
        const val CONNECT_MS = 15_000
        const val READ_MS = 60_000
        const val MOST_HOPS = 5
    }
}

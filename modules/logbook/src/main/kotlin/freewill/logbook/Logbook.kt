package freewill.logbook

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Notes on this phone what the app does and what goes wrong, for the person to share when something
 * fails. It never leaves by itself. With [verbose] it also notes every small step. Phone numbers are never in it.
 */
class Logbook(private val context: Context, private val system: (Long) -> String = ::systemNotes, private val verbose: () -> Boolean) {
    private val file = File(context.filesDir, "log.txt")
    private val older = File(context.filesDir, "log-older.txt")

    /** When the person last cleared the log. Nothing from before is shown or shared. */
    private val cleared = File(context.filesDir, "log-cleared.txt")

    fun note(text: String, fault: Throwable? = null) = write(text + fault?.let { "\n" + Log.getStackTraceString(it) }.orEmpty())

    /** Notes a small [step], if the person wants those. */
    fun detail(step: String) { if (verbose()) write(step) }

    /** From now on, notes what ends the app before it ends. */
    fun watchCrashes() {
        val usual = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, fault ->
            note("The app crashed in ${thread.name}", fault)
            usual?.uncaughtException(thread, fault)
        }
    }

    /** All there is to share: the phone, how the app ended lately, its notes, and what Android noted about it. */
    fun read(): String = listOf(
        "THIS PHONE" to aboutPhone(context),
        "HOW THE APP ENDED LATELY" to lastEnds(context, clearedAt()),
        "ITS NOTES" to notes(),
        "ANDROID'S NOTES ABOUT IT" to system(clearedAt()),
    ).joinToString("\n\n") { (title, text) -> "== $title ==\n${text.trim().ifEmpty { "Nothing." }}" }.let(::withoutNumbers)

    /** The app's own last notes, as many as fit in [most] letters. */
    fun latest(most: Int): String = notes().takeLast(most)

    /** Lets the person choose where the log goes. */
    fun share() {
        val shared = File(context.cacheDir, "log/gjallarhorn-phone-log.txt").apply { parentFile?.mkdirs(); writeText(read()) }
        val link = FileProvider.getUriForFile(context, "${context.packageName}.log", shared)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, link).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("", link)
        context.startActivity(Intent.createChooser(send, "Share the log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Empties the log. What Android keeps can't be deleted, so it is left out from now on. */
    @Synchronized fun clear() {
        cleared.writeText("${System.currentTimeMillis()}")
        file.delete()
        older.delete()
        File(context.cacheDir, "log").deleteRecursively()
    }

    private fun clearedAt() = if (cleared.exists()) cleared.readText().toLongOrNull() ?: 0 else 0

    @Synchronized private fun notes() = listOf(older, file).filter(File::exists).joinToString("") { it.readText() }

    /** A full phone must not stop the app: then there is no note. */
    @Synchronized private fun write(text: String) {
        try {
            if (file.length() > MOST_BYTES) file.renameTo(older)
            file.appendText("${LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS)}  ${withoutNumbers(text)}\n")
        } catch (failure: IOException) {
            Log.w("GjallarhornPhone", "No note was made", failure)
        }
    }

    private fun withoutNumbers(text: String) = text.replace(NUMBERS, "[number]")

    private companion object {
        const val MOST_BYTES = 1_000_000L

        /** Seven digits or more in a row, or as many with spaces or dashes after a plus. */
        val NUMBERS = Regex("\\+\\d(?:[ ()-]?\\d){6,}|\\d{7,}")
    }
}

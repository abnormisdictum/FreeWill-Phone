package freewill.logbook

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 36])
class LogbookTest {
    private val app = RuntimeEnvironment.getApplication() as Application
    private var verbose = false
    private val log = Logbook(app) { verbose }

    @Test fun `notes small steps only when asked to`() {
        log.detail("small step")
        verbose = true
        log.detail("next step")
        assertFalse("small step" in log.read())
        assertTrue("next step" in log.read())
    }

    @Test fun `keeps notes for the next start, without phone numbers`() {
        log.note("Calling +46 70-174 06 21", IllegalStateException("tel:%2B46701740621 is busy, 0701740621 too"))
        val later = Logbook(app) { false }.read()
        assertTrue(later, "Calling [number]" in later && "is busy, [number] too" in later)
        assertFalse("1740621" in later || "174 06" in later)
        assertTrue("times stay readable", Regex("""20\d\d-\d\d-\d\dT\d\d:\d\d""").containsMatchIn(later))
    }

    @Test fun `notes a crash, and leaves the rest to Android`() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        var passedOn = false
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> passedOn = true }
            log.watchCrashes()
            Thread { error("no owner") }.apply { start(); join() }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
        assertTrue(passedOn && "crashed" in log.read() && "no owner" in log.read())
    }

    @Test fun `stays small, and can be cleared`() {
        repeat(5) { log.note("x".repeat(900_000)) }
        assertTrue(app.filesDir.listFiles()!!.sumOf { it.length() } < 4_000_000)
        log.clear()
        assertFalse("xxx" in log.read())
    }

    @Test fun `once cleared, nothing from before is read or shared, also not from Android or after a new start`() {
        val android = { since: Long -> if (since == 0L) "old line of Android" else "" }
        if (Build.VERSION.SDK_INT >= 30) ended(7, System.currentTimeMillis() - 1000)
        val log = Logbook(app, android) { false }
        log.note("old note")
        File(app.cacheDir, "log").apply { mkdirs(); resolve("shared.txt").writeText("old note") }
        fun old(text: String) = listOf("old line of Android", "old note", "status 7").filter { it in text }
        assertEquals(if (Build.VERSION.SDK_INT >= 30) 3 else 2, old(log.read()).size)

        log.clear()
        assertFalse(File(app.cacheDir, "log").exists())
        val later = Logbook(app, android) { false }
        assertEquals(emptyList<String>(), old(later.read()))
        assertEquals("", later.latest(100))
        later.note("new note")
        if (Build.VERSION.SDK_INT >= 30) { ended(8, System.currentTimeMillis() + 1000); assertTrue("status 8" in later.read()) }
        later.share()
        // The chosen app may read what is shared.
        @Suppress("DEPRECATION") val send = shadowOf(app).nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION") val link = send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        assertEquals("content", link.scheme)
        val shared = app.contentResolver.openInputStream(link)!!.reader().readText()
        assertEquals(emptyList<String>(), old(shared))
        assertTrue("new note" in shared)
    }

    @Test fun `asks Android for a time, never for a number of lines`() {
        assertEquals("0.000", logcatTime(0))
        assertEquals("1798495433.007", logcatTime(1_798_495_433_007))
    }

    /** Android remembers that the app crashed [at] a moment. */
    private fun ended(status: Int, at: Long) = shadowOf(app.getSystemService(ActivityManager::class.java)).addApplicationExitInfo(
        ApplicationExitInfoBuilder.newBuilder().setProcessName("freewill").setReason(ApplicationExitInfo.REASON_CRASH).setStatus(status).setTimestamp(at).build(),
    )
}

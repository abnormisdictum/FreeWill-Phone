package freewill.logbook

import android.app.Application
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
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

    @Test fun `shares a file that the chosen app may read`() {
        log.note("Hello")
        log.share()
        val send = shadowOf(app).nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val link = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("content", link.scheme)
        assertTrue("Hello" in app.contentResolver.openInputStream(link)!!.reader().readText())
    }

    @Test fun `stays small, and can be cleared`() {
        repeat(5) { log.note("x".repeat(900_000)) }
        assertTrue(app.filesDir.listFiles()!!.sumOf { it.length() } < 4_000_000)
        log.clear()
        assertFalse("xxx" in log.read())
    }
}

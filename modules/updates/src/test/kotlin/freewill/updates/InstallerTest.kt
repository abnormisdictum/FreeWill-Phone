package freewill.updates

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import freewill.contracts.Problem
import freewill.contracts.Release
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class InstallerTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val installer = Installer(app)
    private val apk = installer.fileFor("2.apk").apply { writeText("apk") }
    private val print = MessageDigest.getInstance("SHA-256").digest("apk".toByteArray()).joinToString("") { "%02x".format(it) }

    private fun answer(status: Int) = Intent().putExtra(PackageInstaller.EXTRA_STATUS, status)

    @Test fun `opens Android's question and waits for the answer`() {
        val question = Intent("android.question")
        assertFalse(installer.isDone(answer(PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(Intent.EXTRA_INTENT, question)))
        assertEquals("android.question", shadowOf(app).nextStartedActivity.action)
        assertTrue(installer.isDone(answer(PackageInstaller.STATUS_SUCCESS)))
    }

    @Test fun `says why Android refused`() {
        val refusal = assertThrows(Problem::class.java) { installer.isDone(answer(PackageInstaller.STATUS_FAILURE_CONFLICT)) }
        assertEquals(reason(PackageInstaller.STATUS_FAILURE_CONFLICT), refusal.message)
    }

    @Test fun `a file with another fingerprint never reaches Android`() {
        assertThrows(Problem::class.java) { runBlocking { installer.install(apk, Release("2", "", 3, "ab".repeat(32))) } }
        assertFalse(apk.exists())
        assertTrue(app.packageManager.packageInstaller.mySessions.isEmpty())
    }

    @Test fun `keeps one file only`() {
        installer.fileFor("3.apk")
        assertFalse(apk.exists())
    }
}

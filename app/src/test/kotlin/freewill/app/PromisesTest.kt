package freewill.app

import android.content.Context
import android.content.pm.PackageManager
import freewill.contracts.Choices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What the app promises, checked in the manifest that all modules and libraries were merged into. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class PromisesTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val all = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.MATCH_DISABLED_COMPONENTS)

    @Test fun `it can only reach contacts and calls, and GitHub for its own updates`() =
        assertEquals(setOf(
            "READ_CONTACTS", "WRITE_CONTACTS", "CALL_PHONE", "READ_PHONE_STATE", "READ_CALL_LOG", "WRITE_CALL_LOG",
            "POST_NOTIFICATIONS", "USE_FULL_SCREEN_INTENT", "WAKE_LOCK", "VIBRATE", "INTERNET", "REQUEST_INSTALL_PACKAGES", "UPDATE_PACKAGES_WITHOUT_USER_ACTION",
        ).map { "android.permission.$it" }.toSet(), all.requestedPermissions.orEmpty().filter { it.startsWith("android.permission.") }.toSet())

    @Test fun `it never looks for updates unasked`() = assertEquals(0, Choices().lookEvery)

    @Test fun `the door for the launcher is closed at first, and is the only one`() {
        val open = all.providers.orEmpty().filter { it.exported }
        assertEquals(listOf("${context.packageName}.launcher"), open.map { it.authority })
        assertFalse(open.single().enabled)
        // Android hands over the calls through this one, and only Android may use it.
        assertEquals(listOf("freewill.calls.CallService" to "android.permission.BIND_INCALL_SERVICE"), all.services.orEmpty().filter { it.exported }.map { it.name to it.permission })
        // The one below comes with a library, and only Android itself may call it.
        assertEquals(emptyList<String>(), all.receivers.orEmpty().filter { it.exported && it.permission != "android.permission.DUMP" }.map { it.name })
    }
}

package freewill.app

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import freewill.contracts.Event
import freewill.contracts.Page
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The button itself, with the whole app behind it: what the person then sees, and what they would share. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 36], application = PhoneApp::class, qualifiers = "w411dp-h891dp-port-xhdpi")
class ClearLogTest {
    private val app = RuntimeEnvironment.getApplication() as PhoneApp
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun `clearing the debug log empties the page that shows it`() {
        app.modules.note("something old")
        app.orchestrator.on(Event.Go(Page.LOG))
        rule.waitUntil(5_000) { "something old" in app.view.value.log }
        rule.onNodeWithText("something old", substring = true).assertExists()
        rule.onNodeWithText("Clear it").performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("The log is cleared.").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Nothing yet.").assertExists()
        rule.onNodeWithText("something old", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Share the log").performScrollTo().performClick()
        val shared = File(app.cacheDir, "log/gjallarhorn-phone-log.txt")
        rule.waitUntil(5_000) { shared.length() > 0 }
        assertFalse("something old" in shared.readText())
    }
}

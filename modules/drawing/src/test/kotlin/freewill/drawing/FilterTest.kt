package freewill.drawing

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import freewill.contracts.Counts
import freewill.contracts.Event
import freewill.contracts.Filter
import freewill.contracts.Page
import freewill.contracts.View
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The bubble with the filter, and what it changes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class FilterTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val work = Sample.contacts.accounts[1].place
    private var view by mutableStateOf(Sample.view(Page.PEOPLE).copy(counts = Counts(mapOf(Sample.contacts.accounts[0].place to 9, work to 5), 13, mapOf("Close family" to 1), 13)))

    private fun show() = rule.setContent { FreeWillScreen(view, Sample::photo) { if (it is Event.Show) view = view.copy(filter = it.filter) } }
    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun choose(text: String) = rule.onAllNodes(hasText(text) and hasAnyAncestor(isPopup())).onLast().performClick()
    private fun button(name: String) = rule.onNodeWithContentDescription(name)
    private fun keep(name: String, last: Boolean = false) = rule.onAllNodes(isPopup()).let { if (last) it.onLast() else it.onFirst() }.captureToImage().asAndroidBitmap()
        .let { picture -> File("build/pages").apply { mkdirs() }.resolve("$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    @Test fun `an account and a group are chosen together, and taken off at once`() {
        show()
        button("Filter").performClick()
        button("List or account").performClick()
        keep("filter-list", last = true)
        choose("Work")
        assertEquals(Filter(work), view.filter)
        button("Group").performClick()
        choose("Climbing") // nobody would be left, but it can be chosen
        keep("filter-open")
        assertEquals(Filter(work, "Climbing"), view.filter)
        tap("Show everyone")
        assertEquals(Filter(), view.filter)
    }

    @Test fun `a line says what is on, and Everyone takes it off`() {
        view = view.copy(filter = Filter(work, "Climbing"), shown = emptyList(), letters = emptyList())
        show()
        button("Filter, 2 chosen").assertExists()
        rule.onNodeWithText("Nobody is in Work and Climbing.").assertExists()
        tap("Everyone")
        assertEquals(Filter(), view.filter)
        rule.onNodeWithText("Everyone").assertDoesNotExist()
    }

    @Test fun `with one account and no group there is no filter`() {
        view = view.copy(contacts = Sample.contacts.copy(accounts = Sample.contacts.accounts.take(1), groups = emptyList()))
        show()
        button("Filter").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun `it opens sideways too`() = opened("filter-side")
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun `and on a tablet`() = opened("filter-wide")
    @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") fun `and with large letters`() { RuntimeEnvironment.setFontScale(1.5f); opened("filter-small") }

    private fun opened(name: String) {
        view = view.copy(filter = Filter(work))
        show()
        button("Filter, 1 chosen").performClick()
        keep(name)
        tap("Show everyone")
        assertEquals(Filter(), view.filter)
    }
}

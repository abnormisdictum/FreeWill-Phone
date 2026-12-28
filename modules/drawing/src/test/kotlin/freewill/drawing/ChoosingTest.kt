package freewill.drawing

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import freewill.contracts.Accent
import freewill.contracts.Event
import freewill.contracts.Page
import freewill.contracts.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Choosing a theme and a colour, and a list of people found, by touch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class ChoosingTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun `a theme and an accent colour can be chosen`() {
        var view by mutableStateOf(Sample.view(Page.SHOWN))
        rule.setContent { FreeWillScreen(view, Sample::photo) { event -> if (event is Event.Choose) view = view.copy(choices = event.choices) else if (event is Event.Go) view = view.copy(trail = view.trail + event.page) } }
        rule.onNodeWithText("Theme and colours").performScrollTo().performClick()
        Theme.entries.zip(listOf("Like the phone", "Light", "Dark", "Black", "High contrast", "Wallpaper colours")).reversed().forEach { (theme, name) ->
            rule.onNodeWithText(name).performScrollTo().performClick().assertIsSelected()
            assertEquals(theme, view.choices.theme)
        }
        Accent.entries.reversed().forEach { accent ->
            rule.onNodeWithText(accent.name.lowercase().replaceFirstChar(Char::uppercase)).performScrollTo().performClick().assertIsSelected()
            assertEquals(accent, view.choices.accent)
        }
    }

    @Test fun `the cog leads to the settings, and from there to the debug log`() {
        var view by mutableStateOf(Sample.view(Page.PEOPLE))
        val done = mutableListOf<Event>()
        rule.setContent { FreeWillScreen(view, Sample::photo) { event -> done += event; if (event is Event.Choose) view = view.copy(choices = event.choices) else if (event is Event.Go) view = view.copy(trail = view.trail + event.page) } }
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Debug log").performScrollTo().performClick()
        assertEquals(Page.LOG, view.page)
        rule.onNodeWithText("Verbose").performScrollTo().performClick()
        assertTrue(view.choices.verbose)
        rule.onNodeWithText("Share the log").performScrollTo().performClick()
        assertEquals(Event.ShareLog, done.last())
        rule.onNodeWithText("Clear it").performScrollTo().performClick()
        assertEquals(Event.ClearLog, done.last())
    }

    @Test fun `the people found are shown without letters, in the order given`() {
        val all = Sample.view(Page.PEOPLE)
        val found = all.shown.distinctBy { it.name }.filter { one -> all.shown.none { it !== one && one.name in it.name } }.reversed()
        rule.setContent { FreeWillScreen(all.copy(query = "a", shown = found, letters = found.map { "" }), Sample::photo) {} }
        val tops = found.take(3).map { rule.onNodeWithText(it.name).fetchSemanticsNode().positionInRoot.y }
        assertTrue(tops == tops.sorted())
    }
}

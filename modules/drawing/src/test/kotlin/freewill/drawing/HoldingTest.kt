package freewill.drawing

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import freewill.contracts.Event
import freewill.contracts.Page
import freewill.contracts.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** What a long press does: the menu, and favourites that are carried to another place. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class HoldingTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val events = mutableListOf<Event>()

    private fun show(view: View) = rule.setContent { FreeWillScreen(view, Sample::photo, events::add) }

    /** The order that was chosen last, by name. */
    private fun order() = (events.last() as Event.Choose).choices.order.map { Sample.contacts.find(it)!!.short }

    @Test fun `someone who is held has a menu`() {
        show(Sample.view(Page.PEOPLE))
        rule.onNodeWithText("Ben Achterberg").performTouchInput { longClick() }
        File("build/pages").apply { mkdirs() }.resolve("menu.png").outputStream().use { rule.onNode(isPopup()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        rule.onNodeWithText("Move to another account").performClick()
        rule.onNode(hasText("Work") and hasAnyAncestor(isDialog())).performClick()
        val move = events.single() as Event.Move
        assertEquals("Ben Achterberg" to "work", move.person.name to move.to.name)
    }

    @Test fun `a favourite that is held and let go has the menu too, and isn't opened`() {
        show(Sample.view(Page.FAVOURITES))
        rule.onNodeWithText("Ada").performTouchInput { longClick() }
        rule.onNodeWithText("Hide").performClick()
        assertEquals("Ada Moreau", (events.single() as Event.Hide).person.name)
    }

    @Test fun `a favourite can be carried to another place`() {
        show(Sample.view(Page.FAVOURITES))
        val way = rule.onNodeWithText("Ines").fetchSemanticsNode().positionInRoot - rule.onNodeWithText("Ada").fetchSemanticsNode().positionInRoot
        rule.onNodeWithText("Ada").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(10) { moveBy(Offset(way.x / 10, way.y / 10)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf("Carlos", "Ines", "Ada", "Mei", "Sam"), order())
        assertTrue(events.none { it is Event.Open })
    }

    @Test fun `a favourite can be moved without dragging`() {
        show(Sample.view(Page.FAVOURITES))
        val first = rule.onNode(SemanticsMatcher("can only be moved back") { node -> node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label } == listOf("Move back") }).fetchSemanticsNode()
        rule.runOnUiThread { first.config[SemanticsActions.CustomActions].single().action() }
        assertEquals("Carlos", order().first())
    }
}

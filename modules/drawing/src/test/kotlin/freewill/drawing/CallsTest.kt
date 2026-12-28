package freewill.drawing

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import freewill.contracts.Act
import freewill.contracts.Event
import freewill.contracts.How
import freewill.contracts.Page
import freewill.contracts.Past
import freewill.contracts.PhoneEvent
import freewill.contracts.Stage
import freewill.contracts.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isPopup
import java.io.File

/** What the pages for calls do when they are tapped. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class CallsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val events = mutableListOf<Event>()
    private val acts = mutableListOf<Act>()

    private fun call(view: View) = rule.setContent { CallScreen(view, Sample::photo, acts::add, events::add) {} }
    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun key(name: String) = rule.onNodeWithContentDescription(name)

    @Test fun `the keypad writes a number and calls it`() {
        rule.setContent { FreeWillScreen(Sample.view(Page.KEYPAD).copy(given = null, dialled = emptyList()), Sample::photo, events::add) }
        key("0").performTouchInput { longClick() }
        listOf("4", "4", "Hash", "2").forEach { key(it).performClick() }
        key("Take the last key back").performClick()
        key("Calls with Telenor SE").performClick()
        key("Calls with airtel").assertExists()
        tap("Call")
        key("Calls with Telenor SE").assertExists() // for that call alone
        assertEquals("+44#" to "airtel", events.filterIsInstance<PhoneEvent.Dial>().single().let { it.number to it.sim?.name })
    }

    @Test fun `someone found is called with the chosen SIM`() {
        rule.setContent { FreeWillScreen(Sample.view(Page.KEYPAD), Sample::photo, events::add) }
        key("Calls with Telenor SE").performClick()
        tap("Ada Moreau")
        assertEquals("airtel", events.filterIsInstance<PhoneEvent.Dial>().single().sim?.name)
    }

    @Test fun `without a change, or where Android asks, no SIM is named`() {
        rule.setContent { FreeWillScreen(Sample.view(Page.KEYPAD).copy(usualSim = null), Sample::photo, events::add) }
        listOf("Asks which SIM at each call", "Calls with airtel", "Calls with Telenor SE").forEach { key(it).performClick() }
        key("Asks which SIM at each call").assertExists()
        tap("Call")
        assertEquals(null, events.filterIsInstance<PhoneEvent.Dial>().single().sim)
    }

    @Test fun `the SIMs can be seen, chosen, and changed in Android`() {
        rule.setContent { FreeWillScreen(Sample.view(Page.KEYPAD), Sample::photo, events::add) }
        key("Calls with Telenor SE").performTouchInput { longClick() }
        File("build/pages").apply { mkdirs() }.resolve("sims.png").outputStream().use { rule.onNode(isPopup()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        tap("airtel")
        key("Calls with airtel").performTouchInput { longClick() }
        tap("Change the default")
        assertEquals(PhoneEvent.ChangeUsualSim, events.last())
    }

    @Test fun `with one SIM there is nothing to choose`() {
        rule.setContent { FreeWillScreen(Sample.view(Page.KEYPAD).copy(sims = Sample.SIMS.take(1), usualSim = null), Sample::photo, events::add) }
        rule.onNodeWithContentDescription("Asks which SIM at each call").assertDoesNotExist()
    }

    @Test fun `what fits the keys is marked`() {
        assertEquals("70 174 06", "070 174 06 21".substring(placeInNumber("7017406", "070 174 06 21")!!))
        assertEquals("70 174", "+46 70 174 06 21".substring(placeInNumber("070174", "+46 70 174 06 21")!!))
        assertEquals("Sam", "Dr Sam Okafor".substring(placeInName("726", "Dr Sam Okafor")!!))
        assertEquals("Tomá", "Tomás Rey".substring(placeInName("8662", "Tomás Rey")!!))
        assertEquals(null, placeInName("999", "Sam"))
    }

    @Test fun `a call that rings can be answered`() {
        call(Sample.call(Stage.RINGING))
        tap("Answer")
        assertEquals(listOf<Act>(Act.Answer("1")), acts)
    }

    @Test fun `or declined with a text`() {
        call(Sample.call(Stage.RINGING))
        tap("Can’t talk")
        assertEquals(listOf<Act>(Act.Decline("1", "Can’t talk")), acts)
    }

    @Test fun `in a call the keys, the sound and hanging up work`() {
        call(Sample.call(Stage.TALKING))
        tap("Mute")
        tap("Speaker")
        tap("Keypad")
        key("5").performClick()
        tap("Hang up")
        assertEquals(listOf(Act.Mute(true), Act.Through(freewill.contracts.Route.EAR), Act.Tone("1", '5'), Act.HangUp("1")), acts)
    }

    @Test fun `with a headset the sound is chosen from a list`() {
        call(Sample.call(Stage.TALKING).let { it.copy(calls = it.calls.copy(routes = freewill.contracts.Route.entries)) })
        tap("Sound")
        tap("Bluetooth")
        assertEquals(listOf<Act>(Act.Through(freewill.contracts.Route.BLUETOOTH)), acts)
    }

    @Test fun `the keys can be hidden again, and keep the call in sight`() {
        call(Sample.call(Stage.TALKING))
        tap("Keypad")
        listOf("2", "4").forEach { key(it).performClick() }
        rule.onNodeWithText("Pressed: 24").assertExists()
        rule.activity.window.decorView.let { root -> Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { picture -> rule.runOnUiThread { root.draw(android.graphics.Canvas(picture)) }; File("build/pages").apply { mkdirs() }.resolve("call-keys.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
        tap("Hide keys")
        tap("Hold")
        assertEquals(Act.Hold("1", true), acts.last())
    }

    @Test fun `white words can be read on every colour, and a name keeps its own`() {
        val colours = listOf(0xFFFFFFFF, 0xFFFFFF00, 0xFF00FFFF, 0xFF808080, 0xFF000000).map { calm(androidx.compose.ui.graphics.Color(it)) } + ('a'..'z').map { plainLook("$it").near }
        colours.forEach { assertTrue("$it", contrast(androidx.compose.ui.graphics.Color.White, it) >= 4.5f) }
        assertEquals(plainLook("Hugo Marsh").near, plainLook("Hugo Marsh").near)
    }

    @Test fun `equal calls after each other are one line`() {
        val runs = runsOf(listOf(Past(1, "1", 9_000_000, 0, How.MISSED), Past(2, "1", 8_000_000, 0, How.MISSED), Past(3, "1", 7_000_000, 5, How.CAME), Past(4, "2", 6_000_000, 5, How.CAME)))
        assertEquals(listOf(2, 1, 1), runs.map { it.size })
        assertTrue(missed(runs.first()).startsWith("Missed twice, "))
        assertEquals(listOf("0:05", "4:12", "1:00:01"), listOf(5L, 252L, 3601L).map(::clock))
    }
}

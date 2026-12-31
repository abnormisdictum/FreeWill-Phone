package freewill.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import freewill.contracts.Accent
import freewill.contracts.Choices
import freewill.contracts.Given
import freewill.contracts.Filter
import freewill.contracts.Page
import freewill.contracts.Route
import freewill.contracts.Stage
import freewill.contracts.Theme
import freewill.contracts.View
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import freewill.contracts.Event
import freewill.contracts.Release
import org.junit.Assert.assertEquals
import freewill.contracts.Update

/** Draws pages and keeps the pictures in build/pages to look at. Each kind of window has a class of its own, so that they run side by side. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class Pages {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    protected fun everyPage(room: String) = pictures(Page.entries.map { "$room-$it" to Sample.view(it) } + ("$room-NOPICTURE" to Sample.view(Page.PHOTO, photo = false)) + ("$room-LAUNCHER-OFF" to Sample.view(Page.LAUNCHER).let { it.copy(choices = it.choices.copy(forLauncher = false)) }) + ("$room-NOPHONE" to Sample.view(Page.KEYPAD).copy(isPhoneApp = false, refused = true, given = null)) + ("$room-KEYPAD-EMPTY" to Sample.view(Page.KEYPAD).copy(given = null, usualSim = null)) + ("$room-KEYPAD-LONG" to Sample.view(Page.KEYPAD).copy(given = Given("+46701740621345678"), dialled = emptyList(), usualSim = Sample.SIMS.first())) + ("$room-FILTERED" to Sample.view(Page.PEOPLE).let { it.copy(filter = Filter(Sample.contacts.accounts[1].place, "Close family"), shown = it.shown.take(2), letters = it.letters.take(2)) }) + calls(room))

    private fun calls(room: String) = Stage.entries.map { "$room-CALL-$it" to Sample.call(it) } + ("$room-CALL-UNKNOWN" to Sample.call(Stage.RINGING, known = false)) + ("$room-CALL-TWO" to Sample.call(Stage.TALKING, second = true)) + ("$room-CALL-LETTER" to Sample.call(Stage.TALKING).let { it.copy(calls = it.calls.copy(all = it.calls.all.map { call -> call.copy(number = "+44 7700 900104") }, routes = Route.entries, route = Route.BLUETOOTH)) })

    protected fun pictures(views: List<Pair<String, View>>) {
        var now by mutableStateOf(views.first().second)
        rule.setContent { if (now.calls.first == null) FreeWillScreen(now, Sample::photo) {} else CallScreen(now, Sample::photo, {}, {}, {}) }
        views.forEach { (name, view) -> now = view; keep(name) }
    }

    protected fun cards(updates: List<Update>) {
        rule.setContent { Themed(View(), { _, _ -> null }) { Column { updates.forEach { UpdateCard(it) {} } } } }
        keep("update")
    }

    private fun keep(name: String) {
        repeat(2) { rule.waitForIdle(); Thread.sleep(60) } // photos come from another thread
        rule.waitForIdle()
        rule.runOnUiThread {
            val root = rule.activity.window.decorView
            val picture = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(picture))
            File("build/pages").apply { mkdirs() }.resolve("$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

/** A dialog has a window of its own, so its card is drawn by itself. */
@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class UpdateTest : Pages() {
    @Test fun `asks, shows how far it is, and says what went wrong`() {
        val release = Release("0.2.0", "", 3_400_000, "")
        cards(listOf(Update(release), Update(release, percent = 42), Update(release, problem = "Your phone blocked the update.")))
    }

    @Test fun `looks every hour once it is on, as often as the person likes, or never`() {
        var choices by mutableStateOf(Choices(nextLook = 9))
        rule.setContent { Themed(View(), { _, _ -> null }) { Column { UpdateChoice(choices) { choices = (it as Event.Choose).choices } } } }
        rule.onNodeWithText("Look for new versions").performClick()
        assertEquals(Choices(lookEvery = 60, nextLook = 0), choices)
        rule.onNodeWithText("Every hour").performClick()
        rule.onNodeWithText("Every 5 days").performClick()
        assertEquals(5 * 24 * 60, choices.lookEvery)
        rule.onNodeWithText("Every 5 days").performClick()
        rule.onNodeWithText("Never").performClick()
        assertEquals(0, choices.lookEvery)
    }
}

@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class PhoneTest : Pages() { @Test fun `every page`() = everyPage("phone") }

@Config(sdk = [36], qualifiers = "w891dp-h411dp-land-xhdpi")
class PhoneOnItsSideTest : Pages() { @Test fun `every page`() = everyPage("side") }

@Config(sdk = [36], qualifiers = "w800dp-h1280dp-port-mdpi")
class TabletTest : Pages() { @Test fun `every page`() = everyPage("tablet") }

@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-mdpi")
class TabletOnItsSideTest : Pages() { @Test fun `every page`() = everyPage("wide") }

@Config(sdk = [36], qualifiers = "w320dp-h568dp-port-xhdpi")
class SmallPhoneWithLargeLettersTest : Pages() { @Test fun `every page`() { RuntimeEnvironment.setFontScale(1.5f); everyPage("small") } }

@Config(sdk = [36], qualifiers = "w411dp-h891dp-port-xhdpi")
class ThemesTest : Pages() {
    @Test fun `every theme`() = pictures(
        Theme.entries.flatMap { theme -> listOf(Page.PEOPLE, Page.PERSON, Page.LOOK).map { page -> "theme-$theme-$page" to Sample.view(page, Choices(theme = theme)) } } +
            Accent.entries.map { "accent-$it" to Sample.view(Page.PEOPLE, Choices(accent = it, grid = true)) } + ("plain" to Sample.view(Page.PEOPLE, Choices(photos = false, byLast = true))),
    )
}

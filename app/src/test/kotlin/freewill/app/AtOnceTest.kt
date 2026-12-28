package freewill.app

import freewill.contracts.Accent
import freewill.contracts.Contacts
import freewill.contracts.Entry
import freewill.contracts.Event
import freewill.contracts.Person
import freewill.contracts.Place
import freewill.contracts.Theme
import freewill.contracts.Account
import freewill.contracts.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What the person types and chooses doesn't wait for anything else in the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = PhoneApp::class)
class AtOnceTest {
    private val app = RuntimeEnvironment.getApplication() as PhoneApp

    private fun wait(what: () -> String, until: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!until()) { assertTrue(what(), System.currentTimeMillis() < end); Thread.sleep(5) }
    }

    @Test fun `a theme and a colour show at once, and both are kept`() {
        val on = app.orchestrator::on
        on(Event.Choose(app.view.value.choices.copy(theme = Theme.BLACK)))
        assertEquals(Theme.BLACK, app.view.value.choices.theme)
        on(Event.Choose(app.view.value.choices.copy(accent = Accent.BERRY)))
        assertEquals(Accent.BERRY, app.view.value.choices.accent)
        wait({ "kept: ${app.modules.choices().theme} ${app.modules.choices().accent}, shown: ${app.view.value.choices.theme} ${app.view.value.choices.accent}, notice: ${app.view.value.notice}, broken: ${app.view.value.broken}" }) { app.modules.choices().let { it.theme == Theme.BLACK && it.accent == Accent.BERRY } }
        assertEquals(Theme.BLACK to Accent.BERRY, app.view.value.choices.let { it.theme to it.accent })
    }

    @Test fun `only the last of what is typed is shown`() {
        val place = Place("davx5", "family")
        val people = listOf("Gregory Abel", "Greg Young", "Sam Frostberg").mapIndexed { at, name -> Person(at + 1L, "$at", name, entries = listOf(Entry(at + 1L, place, name))) }
        app.view.value = app.view.value.copy(contacts = Contacts(people, listOf(Account(place, "Family", "DAVx5", Origin.SYNCED))))
        listOf("g", "gr", "gre", "greg").forEach { app.orchestrator.on(Event.Search(it)) }
        wait({ "found" }) { app.view.value.query == "greg" }
        assertEquals(listOf("Greg Young", "Gregory Abel"), app.view.value.shown.map { it.name })
        assertEquals(setOf(""), app.view.value.letters.toSet())
    }

    @Test fun `the debug log holds each step once that is on, but nobody's name`() {
        fun log() = app.modules.logbook.use { it.read() }
        assertTrue("Started" in log())
        val on = app.orchestrator::on
        on(Event.NewGroup("Secret friends"))
        wait(::log) { "Not done: " in log() }
        assertFalse("Do NewGroup" in log())
        on(Event.Choose(app.view.value.choices.copy(verbose = true)))
        on(Event.NewGroup("Secret friends"))
        wait(::log) { "Do NewGroup" in log() }
        assertFalse("Secret" in log())
    }
}

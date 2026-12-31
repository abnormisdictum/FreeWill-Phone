package freewill.app

import android.Manifest
import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.pm.PackageManager
import freewill.contracts.Ability
import freewill.contracts.AskToRead
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Choices
import freewill.contracts.Event
import freewill.contracts.Listening
import freewill.contracts.Place
import freewill.contracts.Stage
import freewill.door.LauncherDoor
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/** The whole way from the launcher's message to the contact storage and back, with the app's own question in between. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 36], application = PhoneApp::class)
class PermissionTest {
    private val app = RuntimeEnvironment.getApplication() as PhoneApp
    private val contacts = FakeContacts.start()
    private val delete = arrayOf("person_id" to "7", "person" to "Sam Okafor")

    @Before fun start() {
        ShadowContentResolver.setSyncAdapterTypes(emptyArray())
        contacts.add(7, "Sam Okafor", "555 0162")
        contacts.add(8, "Lena Berg", "555 0170")
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_DIALER)
        allow()
    }

    private fun allow(change: Choices.() -> Choices = { this }) = app.modules.settings.use { it.write(Choices(abilities = Ability.entries.toSet(), launcherIn = setOf(Place())).change()) }

    // What the launcher sends.

    private fun ask(tool: String, vararg values: Pair<String, Any>, answers: JSONObject? = null, chat: String = "", callId: String = "", canAsk: Boolean = true, once: String = ""): JSONObject {
        val about = JSONObject().put("io.modelcontextprotocol/protocolVersion", "2026-07-28").put("io.modelcontextprotocol/clientCapabilities", JSONObject().apply { if (canAsk) put("elicitation", JSONObject().put("form", JSONObject())) })
        mapOf("chat" to chat, "callId" to callId, "requestId" to once).filterValues(String::isNotEmpty).forEach { (name, value) -> about.put("io.github.abnormisdictum/$name", value) }
        val params = JSONObject().put("name", tool).put("arguments", JSONObject(values.toMap())).put("_meta", about).putOpt("inputResponses", answers)
        return JSONObject(app.modules.mcp.use { it.answer(JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call").put("params", params).toString()) }!!)
    }

    private fun answer(code: String, action: String = "accept") = JSONObject().put(code, JSONObject().put("action", action).put("content", JSONObject()))
    private fun JSONObject.result() = getJSONObject("result")
    private fun JSONObject.isQuestion() = result().getString("resultType") == "input_required"
    private fun JSONObject.newCode() = result().getJSONObject("inputRequests").keys().next()
    private fun JSONObject.question() = result().getJSONObject("inputRequests").run { getJSONObject(keys().next()).getJSONObject("params").getString("message") }
    private fun JSONObject.why() = result().optJSONObject("_meta")?.optString("io.github.abnormisdictum/error").orEmpty()
    private fun JSONObject.text() = result().getJSONArray("content").getJSONObject(0).getString("text")
    private fun deeds() = app.modules.diary.use { it.read() }

    // Changing something.

    @Test fun `nothing is done before the yes, and it is done once after it`() {
        val asked = ask("delete_contact", *delete)
        assertEquals("Delete “Sam Okafor” from your contacts?\n“Sam Okafor”: 555 0162\nYou can undo it for 30 days.", asked.question())
        assertEquals(0, contacts.deleted)
        val code = asked.newCode()
        val done = ask("delete_contact", *delete, answers = answer(code))
        assertEquals("complete" to "Sam Okafor is deleted. You can undo it for 30 days.", done.result().getString("resultType") to done.text())
        val again = ask("delete_contact", *delete, answers = answer(code))
        assertEquals("expired", again.why())
        assertEquals("That yes is no longer valid. Nothing was done now. Tell the user.", again.text())
        assertEquals(1, contacts.deleted)
        assertEquals(listOf("Asked you, ${code.take(8)}", "Delete Sam Okafor", "Delete Sam Okafor"), deeds().map { it.what })
        assertTrue(deeds()[1].result.startsWith("You said yes, ${code.take(8)}. Sam Okafor is deleted."))
        val log = app.modules.logbook.use { it.latest(100_000) }
        assertTrue(code.take(8) in log)
        assertFalse("Sam" in log || "555" in log)
    }

    @Test fun `no, no answer and anything else do nothing, and use up the code`() {
        mapOf("decline" to "declined", "cancel" to "no_answer", "yes" to "no_answer").forEach { (action, why) ->
            val code = ask("delete_contact", *delete).newCode()
            assertEquals(why, ask("delete_contact", *delete, answers = answer(code, action)).why())
            assertEquals("expired", ask("delete_contact", *delete, answers = answer(code)).why())
        }
        assertEquals(0, contacts.deleted)
        assertEquals("You said no", deeds()[1].result.substringBefore(','))
    }

    @Test fun `a yes is for that action alone`() {
        val code = ask("delete_contact", *delete).newCode()
        assertEquals("expired", ask("delete_contact", "person_id" to "8", "person" to "Lena Berg", answers = answer(code)).why())
        assertEquals("expired", ask("delete_contact", *delete, answers = answer(code)).why())
        assertEquals("expired", ask("delete_contact", *delete, answers = answer("made-up")).why())
        assertEquals(0, contacts.deleted)
    }

    @Test fun `nothing is done when it isn't what the person said yes to any more`() {
        val code = ask("delete_contact", *delete).newCode()
        contacts.number(7, "555 0199")
        assertEquals("changed", ask("delete_contact", *delete, answers = answer(code)).why())
        assertEquals(0, contacts.deleted)

        val change = arrayOf("person_id" to "8", "person" to "Lena Berg", "field" to "number", "old" to "5550170", "new" to "555 0171")
        val asked = ask("change_contact", *change)
        assertEquals("Change the number of “Lena Berg” from “555 0170” to “555 0171”?", asked.question())
        contacts.number(8, "555 0999")
        assertEquals("changed", ask("change_contact", *change, answers = answer(asked.newCode())).why())
        contacts.number(8, "555 0170")
        assertEquals("", ask("change_contact", *change, answers = answer(ask("change_contact", *change).newCode())).why())
        assertEquals("555 0171", contacts.numberOf(8))
    }

    @Test fun `two answers at once do it once`() {
        val code = ask("delete_contact", *delete).newCode()
        val pool = Executors.newFixedThreadPool(4)
        val all = pool.invokeAll(List(4) { Callable { ask("delete_contact", *delete, answers = answer(code)).why() } }).map { it.get() }
        pool.shutdown()
        assertEquals(listOf("", "expired", "expired", "expired"), all.sorted())
        assertEquals(1, contacts.deleted)
    }

    @Test fun `the person isn't asked about what can't work`() {
        assertEquals("not_found", ask("delete_contact", "person_id" to "9", "person" to "Ada").why())
        assertEquals("changed", ask("delete_contact", "person_id" to "7", "person" to "Ada").why())
        assertEquals("bad_request", ask("delete_contact", "person_id" to "7").why())
        assertEquals("not_found", ask("undo_change", "undo_id" to "x", "what" to "y").why())
        assertEquals(-32602, ask("format_phone").getJSONObject("error").getInt("code"))
    }

    // Switched off.

    @Test fun `what is switched off is denied before anything else is said`() {
        allow { copy(abilities = setOf(Ability.FIND)) }
        val denied = "Access denied. The user has switched off “Delete a contact” in Gjallarhorn Phone. Do not try again or look for another way. Tell the user."
        assertEquals("off" to denied, ask("delete_contact", "wrong" to 1).run { why() to text() })
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        assertEquals("off", ask("delete_contact", *delete).why())
        assertEquals("locked", ask("find_contact", "wrong" to 1).why())
    }

    @Test fun `a yes doesn't help when it was switched off meanwhile`() {
        val code = ask("delete_contact", *delete).newCode()
        allow { copy(abilities = emptySet()) }
        assertEquals("off", ask("delete_contact", *delete, answers = answer(code)).why())
        assertEquals(0, contacts.deleted)
    }

    @Test fun `one switch turns everything off, and the others keep their places`() {
        allow { copy(forLauncher = false) }
        Ability.entries.forEach { assertTrue(it in app.modules.choices().abilities) }
        assertEquals("off", ask("find_contact", "person" to "Sam").why())
        assertEquals("off", ask("set_theme", "theme" to "dark").why())
        assertEquals("[]", app.modules.mcp.use { it.offer() })
        assertTrue(app.news.open().isEmpty())
    }

    @Test fun `no account for the launcher is denied too`() {
        allow { copy(launcherIn = emptySet()) }
        val answer = ask("add_contact", "name" to "Ada", "number" to "1", "email" to "", "account" to "")
        assertEquals("off", answer.why())
        assertTrue(answer.text().startsWith("Access denied. "))
    }

    // Reading.

    private fun find(chat: String, answers: JSONObject? = null) = ask("find_contact", "person" to "Sam", chat = chat, answers = answers)

    @Test fun `one yes to reading is for one chat and one part`() {
        val asked = find("a")
        assertEquals("Let the assistant read your contacts in this chat?", asked.question())
        assertEquals("declined", find("a", answer(asked.newCode(), "decline")).why())
        val told = find("a", answer(find("a").newCode()))
        assertTrue("555 0162" in told.text())
        assertFalse(find("a").isQuestion() || ask("find_doubles", chat = "a").isQuestion())
        assertTrue(find("b").isQuestion() && ask("list_sims", chat = "a").isQuestion())
        assertEquals("Let the assistant look for “Sam” in your contacts?", find("").question())
    }

    @Test fun `the person can be asked every time or never`() {
        allow { copy(askToRead = AskToRead.EACH_TIME) }
        repeat(2) { assertTrue("555 0162" in find("a", answer(find("a").newCode())).text()) }
        allow { copy(askToRead = AskToRead.NEVER) }
        assertFalse(find("a").isQuestion())
        assertTrue("changing still needs a yes", ask("delete_contact", *delete, chat = "a").isQuestion())
    }

    @Test fun `who else is in the contacts isn't told by way of a call`() {
        contacts.add(9, "Sam Frostberg", "555 0180")
        assertFalse("Frostberg" in ask("call", "person" to "Sam", chat = "a").text())
        find("a", answer(find("a").newCode()))
        assertTrue("Frostberg" in ask("call", "person" to "Sam", chat = "a").text())
    }

    // Calls.

    @Test fun `asks whom it will really call`() = assertEquals("Call “Lena Berg” at 555 0170?", ask("call", "person" to "lena").question())

    @Test fun `what the person said about the ringing call is the yes, but not for words to be sent`() {
        app.view.update { it.copy(calls = Calls(listOf(Call("17", "5550162", Stage.RINGING, canText = true)))) }
        assertEquals("Answer the call from “Sam Okafor”?", ask("answer_call").question())
        assertEquals("You are talking to Sam Okafor.", ask("answer_call", callId = "17").text())
        assertEquals("The call from Sam Okafor is declined.", ask("decline_call", callId = "17").text())
        assertEquals("Decline the call from “Sam Okafor”, and text them “Later”?", ask("decline_call", "message" to "Later", callId = "17").question())
        assertEquals("changed", ask("answer_call", callId = "16").why())
    }

    // Launchers from before.

    @Test fun `a launcher that asked the person itself gets it done once, without another question`() {
        assertEquals("", ask("delete_contact", *delete, canAsk = false, once = "u1").why())
        assertEquals("", ask("delete_contact", *delete, canAsk = false, once = "u1").why())
        assertEquals(1, contacts.deleted)
        assertTrue("Lena" in ask("find_contact", "person" to "Lena", canAsk = false).text())
        assertEquals(-32021, ask("delete_contact", "person_id" to "8", "person" to "Lena Berg", canAsk = false).getJSONObject("error").getInt("code"))
        assertTrue("an old mark is no yes", ask("delete_contact", "person_id" to "8", "person" to "Lena Berg", once = "u2").isQuestion())
        assertEquals(1, contacts.deleted)
    }

    // News of changed settings.

    private fun changes() = app.modules.logbook.use { it.latest(100_000) }.split("The launcher has other tools now").size - 1
    private fun soon(what: String, isSo: () -> Boolean) { repeat(100) { if (isSo()) return; Thread.sleep(50) }; throw AssertionError(what) }
    private fun choose(change: Choices.() -> Choices) = app.orchestrator.on(Event.Choose(app.view.value.choices.change()))
    private fun door() = app.packageManager.getComponentEnabledSetting(ComponentName(app, LauncherDoor::class.java))

    @Test fun `each change of the tools is told once, and the door follows the switches`() {
        app.news.listening = Listening("[\"launcher-news\"]", emptySet(), ofChoice = true, ofTools = true)
        app.orchestrator
        soon("looked at what there is") { "The launcher may hear" in app.modules.logbook.use { it.latest(100_000) } }
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, door())
        choose { copy(grid = true) }
        choose { copy(abilities = abilities - Ability.JOIN) }
        soon("one ability less") { changes() == 1 }
        choose { copy(callDays = 7) }
        soon("fewer days") { changes() == 2 }
        choose { copy(forLauncher = false) }
        soon("shut") { door() == PackageManager.COMPONENT_ENABLED_STATE_DISABLED }
        assertEquals(3, changes())
        assertEquals("it still listens", "[\"launcher-news\"]", app.news.listening?.id)
        choose { copy(forLauncher = true) }
        soon("on again") { changes() == 4 && door() == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }
        assertNull(app.view.value.notice)
    }
}

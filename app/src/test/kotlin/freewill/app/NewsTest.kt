package freewill.app

import android.app.role.RoleManager
import android.content.Context
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Choices
import freewill.contracts.Listening
import freewill.contracts.News
import freewill.contracts.Outcome
import freewill.contracts.Stage
import freewill.contracts.View
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The launcher's messages about news, answered by the real modules with Android's own code around them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 36], application = android.app.Application::class)
class NewsTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private var calls = Calls()
    private val news: NewsDesk = NewsDesk({ modules }, {}) { calls }
    private val modules: Modules by lazy { Modules(context, MutableStateFlow(View()), news) { _ -> Outcome("Done.") } }

    private fun ask(method: String, params: JSONObject, id: Any = "launcher-news"): JSONObject {
        params.put("_meta", JSONObject().put("io.modelcontextprotocol/protocolVersion", "2026-07-28").put("io.modelcontextprotocol/clientCapabilities", JSONObject()))
        return JSONObject(modules.mcp.use { it.answer(JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method).put("params", params).toString()) }!!)
    }

    private fun ringing() = JSONObject(ask("resources/read", JSONObject().put("uri", News.RINGING.uri)).getJSONObject("result").getJSONArray("contents").getJSONObject(0).getString("text"))

    @Test fun `the launcher asks, listens, and reads who calls`() {
        shadowOf(context.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_DIALER)
        modules.settings.use { it.write(Choices(news = setOf(News.RINGING))) }

        assertEquals(1, ask("resources/list", JSONObject()).getJSONObject("result").getJSONArray("resources").length())
        val wish = JSONObject().put("resourcesListChanged", true).put("resourceSubscriptions", JSONArray(listOf(News.RINGING.uri)))
        assertEquals("notifications/subscriptions/acknowledged", ask("subscriptions/listen", JSONObject().put("notifications", wish)).getString("method"))
        assertEquals(setOf(News.RINGING), news.listening!!.of)

        val before = calls
        calls = Calls(listOf(Call("17", "", Stage.RINGING)))
        news.changed(before, calls)
        assertEquals("ringing", ringing().getString("state"))
        assertEquals("A hidden number", ringing().getString("name"))
        val told = JSONObject(modules.mcp.use { it.changed(news.listening!!, News.RINGING) })
        assertEquals("launcher-news", told.getJSONObject("params").getJSONObject("_meta").getString("io.modelcontextprotocol/subscriptionId"))
        calls = Calls()
        assertEquals("over", ringing().getString("state"))

        assertNull(modules.mcp.use { it.answer("""{"jsonrpc":"2.0","method":"notifications/cancelled","params":{"requestId":"launcher-news"}}""") })
        assertNull(news.listening)
    }

    @Test fun `who listens is known after a restart too`() {
        val listening = Listening("[7]", setOf(News.MISSED), true, true)
        news.listening = listening
        assertEquals(listening, Modules(context, MutableStateFlow(View()), news) { _ -> Outcome("") }.line.use { it.listening })
    }
}

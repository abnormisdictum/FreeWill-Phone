package freewill.mcp

import freewill.contracts.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpTest {
    private val find = Tool("find_contact", "Find a contact", "Look someone up.", listOf(Need("person", "name"), Need("days", "days", number = true)), Ability.FIND, looks = true)
    private val delete = Tool("delete_contact", "Delete", "Delete someone.", listOf(Need("person", "name", listOf("Sam"))), Ability.JOIN, destroys = true)
    private var runs = 0
    private var outcome: () -> Outcome = { Outcome("Done.", mapOf("people" to listOf(mapOf("name" to "Sam")))) }
    private val mcp = Mcp("0.1.0", { name -> listOf(find, delete).find { it.name == name } }, { listOf(find) }) { _, _ -> runs++; outcome() }

    private fun about(version: String = "2026-07-28", once: String = "") = JSONObject().put("io.modelcontextprotocol/protocolVersion", version).put("io.modelcontextprotocol/clientCapabilities", JSONObject()).apply { if (once.isNotEmpty()) put("io.github.abnormisdictum/requestId", once) }
    private fun request(method: String, params: JSONObject = JSONObject(), about: JSONObject? = about()) = JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", params.putOpt("_meta", about)).toString()
    private fun call(tool: String, values: JSONObject, once: String = "") = request("tools/call", JSONObject().put("name", tool).put("arguments", values), about(once = once))
    private fun ask(message: String) = JSONObject(mcp.answer(message))
    private fun errorOf(message: String) = ask(message).getJSONObject("error").getInt("code")

    @Test fun `says what it can do`() {
        assertEquals("2026-07-28", ask(request("server/discover")).getJSONObject("result").getJSONArray("supportedVersions").getString(0))
        val tool = ask(request("tools/list")).getJSONObject("result").apply { assertEquals("complete", getString("resultType")) }.getJSONArray("tools").getJSONObject(0)
        assertTrue(tool.getJSONObject("annotations").getBoolean("readOnlyHint"))
        assertEquals("integer", tool.getJSONObject("inputSchema").getJSONObject("properties").getJSONObject("days").getString("type"))
        assertEquals("contacts", tool.getJSONObject("_meta").getString("io.github.abnormisdictum/part"))
    }

    @Test fun `runs a tool and gives its data`() {
        val result = ask(call("find_contact", JSONObject().put("person", "Sam").put("days", 3))).getJSONObject("result")
        assertEquals("Done.", result.getJSONArray("content").getJSONObject(0).getString("text"))
        assertEquals("Sam", result.getJSONObject("structuredContent").getJSONArray("people").getJSONObject(0).getString("name"))
        assertFalse(result.optBoolean("isError"))
    }

    @Test fun `says why something wasn't done`() {
        outcome = { Outcome("It is off.", code = Code.OFF) }
        val result = ask(call("find_contact", JSONObject().put("person", "Sam").put("days", 3))).getJSONObject("result")
        assertTrue(result.getBoolean("isError"))
        assertEquals("off", result.getJSONObject("_meta").getString("io.github.abnormisdictum/error"))
    }

    @Test fun `refuses values that don't fit, without running anything`() {
        listOf(JSONObject(), JSONObject().put("person", 1).put("days", 3), JSONObject().put("person", "Sam").put("days", "3"), JSONObject().put("person", "Sam").put("days", 3).put("more", 1))
            .forEach { assertTrue(ask(call("find_contact", it)).getJSONObject("result").getBoolean("isError")) }
        assertTrue(ask(call("delete_contact", JSONObject().put("person", "Ada"), "u1")).getJSONObject("result").getBoolean("isError"))
        assertEquals(0, runs)
    }

    @Test fun `changes something once for each yes`() {
        val same = call("delete_contact", JSONObject().put("person", "Sam"), "u1")
        assertEquals("${ask(same)}", "${ask(same)}")
        assertEquals(1, runs)
        ask(call("delete_contact", JSONObject().put("person", "Sam"), "u2"))
        assertEquals(2, runs)
        assertEquals(-32602, errorOf(call("delete_contact", JSONObject().put("person", "Sam"))))
    }

    @Test fun `what is optional may be left out, and is empty then`() {
        val recent = Tool("recent_calls", "See calls", "List calls.", listOf(Need("person", "name", optional = true), Need("kind", "kind", listOf("made"), optional = true)), Ability.HISTORY, looks = true)
        var given = emptyMap<String, String>()
        val calls = Mcp("0.6.0", { recent }, { listOf(recent) }) { _, values -> given = values; Outcome("Done.") }
        val told = JSONObject(calls.answer(request("tools/list"))).getJSONObject("result").getJSONArray("tools").getJSONObject(0)
        assertEquals(0, told.getJSONObject("inputSchema").getJSONArray("required").length())
        assertEquals("calls", told.getJSONObject("_meta").getString("io.github.abnormisdictum/part"))
        calls.answer(call("recent_calls", JSONObject().put("kind", "")))
        assertEquals(mapOf("person" to "", "kind" to ""), given)
        assertTrue(JSONObject(calls.answer(call("recent_calls", JSONObject().put("kind", "odd")))).getJSONObject("result").getBoolean("isError"))
    }

    @Test fun `answers broken messages with the right error`() {
        assertEquals(-32700, errorOf("{"))
        assertEquals(-32600, errorOf("[]"))
        assertEquals(-32600, errorOf("{\"jsonrpc\":\"2.0\",\"method\":\"tools/list\"}"))
        assertEquals(-32600, errorOf("\"" + "x".repeat(100_001) + "\""))
        assertEquals(-32601, errorOf(request("resources/list")))
        assertEquals(-32602, errorOf(request("tools/list", about = null)))
        assertEquals(-32602, errorOf(call("unknown", JSONObject())))
        assertEquals(-32022, errorOf(request("tools/list", about = about("2025-06-18"))))
        assertFalse(ask("{").has("id"))
    }

    @Test fun `a fault inside says nothing about itself`() {
        outcome = { error("secret") }
        val answer = mcp.answer(call("find_contact", JSONObject().put("person", "Sam").put("days", 3)))
        assertEquals(-32603, JSONObject(answer).getJSONObject("error").getInt("code"))
        assertFalse("secret" in answer)
    }

    @Test fun `sends nothing that is too long`() {
        outcome = { Outcome("x".repeat(100_000)) }
        assertEquals(-32603, errorOf(call("find_contact", JSONObject().put("person", "Sam").put("days", 3))))
    }
}

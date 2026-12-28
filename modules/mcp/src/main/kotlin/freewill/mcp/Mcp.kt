package freewill.mcp

import freewill.contracts.Code
import freewill.contracts.Need
import freewill.contracts.Outcome
import freewill.contracts.Tool
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads and writes messages in the format of MCP, version 2026-07-28. It does nothing but that: [tools] says
 * what this app can do now, and [run] does it. [note] is told why something was refused. The messages go from app to app on this phone, and no other way.
 */
class Mcp(private val version: String, private val known: (String) -> Tool?, private val tools: () -> List<Tool>, private val note: (String, Throwable?) -> Unit = { _, _ -> }, private val run: (Tool, Map<String, String>) -> Outcome) {
    /** What came of the latest changes, by the mark of each. */
    private val done = LinkedHashMap<String, Outcome>()

    fun answer(message: String): String {
        var whole: JSONObject? = null
        return try {
            if (message.length > MOST_LETTERS) throw Broken(Broken.NOT_A_REQUEST, "The message is too long.")
            whole = Message.json(message)
            short(whole, Message(whole))
        } catch (broken: Broken) {
            note("Refused a message: ${broken.message}", null)
            failure(whole, broken)
        } catch (fault: RuntimeException) {
            note("A message couldn't be answered", fault)
            failure(whole, Broken(Broken.FAULT, "FreeWill Phone had a fault."))
        }
    }

    private fun short(whole: JSONObject, asked: Message): String = reply(whole, result(asked)).takeIf { it.length <= MOST_LETTERS } ?: throw Broken(Broken.FAULT, "The answer is too long.")

    private fun result(asked: Message): JSONObject = when (asked.method) {
        "server/discover" -> fresh().put("supportedVersions", JSONArray(listOf(Message.VERSION))).put("capabilities", JSONObject().put("tools", JSONObject()))
        "tools/list" -> fresh().put("tools", JSONArray(tools().map(::described)))
        "tools/call" -> outcome(call(asked))
        else -> throw Broken(Broken.UNKNOWN_REQUEST, "FreeWill Phone doesn't know the request ${asked.method}.")
    }

    /** An answer that the launcher mustn't keep, as a switch can change at any time. */
    private fun fresh() = JSONObject().put("ttlMs", 0).put("cacheScope", "private")

    private fun call(asked: Message): Outcome {
        val tool = known(asked.tool) ?: throw Broken(Broken.BAD_PARAMS, "FreeWill Phone has no tool ${asked.tool}.")
        if (tool.looks) return checked(tool, asked)
        if (asked.once.isEmpty()) throw Broken(Broken.BAD_PARAMS, "The requestId is missing in _meta.")
        return synchronized(done) { done.getOrPut(asked.once) { checked(tool, asked) }.also { if (done.size > MOST_DONE) done.remove(done.keys.first()) } }
    }

    private fun checked(tool: Tool, asked: Message): Outcome = wrong(tool, asked.values)?.let { why -> note("Refused ${tool.name}: $why", null); Outcome(why, code = Code.BAD_REQUEST) } ?: run(tool, tool.needs.associate { it.name to given(asked.values[it.name])?.toString().orEmpty() })

    /** [value], unless it is only written as nothing. */
    private fun given(value: Any?): Any? = value.takeIf { it != JSONObject.NULL }

    /** What is wrong with the [values] for [tool], if anything. */
    private fun wrong(tool: Tool, values: Map<String, Any>): String? {
        tool.needs.forEach { need -> wrong(need, given(values[need.name]))?.let { return it } }
        return (values.keys - tool.needs.map { it.name }.toSet()).firstOrNull()?.let { "There is no value called $it here." }
    }

    private fun wrong(need: Need, value: Any?): String? = when {
        value == null || value == "" && need.optional -> if (need.optional) null else "The value ${need.name} is missing."
        need.number -> if (value is Int) null else "The value ${need.name} must be a whole number."
        value !is String -> "The value ${need.name} must be a text."
        need.oneOf.isNotEmpty() && value !in need.oneOf -> "The value ${need.name} must be one of ${need.oneOf.joinToString()}."
        else -> null
    }

    private fun described(tool: Tool) = JSONObject()
        .put("name", tool.name).put("title", tool.title).put("description", tool.about)
        .put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject().also { all -> tool.needs.forEach { all.put(it.name, described(it)) } }).put("required", JSONArray(tool.needs.filterNot { it.optional }.map { it.name })).put("additionalProperties", false))
        .put("annotations", JSONObject().put("readOnlyHint", tool.looks).put("destructiveHint", tool.destroys).put("openWorldHint", false))
        .put("_meta", JSONObject().put("$OURS/part", if (tool.ability.ofCalls) "calls" else "contacts").apply { if (tool.launcherOnly) put("$OURS/use", "launcher") })

    private fun described(need: Need) = JSONObject().put("type", if (need.number) "integer" else "string").put("description", need.about).apply { if (need.oneOf.isNotEmpty()) put("enum", JSONArray(need.oneOf)) }

    private fun outcome(of: Outcome) = JSONObject()
        .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", of.sentence)))
        .apply { of.code?.let { put("isError", true).put("_meta", JSONObject().put("$OURS/error", it.name.lowercase())) } ?: put("structuredContent", JSONObject(of.data)) }

    private fun reply(whole: JSONObject, result: JSONObject): String {
        val about = result.optJSONObject("_meta") ?: JSONObject()
        about.put("io.modelcontextprotocol/serverInfo", JSONObject().put("name", "FreeWill Phone").put("version", version))
        return head(whole).put("result", result.put("resultType", "complete").put("_meta", about)).toString()
    }

    private fun failure(whole: JSONObject?, why: Broken) = head(whole).put("error", JSONObject().put("code", why.code).put("message", why.message).putOpt("data", why.data)).toString()

    private fun head(whole: JSONObject?) = JSONObject().put("jsonrpc", "2.0").putOpt("id", Message.idOf(whole))

    private companion object {
        const val MOST_LETTERS = 100_000
        const val MOST_DONE = 200
        const val OURS = "io.github.abnormisdictum"
    }
}

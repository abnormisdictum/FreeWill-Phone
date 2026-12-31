package freewill.mcp

import freewill.contracts.Asked
import freewill.contracts.CALL_ID
import freewill.contracts.Consent
import freewill.contracts.Listening
import freewill.contracts.Need
import freewill.contracts.News
import freewill.contracts.Newsroom
import freewill.contracts.Outcome
import freewill.contracts.Question
import freewill.contracts.Reply
import freewill.contracts.Tool
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads and writes messages in the format of MCP, version 2026-07-28. It does nothing but that: [tools] says
 * what this app can do now, [run] does it or says what the person must be asked first, and [news] knows what the launcher can be told. [note] is told why something was refused. The messages go from app to app on this phone, and no other way.
 */
class Mcp(private val version: String, private val known: (String) -> Tool?, private val tools: () -> List<Tool>, private val news: Newsroom, private val note: (String, Throwable?) -> Unit = { _, _ -> }, private val run: (Asked) -> Reply) {
    /** What came of the latest changes, by the mark that a launcher gives each when it asked the person itself. */
    private val done = LinkedHashMap<String, Reply>()

    /** The answer to [message], or null when it needs none. */
    fun answer(message: String): String? {
        var whole: JSONObject? = null
        return try {
            if (message.length > MOST_LETTERS) throw Broken(Broken.NOT_A_REQUEST, "The message is too long.")
            whole = Message.json(message)
            val asked = Message(whole)
            when {
                asked.isNote -> { heed(asked); null }
                asked.method == "subscriptions/listen" -> listen(whole, asked)
                else -> short(whole, asked)
            }
        } catch (broken: Broken) {
            note("Refused a message: ${broken.message}", null)
            failure(whole, broken)
        } catch (fault: Exception) {
            note("A message couldn't be answered", fault)
            failure(whole, Broken(Broken.FAULT, "Gjallarhorn Phone had a fault."))
        }
    }

    private fun short(whole: JSONObject, asked: Message): String = reply(whole, result(asked)).takeIf { it.length <= MOST_LETTERS } ?: throw Broken(Broken.FAULT, "The answer is too long.")

    private fun result(asked: Message): JSONObject = when (asked.method) {
        "server/discover" -> fresh().put("supportedVersions", JSONArray(listOf(Message.VERSION))).put("capabilities", JSONObject().put("tools", JSONObject().put("listChanged", true)).put("resources", JSONObject().put("subscribe", true).put("listChanged", true)))
        "tools/list" -> fresh().put("tools", described()).put("_meta", JSONObject().put("$OURS/asks", true))
        "tools/call" -> when (val reply = call(asked)) { is Outcome -> outcome(reply); is Question -> question(reply) }
        "resources/list" -> fresh().put("resources", JSONArray(news.open().map { JSONObject().put("uri", it.uri).put("name", it.title).put("mimeType", JSON) }))
        "resources/read" -> read(asked.uri)
        else -> throw Broken(Broken.UNKNOWN_REQUEST, "Gjallarhorn Phone doesn't know the request ${asked.method}.")
    }

    private fun read(uri: String): JSONObject {
        val wanted = news.open().find { it.uri == uri } ?: throw Broken(Broken.BAD_PARAMS, "Gjallarhorn Phone tells nothing called $uri now.")
        return fresh().put("contents", JSONArray().put(JSONObject().put("uri", uri).put("mimeType", JSON).put("text", JSONObject(news.read(wanted)).toString())))
    }

    /** Remembers what the launcher wants to hear of, as far as it may, and says so. This takes the place of what it wanted before. */
    private fun listen(whole: JSONObject, asked: Message): String {
        val wanted = asked.wanted ?: throw Broken(Broken.BAD_PARAMS, "The notifications are missing.")
        val uris = wanted.optJSONArray("resourceSubscriptions").let { all -> (0 until (all?.length() ?: 0)).map { all!!.optString(it) } }
        val now = Listening(Message.kept(Message.idOf(whole)!!), news.open().filter { it.uri in uris }.toSet(), wanted.optBoolean("resourcesListChanged"), wanted.optBoolean("toolsListChanged"))
        news.listening = now
        return told(now, "subscriptions/acknowledged", JSONObject().put("notifications", JSONObject().put("resourcesListChanged", now.ofChoice).put("toolsListChanged", now.ofTools).put("resourceSubscriptions", JSONArray(now.of.map { it.uri }))))
    }

    /** The launcher takes back that it listens. Nothing else that it lets this app know matters here. */
    private fun heed(asked: Message) {
        if (asked.method == "notifications/cancelled" && asked.takenBack != null && asked.takenBack == news.listening?.id) news.listening = null
    }

    /** The message that there is something new about [what]. */
    fun changed(to: Listening, what: News): String = told(to, "resources/updated", JSONObject().put("uri", what.uri))

    /** The message that other news can be had than before. It may also go [to] a launcher that doesn't listen yet, so that it asks. */
    fun choiceChanged(to: Listening?): String = told(to, "resources/list_changed", JSONObject())

    /** The message that other tools can be had than before. */
    fun toolsChanged(to: Listening): String = told(to, "tools/list_changed", JSONObject())

    /** All that the launcher can have done now, to be compared. */
    fun offer(): String = described().toString()

    private fun told(to: Listening?, what: String, params: JSONObject) = JSONObject().put("jsonrpc", "2.0").put("method", "notifications/$what")
        .put("params", params.apply { if (to != null) put("_meta", JSONObject().put("io.modelcontextprotocol/subscriptionId", Message.given(to.id))) }).toString()

    /** An answer that the launcher mustn't keep, as a switch can change at any time. */
    private fun fresh() = JSONObject().put("ttlMs", 0).put("cacheScope", "private")

    private fun call(asked: Message): Reply {
        val tool = known(asked.tool) ?: throw Broken(Broken.BAD_PARAMS, "Gjallarhorn Phone has no tool ${asked.tool}.")
        if (asked.canAsk) return run(asked(tool, asked, asked.answered ?: Consent.Missing))
        // A launcher that can't pass a question on has asked the person itself. It marks each of their answers, so that none counts twice.
        if (tool.looks || tool.launcherOnly && asked.once.isEmpty()) return run(asked(tool, asked, Consent.Given))
        if (asked.once.isEmpty()) throw Broken(Broken.CANT_ASK, "${tool.name} needs the user's yes, so the client must support elicitation.", JSONObject().put("requiredCapabilities", JSONObject().put("elicitation", JSONObject().put("form", JSONObject()))))
        return synchronized(done) { done.getOrPut(asked.once) { run(asked(tool, asked, Consent.Given)) }.also { if (done.size > MOST_DONE) done.remove(done.keys.first()) } }
    }

    private fun asked(tool: Tool, asked: Message, consent: Consent): Asked {
        val values = tool.needs.associate { it.name to given(asked.values[it.name])?.toString().orEmpty() }
        return Asked(tool, values + if (asked.callId.isEmpty()) emptyMap() else mapOf(CALL_ID to asked.callId), consent, wrong(tool, asked.values), asked.chat)
    }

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

    private fun described() = JSONArray(tools().map(::described))

    private fun described(tool: Tool) = JSONObject()
        .put("name", tool.name).put("title", tool.title).put("description", tool.about)
        .put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject().also { all -> tool.needs.forEach { all.put(it.name, described(it)) } }).put("required", JSONArray(tool.needs.filterNot { it.optional }.map { it.name })).put("additionalProperties", false))
        .put("annotations", JSONObject().put("readOnlyHint", tool.looks).put("destructiveHint", tool.destroys).put("openWorldHint", false))
        .put("_meta", JSONObject().put("$OURS/part", tool.part).apply { if (tool.launcherOnly) put("$OURS/use", "launcher") })

    private fun described(need: Need) = JSONObject().put("type", if (need.number) "integer" else "string").put("description", need.about).apply { if (need.oneOf.isNotEmpty()) put("enum", JSONArray(need.oneOf)) }

    private fun outcome(of: Outcome) = JSONObject()
        .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", of.sentence)))
        .apply { of.code?.let { put("isError", true).put("_meta", JSONObject().put("$OURS/error", it.name.lowercase())) } ?: put("structuredContent", JSONObject(of.data)) }

    /** The code is the key of the question, and an empty form means that only yes or no is asked. */
    private fun question(of: Question): JSONObject {
        val form = JSONObject().put("mode", "form").put("message", of.text).put("requestedSchema", JSONObject().put("type", "object").put("properties", JSONObject()))
        return JSONObject().put("resultType", "input_required").put("inputRequests", JSONObject().put(of.code, JSONObject().put("method", "elicitation/create").put("params", form)))
    }

    private fun reply(whole: JSONObject, result: JSONObject): String {
        val about = result.optJSONObject("_meta") ?: JSONObject()
        about.put("io.modelcontextprotocol/serverInfo", JSONObject().put("name", "Gjallarhorn Phone").put("version", version))
        if (!result.has("resultType")) result.put("resultType", "complete")
        return head(whole).put("result", result.put("_meta", about)).toString()
    }

    private fun failure(whole: JSONObject?, why: Broken) = head(whole).put("error", JSONObject().put("code", why.code).put("message", why.message).putOpt("data", why.data)).toString()

    private fun head(whole: JSONObject?) = JSONObject().put("jsonrpc", "2.0").putOpt("id", Message.idOf(whole))

    private companion object {
        const val MOST_LETTERS = 100_000
        const val JSON = "application/json"
        const val MOST_DONE = 200
        const val OURS = "io.github.abnormisdictum"
    }
}

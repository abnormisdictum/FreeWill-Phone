package freewill.mcp

import freewill.contracts.Consent
import freewill.contracts.Said
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/** A message that isn't one of the known requests, with JSON-RPC's or MCP's number for why. */
internal class Broken(val code: Int, message: String, val data: JSONObject? = null) : Exception(message) {
    companion object {
        const val NOT_JSON = -32700
        const val NOT_A_REQUEST = -32600
        const val UNKNOWN_REQUEST = -32601
        const val BAD_PARAMS = -32602
        const val FAULT = -32603
        const val CANT_ASK = -32021
        const val OTHER_VERSION = -32022
    }
}

/** One request in the format of MCP. */
internal class Message(whole: JSONObject) {
    val method: String = whole.optString("method")
    /** Whether it only lets this app know something, and gets no answer. */
    val isNote: Boolean = method.startsWith("notifications/")
    private val params = whole.optJSONObject("params") ?: JSONObject()
    private val about = params.optJSONObject("_meta") ?: JSONObject()

    init {
        if (whole.opt("jsonrpc") != "2.0" || method.isEmpty() || idOf(whole) == null && !isNote) throw Broken(Broken.NOT_A_REQUEST, "The message is not a request.")
        if (!isNote) checkVersion()
    }

    private fun checkVersion() {
        val version = about.optString("io.modelcontextprotocol/protocolVersion")
        if (version.isEmpty() || about.optJSONObject("io.modelcontextprotocol/clientCapabilities") == null) throw Broken(Broken.BAD_PARAMS, "The version or the client's capabilities are missing in _meta.")
        if (version != VERSION) throw Broken(Broken.OTHER_VERSION, "Unsupported protocol version", JSONObject().put("supported", JSONArray(listOf(VERSION))).put("requested", version))
    }

    /** The name of the tool that is called. */
    val tool: String get() = params.optString("name")

    /** Whether the launcher can pass a question on to the person. An empty elicitation means a form too. */
    val canAsk: Boolean get() = about.optJSONObject("io.modelcontextprotocol/clientCapabilities")?.optJSONObject("elicitation")?.let { it.length() == 0 || it.has("form") } == true

    /** What the person answered to an earlier question, or null when this isn't about one. */
    val answered: Consent.Answered? get() {
        val answers = params.optJSONObject("inputResponses") ?: return null
        val code = answers.keys().asSequence().singleOrNull() ?: throw Broken(Broken.BAD_PARAMS, "There must be one answer in inputResponses.")
        return Consent.Answered(code, when (answers.optJSONObject(code)?.optString("action")) { "accept" -> Said.YES; "decline" -> Said.NO; else -> Said.NOTHING })
    }

    /** The mark of the chat that the call comes from. */
    val chat: String get() = about.optString("io.github.abnormisdictum/chat")

    /** Marks one yes of the person that the launcher asked for itself, so that a repeated message does nothing twice. */
    val once: String get() = about.optString("io.github.abnormisdictum/requestId")

    /** The values for the tool. */
    val values: Map<String, Any> get() = params.optJSONObject("arguments")?.let { given -> given.keys().asSequence().map { "$it" }.associateWith { given.get(it) } }.orEmpty()

    /** The mark of the ringing call that the launcher itself asked about. */
    val callId: String get() = about.optString("io.github.abnormisdictum/callId")

    /** Which news is asked for. */
    val uri: String get() = params.optString("uri")

    /** Which news the launcher wants to hear of, or null if it doesn't say. */
    val wanted: JSONObject? get() = params.optJSONObject("notifications")

    /** The id of the earlier request that is taken back, as [kept]. */
    val takenBack: String? get() = params.opt("requestId")?.let(::kept)

    companion object {
        const val VERSION = "2026-07-28"

        fun json(text: String): JSONObject = try {
            JSONTokener(text).nextValue() as? JSONObject ?: throw Broken(Broken.NOT_A_REQUEST, "The message is not a request.")
        } catch (bad: JSONException) {
            throw Broken(Broken.NOT_JSON, "The message is not JSON.")
        }

        /** An [id] as a text that can be kept, and that [given] makes the same id of again. */
        fun kept(id: Any): String = JSONArray().put(id).toString()
        fun given(kept: String): Any = JSONArray(kept).get(0)

        /** The id to answer to: a text or a whole number. */
        fun idOf(whole: JSONObject?): Any? = whole?.opt("id")?.takeIf { it is String || it is Int || it is Long }
    }
}

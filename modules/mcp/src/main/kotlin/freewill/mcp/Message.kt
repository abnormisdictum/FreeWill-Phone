package freewill.mcp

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
        const val OTHER_VERSION = -32022
    }
}

/** One request in the format of MCP. */
internal class Message(whole: JSONObject) {
    val method: String = whole.optString("method")
    private val params = whole.optJSONObject("params") ?: JSONObject()
    private val about = params.optJSONObject("_meta") ?: JSONObject()

    init {
        if (whole.opt("jsonrpc") != "2.0" || method.isEmpty() || idOf(whole) == null) throw Broken(Broken.NOT_A_REQUEST, "The message is not a request.")
        val version = about.optString("io.modelcontextprotocol/protocolVersion")
        if (version.isEmpty() || about.optJSONObject("io.modelcontextprotocol/clientCapabilities") == null) throw Broken(Broken.BAD_PARAMS, "The version or the client's capabilities are missing in _meta.")
        if (version != VERSION) throw Broken(Broken.OTHER_VERSION, "Unsupported protocol version", JSONObject().put("supported", listOf(VERSION)).put("requested", version))
    }

    /** The name of the tool that is called. */
    val tool: String get() = params.optString("name")

    /** Marks one yes of the person, so that a repeated message does nothing twice. */
    val once: String get() = about.optString("io.github.abnormisdictum/requestId")

    /** The values for the tool. */
    val values: Map<String, Any> get() = params.optJSONObject("arguments")?.let { given -> given.keys().asSequence().associateWith(given::get) }.orEmpty()

    companion object {
        const val VERSION = "2026-07-28"

        fun json(text: String): JSONObject = try {
            JSONTokener(text).nextValue() as? JSONObject ?: throw Broken(Broken.NOT_A_REQUEST, "The message is not a request.")
        } catch (bad: JSONException) {
            throw Broken(Broken.NOT_JSON, "The message is not JSON.")
        }

        /** The id to answer to: a text or a whole number. */
        fun idOf(whole: JSONObject?): Any? = whole?.opt("id")?.takeIf { it is String || it is Int || it is Long }
    }
}

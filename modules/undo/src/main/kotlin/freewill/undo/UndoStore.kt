package freewill.undo

import freewill.contracts.Detail
import freewill.contracts.Edit
import freewill.contracts.Kept
import freewill.contracts.Kind
import freewill.contracts.Undo
import freewill.contracts.Undoing
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** Keeps for [DAYS] days how each change can be taken back, each in a file of its own in [folder]. */
class UndoStore(private val folder: File, private val now: () -> Long = System::currentTimeMillis) {

    /** Keeps how to undo [what]. Gives the name under which it is found. */
    @Synchronized fun keep(what: String, how: Undoing): String {
        folder.mkdirs()
        tidy()
        val id = UUID.randomUUID().toString().take(8)
        fileOf(id).writeText(JSONObject().put("at", now()).put("what", what).put("how", write(how)).toString())
        return id
    }

    /** What can be undone, the latest first. */
    @Synchronized fun all(): List<Undo> { tidy(); return files().map(::read).sortedByDescending { it.at } }

    @Synchronized fun find(id: String): Undo? = files().find { it.nameWithoutExtension == id }?.let(::read)?.takeIf { it.at > oldest() }

    @Synchronized fun forget(id: String) { files().find { it.nameWithoutExtension == id }?.delete() }

    private fun tidy() = files().filter { it.lastModified() <= oldest() }.forEach(File::delete)
    private fun oldest() = now() - DAYS * 24 * 60 * 60 * 1000L
    private fun files() = folder.listFiles { file -> file.extension == "json" }.orEmpty().toList()
    private fun fileOf(id: String) = File(folder, "$id.json")
    private fun read(file: File) = JSONObject(file.readText()).run { Undo(file.nameWithoutExtension, getLong("at"), getString("what"), undoing(getJSONObject("how"))) }

    private fun write(how: Undoing): JSONObject = when (how) {
        is Undoing.Remove -> JSONObject().put("remove", JSONArray(how.entries))
        is Undoing.PutBack -> JSONObject().put("putBack", JSONArray(how.entries.map(::write)))
        is Undoing.Return -> JSONObject().put("return", how.added).put("kept", write(how.kept)).put("beside", JSONArray(how.beside))
        is Undoing.Change -> JSONObject().put("change", JSONArray(how.edits.map(::write)))
        is Undoing.Bind -> JSONObject().put("bind", JSONArray(how.pairs.map { JSONArray(listOf(it.first, it.second)) })).put("together", how.together)
    }

    private fun undoing(from: JSONObject): Undoing = when {
        from.has("remove") -> from.getJSONArray("remove").let { list -> Undoing.Remove((0 until list.length()).map(list::getLong)) }
        from.has("putBack") -> Undoing.PutBack(from.getJSONArray("putBack").objects().map(::kept))
        from.has("return") -> Undoing.Return(from.getLong("return"), kept(from.getJSONObject("kept")), from.getJSONArray("beside").let { list -> (0 until list.length()).map(list::getLong) })
        from.has("change") -> Undoing.Change(from.getJSONArray("change").objects().map { Edit(it.getLong("entry"), it.optJSONObject("old")?.let(::detail), it.optJSONObject("new")?.let(::detail)) })
        else -> from.getJSONArray("bind").let { list -> Undoing.Bind((0 until list.length()).map { at -> list.getJSONArray(at).run { getLong(0) to getLong(1) } }, from.getBoolean("together")) }
    }

    private fun write(kept: Kept) = JSONObject().put("name", kept.name).put("content", kept.content).put("entry", kept.entry)
    private fun kept(from: JSONObject) = Kept(from.getString("name"), from.getString("content"), from.optLong("entry"))
    private fun write(edit: Edit) = JSONObject().put("entry", edit.entry).apply { edit.old?.let { put("old", write(it)) }; edit.new?.let { put("new", write(it)) } }
    private fun write(detail: Detail) = JSONObject().put("kind", detail.kind.name).put("value", detail.value).put("label", detail.label)
    private fun detail(from: JSONObject) = Detail(Kind.valueOf(from.getString("kind")), from.getString("value"), from.getString("label"))

    private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

    companion object {
        const val DAYS = 30
    }
}

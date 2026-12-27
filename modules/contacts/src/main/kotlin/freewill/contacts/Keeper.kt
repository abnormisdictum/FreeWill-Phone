package freewill.contacts

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import android.util.Base64
import freewill.contracts.Code
import freewill.contracts.Entry
import freewill.contracts.Kept
import freewill.contracts.Place
import freewill.contracts.Problem
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

/** Writes entries down with every row that Android has for them, and reads them again. */
internal class Keeper(private val context: Context) {

    fun keep(entry: Entry): Kept {
        val starred = context.contentResolver.ask(RawContacts.CONTENT_URI, arrayOf(RawContacts.STARRED), "${RawContacts._ID}=${entry.id}") { it.getInt(0) == 1 }.firstOrNull() ?: throw Problem("That card is no longer there.", Code.NOT_FOUND)
        val rows = context.contentResolver.ask(Data.CONTENT_URI, COLUMNS, "${Data.RAW_CONTACT_ID}=${entry.id} AND ${Data.MIMETYPE}!='${Photo.CONTENT_ITEM_TYPE}'", ::row)
        val content = JSONObject().put("type", entry.place.type).put("name", entry.place.name).put("set", entry.place.set).put("starred", starred).put("rows", JSONArray(rows))
        picture(entry.id)?.let { content.put("picture", Base64.encodeToString(it, Base64.NO_WRAP)) }
        return Kept(entry.name, content.toString(), entry.id)
    }

    /** What was kept, in parts. */
    class Opened(val place: Place, val starred: Boolean, val rows: List<ContentValues>, val picture: ByteArray?)

    fun open(kept: Kept): Opened = JSONObject(kept.content).run {
        val rows = getJSONArray("rows")
        Opened(
            Place(getString("type"), getString("name"), getString("set")), getBoolean("starred"), (0 until rows.length()).map { values(rows.getJSONObject(it)) },
            optString("picture").takeIf(String::isNotEmpty)?.let { Base64.decode(it, Base64.NO_WRAP) },
        )
    }

    /** Only what is there: bytes are marked, as a text can't hold them. */
    private fun row(at: Cursor) = JSONObject().apply {
        COLUMNS.forEachIndexed { place, column ->
            when (at.getType(place)) {
                Cursor.FIELD_TYPE_NULL -> Unit
                Cursor.FIELD_TYPE_BLOB -> put(BYTES + column, Base64.encodeToString(at.getBlob(place), Base64.NO_WRAP))
                else -> put(column, at.getString(place))
            }
        }
    }

    private fun values(row: JSONObject) = ContentValues().apply {
        row.keys().forEach { key -> if (key.startsWith(BYTES)) put(key.removePrefix(BYTES), Base64.decode(row.getString(key), Base64.NO_WRAP)) else put(key, row.getString(key)) }
    }

    /** The photo of [entry] alone, in full size. */
    fun picture(entry: Long): ByteArray? = try {
        context.contentResolver.openInputStream(ContentUris.withAppendedId(RawContacts.CONTENT_URI, entry).buildUpon().appendPath(RawContacts.DisplayPhoto.CONTENT_DIRECTORY).build())?.use { it.readBytes() }
    } catch (_: IOException) {
        null // This is how Android says that there is none.
    }

    private companion object {
        const val BYTES = "bytes:"
        val COLUMNS = arrayOf(Data.MIMETYPE, Data.IS_PRIMARY, Data.IS_SUPER_PRIMARY) + (1..15).map { "data$it" }
    }
}

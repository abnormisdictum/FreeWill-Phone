package freewill.app

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import org.robolectric.Robolectric

/** As much of Android's contact storage as the tests need: tables that answer the same questions. Each person is one card with one entry on the phone itself. */
class FakeContacts : ContentProvider() {
    private val tables by lazy {
        SQLiteDatabase.create(null).apply {
            execSQL("CREATE TABLE raw_contacts (_id INTEGER PRIMARY KEY, contact_id, display_name, account_type, account_name, data_set, deleted DEFAULT 0, starred DEFAULT 0)")
            execSQL("CREATE TABLE contacts (_id INTEGER PRIMARY KEY, lookup, display_name, display_name_alt, photo_uri, starred DEFAULT 0)")
            execSQL("CREATE TABLE data (_id INTEGER PRIMARY KEY, contact_id, raw_contact_id, mimetype, is_primary DEFAULT 0, is_super_primary DEFAULT 0, data_version DEFAULT 0, is_read_only DEFAULT 0, ${(1..15).joinToString { "data$it" }}, data_sync1, data_sync2, data_sync3, data_sync4)")
            execSQL("CREATE TABLE groups (_id INTEGER PRIMARY KEY, title, system_id, auto_add DEFAULT 0, favorites DEFAULT 0, deleted DEFAULT 0, account_type, account_name, data_set)")
            execSQL("CREATE TABLE settings (account_type, account_name, data_set)")
            execSQL("CREATE TABLE aggregation_exceptions (_id INTEGER PRIMARY KEY, raw_contact_id1, raw_contact_id2, type)")
        }
    }

    fun add(id: Long, name: String, number: String) {
        tables.execSQL("INSERT INTO contacts (_id, lookup, display_name, display_name_alt) VALUES ($id, 'k$id', ?, ?)", arrayOf(name, name))
        tables.execSQL("INSERT INTO raw_contacts (_id, contact_id, display_name) VALUES ($id, $id, ?)", arrayOf(name))
        tables.execSQL("INSERT INTO data (contact_id, raw_contact_id, mimetype, data1) VALUES ($id, $id, '${StructuredName.CONTENT_ITEM_TYPE}', ?)", arrayOf(name))
        tables.execSQL("INSERT INTO data (contact_id, raw_contact_id, mimetype, data1, data2) VALUES ($id, $id, '${Phone.CONTENT_ITEM_TYPE}', ?, 2)", arrayOf(number))
    }

    fun number(id: Long, number: String) = tables.execSQL("UPDATE data SET data1 = ? WHERE raw_contact_id = $id AND mimetype = '${Phone.CONTENT_ITEM_TYPE}'", arrayOf(number))
    fun numberOf(id: Long): String? = tables.rawQuery("SELECT data1 FROM data WHERE raw_contact_id = $id AND mimetype = '${Phone.CONTENT_ITEM_TYPE}'", null).use { if (it.moveToFirst()) it.getString(0) else null }

    /** How often an entry was deleted. */
    @Volatile var deleted = 0

    override fun onCreate() = true
    override fun query(uri: Uri, columns: Array<String>?, which: String?, values: Array<String>?, order: String?) = tables.query(uri.pathSegments.first(), columns, which, values, null, null, order)

    override fun insert(uri: Uri, values: ContentValues?): Uri = ContentUris.withAppendedId(uri, tables.insertOrThrow(uri.pathSegments.first(), null, values))
    override fun update(uri: Uri, values: ContentValues?, which: String?, given: Array<String>?) = tables.update(uri.pathSegments.first(), values, idIn(uri), null)
    override fun delete(uri: Uri, which: String?, given: Array<String>?): Int {
        if (uri.pathSegments.first() == "raw_contacts") { deleted++; tables.delete("contacts", idIn(uri), null) }
        return tables.delete(uri.pathSegments.first(), idIn(uri), null)
    }

    override fun getType(uri: Uri) = null
    private fun idIn(uri: Uri) = uri.lastPathSegment?.toLongOrNull()?.let { "_id = $it" }

    companion object {
        fun start(): FakeContacts = Robolectric.setupContentProvider(FakeContacts::class.java, ContactsContract.AUTHORITY)
    }
}

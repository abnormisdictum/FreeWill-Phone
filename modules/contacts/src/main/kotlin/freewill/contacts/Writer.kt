package freewill.contacts

import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.OperationApplicationException
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.AggregationExceptions
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.Contacts as Cards
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.RawContacts
import freewill.contracts.Code
import freewill.contracts.Detail
import freewill.contracts.Edit
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.Place
import freewill.contracts.Problem
import freewill.contracts.same
import java.io.IOException

/** Changes contacts. Each change is done as a whole or not at all. */
internal class Writer(private val context: Context, private val groups: () -> List<Reader.Group>) {
    private val store = context.contentResolver

    /** Makes a new entry in [place], and gives its number. */
    fun add(place: Place): Long = ContentUris.parseId(run(listOf(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI).withValues(valuesOf(place)).build())).first() ?: throw refused())

    fun edit(edits: List<Edit>) {
        run(edits.map(::operation))
    }

    private fun operation(edit: Edit): ContentProviderOperation {
        val old = edit.old?.let { row(edit.entry, it) }
        val new = edit.new?.let { values(edit.entry, it) }
        return when {
            old == null && new != null -> ContentProviderOperation.newInsert(Data.CONTENT_URI).withValues(new).withValue(Data.RAW_CONTACT_ID, edit.entry).build()
            old != null && new != null -> ContentProviderOperation.newUpdate(old).withValues(new).withExpectedCount(1).build()
            old != null -> ContentProviderOperation.newDelete(old).withExpectedCount(1).build()
            else -> throw IllegalArgumentException("An edit without an old or a new detail")
        }
    }

    /** Where Android keeps [detail] of [entry] now. */
    private fun row(entry: Long, detail: Detail): Uri {
        val rows = store.ask(Data.CONTENT_URI, arrayOf(Data._ID, Data.DATA1), "${Data.RAW_CONTACT_ID}=$entry AND ${Data.MIMETYPE}='${MARKS[detail.kind]}'") { it.getLong(0) to it.getString(1).orEmpty() }
        val written = when (detail.kind) {
            Kind.GROUP -> "${groupIn(placeOf(entry), detail.value)}"
            Kind.RELATION -> ME
            else -> detail.value
        }
        val found = rows.find { it.second == written } ?: rows.find { same(detail.kind, it.second, written) } ?: throw Problem("That was changed in the meantime. Please look again.", Code.CHANGED)
        return ContentUris.withAppendedId(Data.CONTENT_URI, found.first)
    }

    /** [detail] as Android keeps it. */
    private fun values(entry: Long, detail: Detail) = ContentValues().apply {
        put(Data.MIMETYPE, MARKS.getValue(detail.kind))
        when (detail.kind) {
            Kind.GROUP -> put(Data.DATA1, groupIn(placeOf(entry), detail.value) ?: newGroup(placeOf(entry), detail.value))
            Kind.RELATION -> { put(Data.DATA1, ME); putSort(detail.kind, detail.value) }
            else -> { put(Data.DATA1, detail.value.trim()); if (detail.kind in SORTED) putSort(detail.kind, detail.label) }
        }
    }

    private fun ContentValues.putSort(kind: Kind, label: String) = sort(context.resources, kind, label).let { (sort, own) -> put(Data.DATA2, sort); put(Data.DATA3, own) }

    private fun placeOf(entry: Long): Place = store.ask(RawContacts.CONTENT_URI, arrayOf(RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME, RawContacts.DATA_SET), "${RawContacts._ID}=$entry") {
        Place(it.getString(0).orEmpty(), it.getString(1).orEmpty(), it.getString(2).orEmpty())
    }.firstOrNull() ?: throw gone()

    /** The number of the group called [name] among those of [place]. */
    private fun groupIn(place: Place, name: String): Long? = groups().find { it.place == place && it.name == name }?.id

    fun newGroup(place: Place, name: String): Long = ContentUris.parseId(run(listOf(ContentProviderOperation.newInsert(Groups.CONTENT_URI).withValues(valuesOf(place)).withValue(Groups.TITLE, name).withValue(Groups.GROUP_VISIBLE, 1).build())).first() ?: throw refused())

    fun delete(entries: List<Long>) {
        run(entries.map { ContentProviderOperation.newDelete(ContentUris.withAppendedId(RawContacts.CONTENT_URI, it)).build() })
    }

    /** Joins the [pairs] of entries, or keeps them apart from now on. Android then makes the cards anew. */
    fun bind(pairs: List<Pair<Long, Long>>, together: Boolean) {
        run(pairs.map { (one, other) ->
            ContentProviderOperation.newUpdate(AggregationExceptions.CONTENT_URI).withValue(AggregationExceptions.RAW_CONTACT_ID1, one).withValue(AggregationExceptions.RAW_CONTACT_ID2, other)
                .withValue(AggregationExceptions.TYPE, if (together) AggregationExceptions.TYPE_KEEP_TOGETHER else AggregationExceptions.TYPE_KEEP_SEPARATE).build()
        })
    }

    fun favourite(person: Person, on: Boolean) {
        run(listOf(ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Cards.CONTENT_URI, person.id)).withValue(Cards.STARRED, if (on) 1 else 0).build()))
    }

    /** Makes [detail] the one to use for the whole card. */
    fun main(detail: Detail) {
        run(listOf(ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Data.CONTENT_URI, detail.id)).withValue(Data.IS_PRIMARY, 1).withValue(Data.IS_SUPER_PRIMARY, 1).build()))
    }

    /** Gives [entry] the [picture], a square JPEG, which Android then shows for the whole card. */
    fun picture(entry: Long, picture: ByteArray) {
        val where = ContentUris.withAppendedId(RawContacts.CONTENT_URI, entry).buildUpon().appendPath(RawContacts.DisplayPhoto.CONTENT_DIRECTORY).build()
        guarded {
            store.openAssetFileDescriptor(where, "rw")?.use { file -> file.createOutputStream().use { it.write(picture) } } ?: throw refused()
        }
    }

    fun noPicture(entries: List<Long>) {
        run(listOf(ContentProviderOperation.newDelete(Data.CONTENT_URI).withSelection("${Data.RAW_CONTACT_ID} IN (${entries.joinToString()}) AND ${Data.MIMETYPE}='${Photo.CONTENT_ITEM_TYPE}'", null).build()))
    }

    /** Puts an entry with these [rows] into [place], and gives its new number. */
    fun putBack(place: Place, starred: Boolean, rows: List<ContentValues>): Long {
        val entry = add(place)
        try {
            fill(entry, starred, rows)
        } catch (failure: Throwable) {
            delete(listOf(entry)) // rather no entry than half of one
            throw failure
        }
        return entry
    }

    private fun fill(entry: Long, starred: Boolean, rows: List<ContentValues>) {
        run(rows.map { ContentProviderOperation.newInsert(Data.CONTENT_URI).withValues(it).withValue(Data.RAW_CONTACT_ID, entry).build() } +
            ContentProviderOperation.newUpdate(ContentUris.withAppendedId(RawContacts.CONTENT_URI, entry)).withValue(RawContacts.STARRED, if (starred) 1 else 0).build())
    }

    /** [rows] for an entry in [place], which has groups of its own: those with the same names, made where it has none. */
    fun inGroupsOf(place: Place, rows: List<ContentValues>): List<ContentValues> {
        val names = groups().associate { it.id to it.name }
        return rows.mapNotNull { row ->
            if (row.getAsString(Data.MIMETYPE) != MARKS[Kind.GROUP]) row
            else names[row.getAsLong(Data.DATA1)]?.let { name -> ContentValues(row).apply { put(Data.DATA1, groupIn(place, name) ?: newGroup(place, name)) } }
        }
    }

    /** The answer of each of [operations]: where the new thing is, if it made one. */
    private fun run(operations: List<ContentProviderOperation>): List<Uri?> = if (operations.isEmpty()) emptyList() else guarded { store.applyBatch(ContactsContract.AUTHORITY, ArrayList(operations)).map { it.uri } }

    private fun <T> guarded(change: () -> T): T = try {
        change()
    } catch (notAllowed: SecurityException) {
        throw Problem("Gjallarhorn Phone may not change your contacts yet.", Code.NO_ACCESS, notAllowed)
    } catch (outdated: OperationApplicationException) {
        throw Problem("That was changed in the meantime. Please look again.", Code.CHANGED, outdated)
    } catch (notTaken: IllegalArgumentException) {
        // From Android 16 on, the person can choose one account for all new contacts, and Android then takes none elsewhere.
        throw refused(notTaken)
    } catch (full: IOException) {
        throw refused(full)
    }

    private fun refused(cause: Throwable? = null) = Problem("Android didn't save that. Try another account.", cause = cause)
    private fun gone() = Problem("That card is no longer there.", Code.NOT_FOUND)

    private companion object {
        /** The kinds of which there are several sorts. */
        val SORTED = setOf(Kind.NUMBER, Kind.EMAIL, Kind.ADDRESS, Kind.BIRTHDAY, Kind.DATE)
    }
}

/** An account's columns, which must be empty and not "" for the phone's own contacts. */
internal fun valuesOf(place: Place) = ContentValues().apply {
    put(RawContacts.ACCOUNT_TYPE, place.type.ifEmpty { null })
    put(RawContacts.ACCOUNT_NAME, place.name.ifEmpty { null })
    put(RawContacts.DATA_SET, place.set.ifEmpty { null })
}

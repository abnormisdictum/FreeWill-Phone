package freewill.contacts

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.AggregationExceptions
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.Contacts as Cards
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.RawContacts
import freewill.contracts.Code
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Entry
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.Place
import freewill.contracts.Problem
import freewill.contracts.Reach
import freewill.contracts.same

/** Reads all contacts in a few questions, and puts the answers together. */
internal class Reader(private val context: Context) {

    fun read(): Contacts {
        val groups = groups()
        val entries = entries()
        val rows = rows(groups.associate { it.id to it.name })
        val people = people(entries, rows.groupBy { it.card })
        val places = (entries.map { it.second.place } + groups.map { it.place } + known()).distinct()
        val describe = Places(context)
        return Contacts(people, places.map(describe::describe), groups.map { it.name }.distinct().sorted(), apart(), usualLabels(context.resources))
    }

    /** A group, which belongs to one account. */
    class Group(val id: Long, val name: String, val place: Place)

    /** The groups that people made. Android's own, such as "My Contacts", stay out. */
    fun groups(): List<Group> = ask(Groups.CONTENT_URI, arrayOf(Groups._ID, Groups.TITLE) + PLACE, "${Groups.DELETED}=0 AND ${Groups.SYSTEM_ID} IS NULL AND ${Groups.AUTO_ADD}=0 AND ${Groups.FAVORITES}=0") {
        Group(it.getLong(0), it.text(1), it.place(2))
    }.filter { it.name.isNotBlank() }

    /** Every entry, with the number of the card that it is on. */
    private fun entries(): List<Pair<Long, Entry>> = ask(RawContacts.CONTENT_URI, arrayOf(RawContacts.CONTACT_ID, RawContacts._ID, RawContacts.DISPLAY_NAME_PRIMARY) + PLACE, "${RawContacts.DELETED}=0") {
        it.getLong(0) to Entry(it.getLong(1), it.place(3), it.text(2))
    }

    /** Accounts that say how their contacts are shown are there even while they have none. */
    private fun known(): List<Place> = ask(ContactsContract.Settings.CONTENT_URI, PLACE) { it.place(0) }

    /** One row of a card: a detail in one place, or a way to reach them in another app. */
    private class Row(val card: Long, val detail: Detail?, val reach: Reach?)

    private fun rows(groups: Map<Long, String>): List<Row> = ask(Data.CONTENT_URI, arrayOf(Data.CONTACT_ID, Data.RAW_CONTACT_ID, Data._ID, Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3, Data.IS_SUPER_PRIMARY)) {
        val mark = it.text(3)
        Row(it.getLong(0), detail(it, mark, groups), reach(mark, it.getLong(2)))
    }

    private fun detail(row: Cursor, mark: String, groups: Map<Long, String>): Detail? {
        val sort = row.getInt(5)
        val kind = when {
            mark == Event.CONTENT_ITEM_TYPE -> if (sort == Event.TYPE_BIRTHDAY) Kind.BIRTHDAY else Kind.DATE
            else -> MARKS.entries.find { it.value == mark }?.key ?: return null
        }
        val label = label(context.resources, kind, sort, row.getString(6))
        val written = row.text(4)
        val value = when (kind) {
            Kind.GROUP -> groups[row.getLong(4)].orEmpty()
            Kind.RELATION -> if (written.equals(ME, ignoreCase = true)) label else ""
            else -> written
        }
        return if (value.isBlank()) null else Detail(kind, value, if (kind == Kind.RELATION) "" else label, row.getInt(7) == 1, listOf(row.getLong(1)), row.getLong(2))
    }

    private fun people(entries: List<Pair<Long, Entry>>, rows: Map<Long, List<Row>>): List<Person> {
        val byCard = entries.groupBy({ it.first }, { it.second })
        return ask(Cards.CONTENT_URI, arrayOf(Cards._ID, Cards.LOOKUP_KEY, Cards.DISPLAY_NAME_PRIMARY, Cards.DISPLAY_NAME_ALTERNATIVE, Cards.PHOTO_URI, Cards.STARRED)) {
            val own = rows[it.getLong(0)].orEmpty()
            val name = it.text(2).ifBlank { "No name" }
            Person(it.getLong(0), it.text(1), name, it.text(3).ifBlank { name }, it.text(4), it.getInt(5) == 1, byCard[it.getLong(0)].orEmpty(), merged(own.mapNotNull { row -> row.detail }), own.mapNotNull { row -> row.reach })
        }.filter { it.entries.isNotEmpty() }
    }

    /** The pairs of entries that must stay apart. */
    private fun apart(): Set<Pair<Long, Long>> = ask(AggregationExceptions.CONTENT_URI, arrayOf(AggregationExceptions.RAW_CONTACT_ID1, AggregationExceptions.RAW_CONTACT_ID2), "${AggregationExceptions.TYPE}=${AggregationExceptions.TYPE_KEEP_SEPARATE}") {
        minOf(it.getLong(0), it.getLong(1)) to maxOf(it.getLong(0), it.getLong(1))
    }.toSet()

    /** The numbers of the entries that have a photo. */
    fun pictured(): Set<Long> = ask(Data.CONTENT_URI, arrayOf(Data.RAW_CONTACT_ID), "${Data.MIMETYPE}='${Photo.CONTENT_ITEM_TYPE}' AND ${Photo.PHOTO} IS NOT NULL") { it.getLong(0) }.toSet()

    /** The photo of [entry] as Android keeps it for lists. */
    fun smallPicture(entry: Long): ByteArray? = ask(Data.CONTENT_URI, arrayOf(Photo.PHOTO), "${Data.RAW_CONTACT_ID}=$entry AND ${Data.MIMETYPE}='${Photo.CONTENT_ITEM_TYPE}' AND ${Photo.PHOTO} IS NOT NULL") { it.getBlob(0) }.firstOrNull()

    private fun <T : Any> ask(where: Uri, columns: Array<String>, which: String? = null, read: (Cursor) -> T): List<T> = context.contentResolver.ask(where, columns, which, read)
}

/** Every row of [where] for which [which] holds, as [read] makes it. */
internal fun <T : Any> ContentResolver.ask(where: Uri, columns: Array<String>, which: String? = null, read: (Cursor) -> T): List<T> = try {
    query(where, columns, which, null, null)?.use { row -> buildList { while (row.moveToNext()) add(read(row)) } }.orEmpty()
} catch (refused: SecurityException) {
    throw Problem("Gjallarhorn Phone may not see your contacts yet.", Code.NO_ACCESS, refused)
}

/** One detail for each that is the same in several places. */
internal fun merged(details: List<Detail>): List<Detail> = details.fold(emptyList()) { kept, next ->
    val twin = kept.indexOfFirst { it.kind == next.kind && same(it.kind, it.value, next.value) }
    if (twin < 0) kept + next else kept.toMutableList().also { it[twin] = join(it[twin], next) }
}

private fun join(one: Detail, other: Detail) = one.copy(main = one.main || other.main, entries = (one.entries + other.entries).distinct(), label = one.label.ifEmpty { other.label })

private val PLACE = arrayOf(RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME, RawContacts.DATA_SET)

private fun Cursor.text(column: Int) = getString(column).orEmpty()
private fun Cursor.place(from: Int) = Place(text(from), text(from + 1), text(from + 2))

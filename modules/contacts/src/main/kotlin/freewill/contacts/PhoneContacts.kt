package freewill.contacts

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Edit
import freewill.contracts.Entry
import freewill.contracts.Kept
import freewill.contracts.Person
import freewill.contracts.Place

/** The phone's own storage for contacts, which DAVx5 and other apps use too. Nothing is copied out of it. */
class PhoneContacts(private val context: Context) {
    private val reader = Reader(context)
    private val writer = Writer(context, reader::groups)
    private val keeper = Keeper(context)

    fun read(): Contacts = reader.read()

    /** Calls [changed] whenever something about the contacts changes, by whomever. */
    fun watch(changed: () -> Unit) {
        context.contentResolver.registerContentObserver(ContactsContract.AUTHORITY_URI, true, object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = changed()
        })
    }

    /** One of the entries of the card or entry at [where], an address that another app sent; null when there is none. */
    fun entryAt(where: Uri): Long? {
        val number = where.lastPathSegment?.toLongOrNull()
        if (where.pathSegments.firstOrNull() == "raw_contacts") return number
        val card = ContactsContract.Contacts.lookupContact(context.contentResolver, where) ?: return null
        return read().people.find { it.id == ContentUris.parseId(card) }?.entries?.first()?.id
    }

    /** Adds an entry with [details] in [place]. Gives its number. */
    fun add(place: Place, details: List<Detail>): Long {
        val entry = writer.add(place)
        try {
            writer.edit(details.map { Edit(entry, null, it) })
        } catch (failure: Throwable) {
            writer.delete(listOf(entry)) // rather no entry than an empty one
            throw failure
        }
        return entry
    }

    fun edit(edits: List<Edit>) = writer.edit(edits)

    /** Deletes [entries], and gives what is needed to put them back. */
    fun delete(entries: List<Entry>): List<Kept> = entries.map(keeper::keep).also { writer.delete(entries.map(Entry::id)) }

    /** Puts deleted entries back. They get new numbers, which it gives. */
    fun putBack(entries: List<Kept>): List<Long> = entries.map { kept ->
        val opened = keeper.open(kept)
        writer.putBack(opened.place, opened.starred, opened.rows).also { entry -> opened.picture?.let { writer.picture(entry, it) } }
    }

    fun remove(entries: List<Long>) = writer.delete(entries)
    fun bind(pairs: List<Pair<Long, Long>>, together: Boolean) = writer.bind(pairs, together)
    fun favourite(person: Person, on: Boolean) = writer.favourite(person, on)
    fun main(detail: Detail) = writer.main(detail)
    fun picture(entry: Long, picture: ByteArray) = writer.picture(entry, picture)
    fun noPicture(entries: List<Long>) = writer.noPicture(entries)
    fun newGroup(place: Place, name: String) = writer.newGroup(place, name)
}

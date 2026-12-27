package freewill.contacts

import android.content.res.Resources
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Relation
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import freewill.contracts.Kind
import freewill.contracts.Reach
import freewill.contracts.Way

/** The mark that Android puts on each kind of detail. Birthdays and other dates share one. */
internal val MARKS = mapOf(
    Kind.NAME to StructuredName.CONTENT_ITEM_TYPE,
    Kind.NUMBER to Phone.CONTENT_ITEM_TYPE,
    Kind.EMAIL to Email.CONTENT_ITEM_TYPE,
    Kind.ADDRESS to StructuredPostal.CONTENT_ITEM_TYPE,
    Kind.BIRTHDAY to Event.CONTENT_ITEM_TYPE,
    Kind.DATE to Event.CONTENT_ITEM_TYPE,
    Kind.RELATION to Relation.CONTENT_ITEM_TYPE,
    Kind.COMPANY to Organization.CONTENT_ITEM_TYPE,
    Kind.WEBSITE to Website.CONTENT_ITEM_TYPE,
    Kind.NOTE to Note.CONTENT_ITEM_TYPE,
    Kind.GROUP to GroupMembership.CONTENT_ITEM_TYPE,
)

/** The name in a relation that means the owner of the phone: "Brother: Me" on a card is their brother. */
internal const val ME = "Me"

/** The usual sorts of a kind, by Android's number for each, the likeliest first. */
private val SORTS = mapOf(
    Kind.NUMBER to listOf(Phone.TYPE_MOBILE, Phone.TYPE_HOME, Phone.TYPE_WORK, Phone.TYPE_MAIN, Phone.TYPE_OTHER),
    Kind.EMAIL to listOf(Email.TYPE_HOME, Email.TYPE_WORK, Email.TYPE_OTHER),
    Kind.ADDRESS to listOf(StructuredPostal.TYPE_HOME, StructuredPostal.TYPE_WORK, StructuredPostal.TYPE_OTHER),
    Kind.DATE to listOf(Event.TYPE_ANNIVERSARY, Event.TYPE_OTHER),
)

internal fun usualLabels(words: Resources): Map<Kind, List<String>> = SORTS.mapValues { (kind, sorts) -> sorts.map { label(words, kind, it, null) } }

/** What a sort of a detail is called: Android's own word, or the person's in [own]. */
internal fun label(words: Resources, kind: Kind, sort: Int, own: String?): String = when (kind) {
    Kind.NUMBER -> Phone.getTypeLabel(words, sort, own)
    Kind.EMAIL -> Email.getTypeLabel(words, sort, own)
    Kind.ADDRESS -> StructuredPostal.getTypeLabel(words, sort, own)
    Kind.RELATION -> Relation.getTypeLabel(words, sort, own)
    Kind.DATE -> if (sort == Event.TYPE_CUSTOM && !own.isNullOrBlank()) own else words.getString(Event.getTypeResource(sort))
    else -> ""
}.toString()

/** Android's number for what is called [label], and the word to keep beside it when Android has none. */
internal fun sort(words: Resources, kind: Kind, label: String): Pair<Int, String?> = when (kind) {
    Kind.BIRTHDAY -> Event.TYPE_BIRTHDAY to null
    Kind.NUMBER, Kind.EMAIL, Kind.ADDRESS, Kind.RELATION, Kind.DATE -> ANDROIDS.find { label(words, kind, it, null).equals(label.trim(), ignoreCase = true) }?.let { it to null } ?: (CUSTOM to label.trim())
    else -> CUSTOM to null
}

/** The numbers that Android gives to sorts. Those past a kind's last one have the same word as "custom", which comes to the same. */
private val ANDROIDS = 1..20
private const val CUSTOM = 0

/** An app that adds its own ways to reach people. [type] is its account in the contacts. */
internal class Messenger(val name: String, val type: String, val ways: Map<String, Way>)

private const val ITEM = "vnd.android.cursor.item/vnd."

internal val MESSENGERS = listOf(
    Messenger("WhatsApp", "com.whatsapp", mapOf(ITEM + "com.whatsapp.profile" to Way.CHAT, ITEM + "com.whatsapp.voip.call" to Way.CALL, ITEM + "com.whatsapp.video.call" to Way.VIDEO)),
    Messenger("WhatsApp Business", "com.whatsapp.w4b", mapOf(ITEM + "com.whatsapp.w4b.profile" to Way.CHAT, ITEM + "com.whatsapp.w4b.voip.call" to Way.CALL, ITEM + "com.whatsapp.w4b.video.call" to Way.VIDEO)),
    Messenger("Signal", "org.thoughtcrime.securesms", mapOf(ITEM + "org.thoughtcrime.securesms.contact" to Way.CHAT, ITEM + "org.thoughtcrime.securesms.call" to Way.CALL, ITEM + "org.thoughtcrime.securesms.videocall" to Way.VIDEO)),
    Messenger("Telegram", "org.telegram.messenger", mapOf(ITEM + "org.telegram.messenger.android.profile" to Way.CHAT, ITEM + "org.telegram.messenger.android.call" to Way.CALL, ITEM + "org.telegram.messenger.android.call.video" to Way.VIDEO)),
    Messenger("Threema", "ch.threema.app", mapOf(ITEM + "ch.threema.app.profile" to Way.CHAT, ITEM + "ch.threema.app.call" to Way.CALL)),
)

/** The way to reach someone that a row with [mark] stands for, if it does. */
internal fun reach(mark: String, id: Long): Reach? = MESSENGERS.firstNotNullOfOrNull { app -> app.ways[mark]?.let { Reach(it, app.name, mark, id) } }

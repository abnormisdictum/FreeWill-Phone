package freewill.app

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import freewill.contracts.*
import freewill.door.LauncherDoor
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Tries the app on a phone's real contact storage. Run it on an emulator only, since it deletes every contact:
 * `./gradlew :app:connectedReleaseAndroidTest -PwithTests`.
 */
@RunWith(AndroidJUnit4::class)
class RealContactsTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PhoneApp
    private val modules get() = app.modules
    private val changer = Changer(modules)
    private val here = Place()
    private val whatsapp = Place("com.whatsapp", "WhatsApp")

    @Before @After fun empty() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.run { listOf("READ_CONTACTS", "WRITE_CONTACTS").forEach { grantRuntimePermission(app.packageName, "android.permission.$it") } }
        app.contentResolver.delete(synced(RawContacts.CONTENT_URI).build(), "1", null)
        modules.settings.use { it.write(Choices()) }
        modules.diary.use { it.clear() }
    }

    private fun synced(where: Uri) = where.buildUpon().appendQueryParameter(ContactsContract.CALLER_IS_SYNCADAPTER, "true")
    private fun read() = modules.contacts.use { it.read() }
    private fun find(entry: Long) = checkNotNull(read().find(entry)) { "Entry $entry is gone" }
    private fun number(value: String) = Detail(Kind.NUMBER, value, "Mobile")
    private fun add(name: String, vararg details: Detail) = changer.add(Form(name = name, details = details.toList()), here).entry
    private fun Person.told() = details.map { Triple(it.kind, it.value, it.label) }.toSet()

    private val whole = Form(
        name = "Sam Frostberg", relation = "Brother", groups = setOf("Climbing"),
        details = listOf(
            number("+44 7700 900112"), Detail(Kind.EMAIL, "sam@example.org", "Home"), Detail(Kind.ADDRESS, "12 Mill Lane, Bath", "Home"),
            Detail(Kind.BIRTHDAY, "3 May 1990"), Detail(Kind.COMPANY, "Mill Ltd"), Detail(Kind.WEBSITE, "example.org"), Detail(Kind.NOTE, "Two\nlines"),
        ),
    )

    /** Someone as WhatsApp adds them: an entry of its own, with a row that opens a chat. */
    private fun fromWhatsApp(name: String, number: String): Long {
        fun put(where: Uri, values: ContentValues) = app.contentResolver.insert(synced(where).appendQueryParameter(RawContacts.ACCOUNT_TYPE, whatsapp.type).appendQueryParameter(RawContacts.ACCOUNT_NAME, whatsapp.name).build(), values)
        val entry = put(RawContacts.CONTENT_URI, ContentValues())!!.lastPathSegment!!.toLong()
        listOf(StructuredName.CONTENT_ITEM_TYPE to name, Phone.CONTENT_ITEM_TYPE to number, "vnd.android.cursor.item/vnd.com.whatsapp.profile" to number).forEach { (mark, value) ->
            put(Data.CONTENT_URI, ContentValues().apply { put(Data.RAW_CONTACT_ID, entry); put(Data.MIMETYPE, mark); put(Data.DATA1, value) })
        }
        return entry
    }

    @Test fun keepsEverythingThatIsWritten() {
        val sam = find(changer.add(whole, here).entry)
        assertEquals("Frostberg, Sam", sam.listed)
        assertEquals("Sam", sam.short)
        assertEquals("Brother", sam.relation)
        assertEquals(listOf("Climbing"), sam.groups)
        assertEquals("1990-05-03", sam.all(Kind.BIRTHDAY).single().value)
        assertEquals("Mobile", sam.numbers.single().label)
        assertEquals("Two\nlines", sam.all(Kind.NOTE).single().value)
        assertEquals(10, sam.details.size)
        assertEquals("On this phone", read().account(here)?.label)
    }

    @Test fun changesAndTakesItBack() {
        val entry = changer.add(whole, here).entry
        val before = find(entry)
        val form = modules.editing.use { it.form(before, read()) }
        val details = form.details.filter { it.kind != Kind.EMAIL }.map { if (it.kind == Kind.NUMBER) it.copy(value = "+44 7700 900999", label = "Work") else it }
        val undo = checkNotNull(changer.change(before, read(), form.copy(name = "Samuel Frostberg", details = details, relation = "Friend", groups = setOf("Family"))))
        val after = find(entry)
        assertEquals("Samuel Frostberg", after.name)
        assertEquals("Work" to "+44 7700 900999", after.numbers.single().let { it.label to it.value })
        assertEquals("Friend", after.relation)
        assertEquals(listOf("Family"), after.groups)
        assertEquals(0, after.all(Kind.EMAIL).size)
        changer.takeBack(undo)
        assertEquals(before.told(), find(entry).told())
    }

    @Test fun deletesAndPutsBackWithPhotoAndFavourite() {
        val entry = changer.add(whole, here).entry
        modules.contacts.use { it.picture(entry, jpeg()) }
        modules.contacts.use { it.favourite(find(entry), true) }
        val before = find(entry)
        assertTrue(before.photo.isNotEmpty())
        val undo = changer.delete(before, read())
        assertEquals(0, read().people.size)
        changer.takeBack(undo)
        val after = read().people.single()
        assertEquals(before.told(), after.told())
        assertTrue(after.favourite)
        assertNotNull(modules.photos.use { it.load(after.photo, 100) })
        assertThrows(Problem::class.java) { changer.takeBack(undo) }
    }

    @Test fun movesToAnotherAccountAndBack() {
        val other = Place("com.example.sync", "Work")
        val entry = changer.add(whole, here).entry
        modules.contacts.use { it.picture(entry, jpeg()) }
        val its = fromWhatsApp("Sam Frostberg", "+447700900112")
        if (read().people.size > 1) changer.join(find(entry), find(its))
        val numbers = mutableListOf<Map<Long, Long>>()
        val mover = Changer(modules, numbers::add)
        val before = find(entry)
        val undo = mover.move(before, before.entries.first { it.id == entry }, other, read())
        val after = read().people.single()
        assertEquals(before.told(), after.told())
        assertEquals(setOf(other.name, whatsapp.name), after.entries.map { it.place.name }.toSet())
        assertTrue(after.photo.isNotEmpty())
        mover.takeBack(undo)
        val back = read().people.single()
        assertEquals(before.told(), back.told())
        assertEquals(setOf(here.name, whatsapp.name), back.entries.map { it.place.name }.toSet())
        assertEquals(back.entries.first { it.place.type.isEmpty() }.id, numbers.fold(entry) { now, new -> new[now] ?: now })
    }

    @Test fun offersThePhotoThatAnAppGave() {
        val its = fromWhatsApp("Sam Frostberg", "+447700900112")
        assertEquals(0, modules.contacts.use { it.pictured(find(its).entries) }.size)
        app.contentResolver.insert(synced(Data.CONTENT_URI).build(), ContentValues().apply { put(Data.RAW_CONTACT_ID, its); put(Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE); put(Photo.PHOTO, jpeg()) })
        val entry = modules.contacts.use { it.pictured(find(its).entries) }.single()
        assertNotNull(modules.photos.use { photos -> photos.load(photos.hold(modules.contacts.use { it.pictureOf(entry) }), 100) })
    }

    @Test fun joinsAndSplits() {
        val one = add("Sam Frostberg", number("+44 7700 900112"))
        val other = add("Frosty", number("07700 900112"), number("+44 20 7946 0112"))
        assertEquals(2, read().people.size)
        val undo = changer.join(find(one), find(other))
        assertEquals(setOf(one, other), find(one).entries.map { it.id }.toSet())
        assertEquals(listOf(1, 2), find(one).numbers.map { it.entries.size }.sorted())
        changer.takeBack(undo)
        assertEquals(2, read().people.size)
        changer.join(find(one), find(other))
        changer.splitOff(find(one).entries.first(), find(one))
        assertEquals(2, read().people.size)
        assertEquals(emptyList<Match>(), modules.finding.use { it.doubles(read(), read().people) })
    }

    @Test fun showsWhatWhatsAppAddedWithoutTouchingIt() {
        val own = add("Sam Frostberg", number("+44 7700 900112"))
        val its = fromWhatsApp("Sam Frostberg", "+447700900112")
        if (read().people.size > 1) changer.join(find(own), find(its))
        val sam = find(own)
        assertEquals(listOf("On this phone", "WhatsApp"), read().sources(sam, sam.numbers.single()).sorted())
        assertEquals(Way.CHAT to "WhatsApp", sam.reaches.first().let { it.way to it.app })
        assertFalse(read().own(sam.entries.first { it.id == its }))
        changer.delete(sam, read())
        assertTrue(read().onlyInApps(read().people.single()))
        assertThrows(Problem::class.java) { changer.delete(read().people.single(), read()) }
    }

    @Test fun makesOneNumberTheMainOne() {
        val sam = find(add("Sam", number("+44 7700 900112"), number("+44 7700 900113")))
        modules.contacts.use { it.main(sam.numbers.last()) }
        assertEquals(sam.numbers.last().value, read().people.single().numbers.single { it.main }.value)
    }

    @Test fun cutsAPhotoOutTheSameWayAsOnTheScreen() {
        // Red at the left, blue at the right. Moved to the left end, and then mirrored or turned.
        val file = File(app.cacheDir, "two.png").apply { outputStream().use { twoColours().compress(Bitmap.CompressFormat.PNG, 100, it) } }
        fun leftEdge(framing: Framing): Int = modules.photos.use { photos -> photos.load(photos.hold(photos.cut(Uri.fromFile(file).toString(), framing)), 720)!!.getPixel(10, 360) }
        assertTrue(Color.red(leftEdge(Framing(x = .5f))) > 200)
        assertTrue(Color.blue(leftEdge(Framing(x = -.5f))) > 200)
        assertTrue(Color.blue(leftEdge(Framing(mirrored = true))) > 200)
        assertTrue(Color.blue(leftEdge(Framing(turns = 2))) > 200)
    }

    private fun twoColours() = Bitmap.createBitmap(IntArray(400 * 200) { if (it % 400 < 200) Color.RED else Color.BLUE }, 400, 200, Bitmap.Config.ARGB_8888)
    private fun jpeg() = ByteArrayOutputStream().also { twoColours().compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()

    // The launcher.

    private fun ask(tool: String, vararg values: Pair<String, Any>): JSONObject {
        val about = JSONObject().put("io.modelcontextprotocol/protocolVersion", "2026-07-28").put("io.modelcontextprotocol/clientCapabilities", JSONObject()).put("io.github.abnormisdictum/requestId", UUID.randomUUID().toString())
        val message = JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call").put("params", JSONObject().put("name", tool).put("arguments", JSONObject(values.toMap())).put("_meta", about))
        return JSONObject(modules.mcp.use { it.answer(message.toString()) }).getJSONObject("result")
    }

    private fun JSONObject.data() = getJSONObject("structuredContent")
    private fun JSONObject.code() = getJSONObject("_meta").optString("io.github.abnormisdictum/error")
    private fun allow(vararg abilities: Ability, secret: Set<Long> = emptySet(), places: Set<Place> = setOf(here)) = modules.settings.use { it.write(Choices(abilities = abilities.toSet(), launcherIn = places, secret = secret)) }

    @Test fun nobodyElseGetsThroughTheDoor() {
        LauncherDoor.open(app, true)
        try {
            assertThrows(SecurityException::class.java) { app.contentResolver.call(Uri.parse("content://${app.packageName}.launcher"), "mcp", null, Bundle().apply { putString("message", "{}") }) }
        } finally {
            LauncherDoor.open(app, false)
        }
    }

    @Test fun theLauncherDoesOnlyWhatIsSwitchedOn() {
        val entry = add("Sam Frostberg", number("+44 7700 900112"))
        assertEquals("off", ask("find_contact", "person" to "Sam").code())
        allow(Ability.FIND, places = emptySet())
        assertEquals("not_found", ask("find_contact", "person" to "Sam").code())
        allow(Ability.FIND, secret = setOf(entry))
        assertEquals("not_found", ask("find_contact", "person" to "Sam").code())
        allow(Ability.FIND)
        assertEquals("$entry", ask("find_contact", "person" to "Sam").data().getJSONArray("people").getJSONObject(0).getString("id"))
        assertEquals("off", ask("delete_contact", "person_id" to "$entry", "person" to "Sam Frostberg").code())
        assertEquals(5, modules.diary.use { it.read() }.size)
    }

    @Test fun theLauncherChangesAndTakesBack() {
        allow(Ability.FIND, Ability.CHANGE, Ability.JOIN)
        val id = ask("add_contact", "name" to "Ada Moreau", "number" to "+44 7700 900199", "email" to "", "account" to "").data().getString("id")
        val changed = ask("change_contact", "person_id" to id, "person" to "Ada Moreau", "field" to "number", "old" to "07700 900199", "new" to "+44 7700 900200")
        assertEquals("+44 7700 900200", find(id.toLong()).numbers.single().value)
        assertEquals("changed", ask("change_contact", "person_id" to id, "person" to "Ada Moreau", "field" to "number", "old" to "1234567890", "new" to "1").code())
        assertEquals("changed", ask("delete_contact", "person_id" to id, "person" to "Someone Else").code())
        ask("undo_change", "undo_id" to changed.data().getString("undo_id"), "what" to "the number")
        assertEquals("+44 7700 900199", find(id.toLong()).numbers.single().value)
        ask("delete_contact", "person_id" to id, "person" to "Ada Moreau")
        assertNull(read().find(id.toLong()))
    }

    @Test fun readsManyPeopleAtOnce() {
        repeat(6) { part -> app.contentResolver.applyBatch(ContactsContract.AUTHORITY, ArrayList((0 until 50).flatMap { at -> someone(at * 3, part * 50 + at) })) }
        val start = System.nanoTime()
        val contacts = read()
        android.util.Log.i("GjallarhornPhone", "Read ${contacts.people.size} people in ${(System.nanoTime() - start) / 1_000_000} ms")
        assertEquals(300, contacts.people.size)
    }

    private fun someone(place: Int, count: Int) = listOf(
        ContentProviderOperation.newInsert(RawContacts.CONTENT_URI).withValue(RawContacts.ACCOUNT_TYPE, null).build(),
        ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, place).withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE).withValue(Data.DATA1, "First$count Last$count").build(),
        ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, place).withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE).withValue(Data.DATA1, "+44770090${1000 + count}").build(),
    )
}

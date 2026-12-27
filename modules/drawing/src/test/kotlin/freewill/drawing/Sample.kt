package freewill.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import freewill.contracts.*

/** The people of the mockups, to draw every page with. */
internal object Sample {
    private val family = Place("davx5", "family")
    private val work = Place("davx5", "work")
    private val whatsapp = Place("whatsapp", "me")
    private val signal = Place("signal", "me")

    private val accounts = listOf(
        Account(family, "Family", "DAVx5", Origin.SYNCED), Account(work, "Work", "DAVx5", Origin.SYNCED), Account(Place(), "This phone", "Nothing syncs it", Origin.PHONE),
        Account(whatsapp, "WhatsApp", "WhatsApp", Origin.APP), Account(signal, "Signal", "Signal", Origin.APP),
    )

    private fun person(id: Long, first: String, last: String, place: Place = family, photo: Boolean = true, favourite: Boolean = false) = Person(
        id, "k$id", "$first $last".trim(), if (last.isEmpty()) first else "$last, $first", if (photo) "photo:$id" else "", favourite, listOf(Entry(id * 10, place, first)),
        listOf(Detail(Kind.NUMBER, "+44 7700 90010$id", "Mobile", entries = listOf(id * 10), id = id * 100)),
    )

    private val sam = person(1, "Sam", "Frostberg", favourite = true).copy(
        entries = listOf(Entry(10, family, "Sam"), Entry(11, work, "Sam Frostberg"), Entry(12, whatsapp, "Sam"), Entry(13, signal, "Sam")),
        details = listOf(
            Detail(Kind.NUMBER, "+44 7700 900112", "Mobile", true, listOf(10, 12, 13), 1), Detail(Kind.NUMBER, "+44 20 7946 0112", "Work", false, listOf(11), 2),
            Detail(Kind.EMAIL, "sam@example.org", "Home", false, listOf(10), 3), Detail(Kind.ADDRESS, "12 Mill Lane, Bath", "Home", false, listOf(10), 4),
            Detail(Kind.BIRTHDAY, "1990-05-03", "", false, listOf(10), 5), Detail(Kind.RELATION, "Brother", "", false, listOf(10), 6), Detail(Kind.GROUP, "Close family", "", false, listOf(10), 7),
        ),
        reaches = listOf(Reach(Way.CHAT, "WhatsApp", "a", 1), Reach(Way.CALL, "WhatsApp", "b", 2), Reach(Way.VIDEO, "WhatsApp", "c", 3), Reach(Way.CHAT, "Signal", "d", 4), Reach(Way.CALL, "Signal", "e", 5)),
    )

    private val people = listOf(
        person(2, "Ada", "Moreau", work, favourite = true), person(3, "Ben", "Achterberg"), person(4, "Bianca", "Lund", work, photo = false), person(5, "Carlos", "Vega", favourite = true),
        person(6, "Dora", "Quist", photo = false), person(7, "Ines", "Baptiste", favourite = true), person(8, "Jonas", "Frostberg"), person(9, "Mei", "Tanaka", work, favourite = true), sam,
        person(14, "Sam Frostberg", "", work, photo = false), person(15, "Theo", "Christodoulopoulos-Vandenberg"), person(16, "Tooth & Tide", "", work, photo = false),
    )

    val contacts = Contacts(people, accounts, listOf("Close family", "Climbing"), labels = mapOf(Kind.NUMBER to listOf("Mobile", "Home", "Work"), Kind.EMAIL to listOf("Home", "Work"), Kind.ADDRESS to listOf("Home", "Work")))

    private const val NOON = 1_798_373_000_000

    /** Everything there is to see, with [page] on the screen. */
    fun view(page: Page, choices: Choices = Choices(), photo: Boolean = true) = View(
        trail = listOf(Page.PEOPLE, page).distinct(), contacts = contacts, choices = choices, shown = people, letters = people.map { it.name.take(1) }, favourites = people.filter { it.favourite }, person = 10L,
        match = Match(10, 140), doubles = listOf(Match(10, 140)), picture = if (photo) "photo:1" else "", davx5 = true,
        form = Form(10, "Sam Frostberg", sam.details.take(5), "Brother", setOf("Close family")),
        deeds = listOf(Deed(NOON, "Looked for “Sam”", "Found 2 people"), Deed(NOON + 60_000, "Change Sam Frostberg", "Off, so it didn’t")),
        undos = listOf(Undo("a", NOON, "Sam Frostberg’s number", Undoing.Remove(listOf(10)))),
    )

    /** A face for each of them, drawn here so that no real person's photo is needed. */
    fun photo(from: String, side: Int): Bitmap? = Bitmap.createBitmap(side * 5 / 4, side, Bitmap.Config.ARGB_8888).also { bitmap ->
        val hue = from.substringAfter(':').toInt() * 67f % 360
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun tone(turn: Float, strong: Float, light: Float) = paint.apply { color = Color.HSVToColor(floatArrayOf((hue + turn + 720) % 360, strong, light)) }
        Canvas(bitmap).run {
            drawColor(tone(0f, .35f, .75f).color)
            drawOval(width * .2f, side * .72f, width * .8f, side * 1.4f, tone(140f, .5f, .45f))
            drawCircle(width / 2f, side * .45f, side * .3f, tone(200f, .5f, .25f))
            drawCircle(width / 2f, side * .5f, side * .24f, tone(20f, .3f, .85f))
        }
    }
}

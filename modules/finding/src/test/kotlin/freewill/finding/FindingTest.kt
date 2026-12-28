package freewill.finding

import freewill.contracts.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FindingTest {
    private val family = Place("davx5", "family")
    private val work = Place("davx5", "work")
    private val whatsapp = Place("whatsapp", "me")
    private val finding = Finding()

    private fun person(id: Long, name: String, listed: String = name, place: Place = family, number: String = "", vararg details: Detail) =
        Person(id, "$id", name, listed, entries = listOf(Entry(id, place, name)), details = details.toList() + if (number.isEmpty()) emptyList() else listOf(Detail(Kind.NUMBER, number)))

    private val sam = person(1, "Sam Frostberg", "Frostberg, Sam", number = "+44 7700 900112", details = arrayOf(Detail(Kind.RELATION, "Brother"), Detail(Kind.GROUP, "Climbing")))
    private val office = person(2, "Sam Frostberg Office", "Office, Sam Frostberg", work, "+44 20 7946 0112")
    private val kathryn = person(3, "Kathryn Marín", "Marín, Kathryn", work)
    private val elodie = person(4, "Élodie Abel", "Abel, Élodie")
    private val seven = person(5, "7 Dials Cab", details = arrayOf(Detail(Kind.COMPANY, "Dials Ltd")))
    private val stranger = person(6, "Stranger", place = whatsapp)
    private val contacts = Contacts(listOf(seven, sam, office, kathryn, elodie, stranger), listOf(Account(family, "Family", "DAVx5", Origin.SYNCED), Account(work, "Work", "DAVx5", Origin.SYNCED), Account(whatsapp, "WhatsApp", "WhatsApp", Origin.APP)))

    private fun found(said: String) = finding.find(said, contacts.people).map { it.id }
    private fun shown(choices: Choices = Choices(), filter: Filter = Filter(), query: String = "") = finding.filtered(finding.shown(contacts, choices, query), filter).map { it.id }

    @Test fun `finds the closest name first`() {
        assertEquals(listOf(1L), found("sam frostberg"))
        assertEquals(listOf(2L), found("Sam Frostberg office"))
        assertEquals(listOf(1L, 2L), found("Sam"))
        assertEquals(listOf(4L), found("elodie"))
        assertEquals(emptyList<Long>(), found("Bartholomew"))
        assertEquals(emptyList<Long>(), found(" "))
    }

    @Test fun `finds someone by any part of a long name`() {
        val smith = person(1, "Sam Smith, ABB automation")
        val lee = person(2, "Ann Lee", details = arrayOf(Detail(Kind.COMPANY, "ABB Robotics")))
        fun names(said: String) = finding.find(said, listOf(smith, lee)).map { it.name }
        listOf("Sam Smith", "sam smi", "Smith Sam", "Sam ABB", "Sam automation").forEach { assertEquals(it, listOf(smith.name), names(it)) }
        assertEquals(listOf(lee.name), names("Ann ABB"))
        assertEquals(emptyList<String>(), names("Sam Jones"))
    }

    @Test fun `a search shows whole words before parts of words`() {
        val people = listOf("Gregory Abel", "Greg Young", "Rickardo Armino", "Rick Gervees", "Zoe Greg").mapIndexed { at, name -> person(at + 10L, name) }
        val all = contacts.copy(people = people)
        fun names(query: String) = finding.shown(all, Choices(), query).map { it.name }
        assertEquals(listOf("Greg Young", "Zoe Greg", "Gregory Abel"), names("greg"))
        assertEquals(listOf("Rick Gervees", "Rickardo Armino"), names("Rick"))
        assertEquals(listOf("Rick Gervees"), names("rick g"))
        assertEquals(5, names("").size)
    }

    @Test fun `a search among many people takes no time`() {
        val many = contacts.copy(people = List(5_000) { person(it + 10L, "Greg$it Person${it % 700}", number = "+46 70 ${1_000_000 + it}", details = arrayOf(Detail(Kind.EMAIL, "greg$it@example.org"))) })
        finding.shown(many, Choices())
        val from = System.nanoTime()
        repeat(20) { finding.shown(many, Choices(), "greg$it") }
        val each = (System.nanoTime() - from) / 20 / 1_000_000
        println("One search among 5000 people: $each ms")
        assertTrue("$each ms", each < 50)
    }

    @Test fun `finds by relation, number, company and sound`() {
        assertEquals(listOf(1L), found("my brother"))
        assertEquals(listOf(1L), found("07700 900112"))
        assertEquals(listOf(5L), found("Dials Ltd"))
        assertEquals(listOf(3L), found("Catherine"))
        assertNotEquals(Finding.sound("sam"), Finding.sound("tom"))
    }

    @Test fun `sorts by the first or the last name, with letters before signs`() {
        assertEquals(listOf(4L, 3L, 1L, 2L, 5L), shown())
        assertEquals(listOf(4L, 1L, 3L, 2L, 5L), shown(Choices(byLast = true)))
        assertEquals(listOf("E", "K", "S", "S", "#"), finding.letters(finding.shown(contacts, Choices()), false))
    }

    @Test fun `shows only what isn't hidden`() {
        assertEquals(listOf(4L, 1L, 5L), shown(Choices(hidden = setOf(work))))
        assertEquals(6, shown(Choices(onlyInApps = true)).size)
        assertEquals(listOf(3L, 2L), shown(filter = Filter(work)))
        assertEquals(listOf(1L), shown(filter = Filter(group = "Climbing")))
    }

    @Test fun `an account and a group filter together, and each counts within the other`() {
        val all = finding.shown(contacts.copy(people = contacts.people.map { if (it.id == 2L) it.copy(details = it.details + Detail(Kind.GROUP, "Climbing") + Detail(Kind.GROUP, "Team")) else it }), Choices())
        assertEquals(listOf(2L), finding.filtered(all, Filter(work, "Climbing")).map { it.id })
        assertEquals(emptyList<Long>(), finding.filtered(all, Filter(family, "Team")).map { it.id })
        val counts = finding.counts(all, Filter(work, "Climbing"))
        assertEquals(mapOf(family to 1, work to 1) to 2, counts.places to counts.anyPlace)
        assertEquals(mapOf("Climbing" to 1, "Team" to 1) to 2, counts.groups to counts.anyGroup)
        assertEquals(5, finding.counts(all, Filter()).anyPlace)
        assertEquals(listOf(2L), shown(filter = Filter(work), query = "sam"))
    }

    @Test fun `shows nobody who was hidden, and favourites in their own order`() {
        assertEquals(listOf(4L, 3L, 2L, 5L), shown(Choices(away = setOf(1L))))
        val all = contacts.copy(people = contacts.people.map { it.copy(favourite = it.id != 5L) })
        fun favourites(vararg order: Long) = finding.favourites(all, Choices(order = order.toList())).map { it.id }
        assertEquals(listOf(4L, 3L, 1L, 2L), favourites())
        assertEquals(listOf(2L, 1L, 4L, 3L), favourites(2, 99, 1))
    }

    @Test fun `finds whom the keypad means, by number or by the letters on the keys`() {
        fun dialled(typed: String) = finding.dialled(typed, contacts.people).map { it.person.id }
        assertEquals(listOf(1L), dialled("07700"))
        assertEquals(listOf(1L), dialled("07700900112"))
        assertEquals(listOf(1L, 2L), dialled("726"))
        assertEquals(emptyList<Long>(), dialled("7"))
        assertEquals(emptyList<Long>(), dialled("99999"))
    }

    @Test fun `searches while someone is typing`() {
        assertEquals(listOf(1L, 2L), shown(query = "sa fro"))
        assertEquals(listOf(1L), shown(query = "9001"))
        assertEquals(listOf(3L), shown(query = "marin"))
        assertEquals(5, shown(query = " ").size)
    }

    @Test fun `finds people who are here twice, unless someone said they aren't`() {
        assertEquals(listOf(Match(1, 2)), finding.doubles(contacts, contacts.people))
        assertEquals(emptyList<Match>(), finding.doubles(contacts.copy(apart = setOf(1L to 2L)), contacts.people))
        val same = listOf(person(7, "Ada", number = "07700 900199"), person(8, "Moreau", number = "+447700900199"))
        assertEquals(listOf(Match(7, 8)), finding.doubles(Contacts(same), same))
    }
}

package freewill.editing

import freewill.contracts.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EditingTest {
    private val family = Place("davx5", "family")
    private val whatsapp = Place("whatsapp", "me")
    private val number = Detail(Kind.NUMBER, "+44 7700 900112", "Mobile", entries = listOf(1, 2), id = 10)
    private val birthday = Detail(Kind.BIRTHDAY, "1990-05-03", entries = listOf(1), id = 11)
    private val name = Detail(Kind.NAME, "Sam", entries = listOf(1), id = 12)
    private val climbing = Detail(Kind.GROUP, "Climbing", entries = listOf(1), id = 13)
    private val sam = Person(1, "k", "Sam", entries = listOf(Entry(1, family, "Sam"), Entry(2, whatsapp, "Sam")), details = listOf(name, number, birthday, climbing))
    private val contacts = Contacts(listOf(sam), listOf(Account(family, "Family", "DAVx5", Origin.SYNCED), Account(whatsapp, "WhatsApp", "WhatsApp", Origin.APP)))
    private val editing = Editing()
    private val form = editing.form(sam, contacts)

    @Test fun `a form that nobody touched changes nothing`() {
        assertEquals("3 May 1990", form.details.last().value)
        assertEquals(emptyList<Edit>(), editing.edits(sam, contacts, form))
    }

    @Test fun `changes only the person's own entries`() {
        val new = number.copy(value = "+44 7700 900113")
        assertEquals(listOf(Edit(1, number, new)), editing.edits(sam, contacts, form.copy(details = listOf(new, form.details[1]))))
    }

    @Test fun `adds, removes and renames`() {
        val email = Detail(Kind.EMAIL, " sam@example.org ", "Home")
        val edits = editing.edits(sam, contacts, form.copy(name = "Samuel", details = listOf(form.details[0], email), relation = "Brother", groups = setOf("Family")))
        assertEquals(
            setOf(Edit(1, name, Detail(Kind.NAME, "Samuel")), Edit(1, birthday, null), Edit(1, null, email.copy(value = "sam@example.org")), Edit(1, null, Detail(Kind.RELATION, "Brother")), Edit(1, climbing, null), Edit(1, null, Detail(Kind.GROUP, "Family"))),
            edits.toSet(),
        )
    }

    @Test fun `an empty line is no detail, and a wrong one is refused`() {
        assertEquals(listOf(Detail(Kind.NAME, "Ada")), editing.details(Form(name = " Ada ", details = listOf(Detail(Kind.NUMBER, " ")))))
        assertThrows(Problem::class.java) { editing.details(Form(name = " ")) }
        assertThrows(Problem::class.java) { editing.details(Form(name = "Ada", details = listOf(Detail(Kind.EMAIL, "ada")))) }
    }

    @Test fun `someone whom only an app knows can't be changed`() {
        val alone = sam.copy(entries = sam.entries.drop(1))
        assertThrows(Problem::class.java) { editing.edits(alone, contacts, form) }
    }
}

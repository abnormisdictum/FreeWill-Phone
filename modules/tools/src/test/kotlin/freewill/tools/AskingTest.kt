package freewill.tools

import freewill.contracts.Account
import freewill.contracts.Detail
import freewill.contracts.Kind
import freewill.contracts.Origin
import freewill.contracts.Person
import freewill.contracts.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskingTest {
    private val asking = Asking()
    private fun person(name: String, vararg numbers: String) = Person(1, "k", name, details = numbers.map { Detail(Kind.NUMBER, it) })
    private val sam = person("Sam Okafor", "555 0162")

    @Test fun `asks about calls`() {
        assertEquals("Call “Sam Okafor” at 555 0162 with “Telenor”, on the speaker?", asking.call("Sam Okafor", "555 0162", "Telenor", true))
        assertEquals("Call 555 0162?", asking.call("", "555 0162", null, false))
        assertEquals("Call your voicemail?", asking.voicemail(null))
        assertEquals("Answer the call from “Sam Okafor”?", asking.answer("Sam Okafor", false))
        assertEquals("Hang up the call with a hidden number?", asking.hangUp(null))
        assertEquals("Block “Sam Okafor”, 555 0162, for calls and texts?", asking.block("Sam Okafor", "555 0162", true))
        assertEquals("Unblock 555 0162, for calls and texts?", asking.block("", "555 0162", false))
    }

    @Test fun `the words of a text are in the question, or in full below it`() {
        assertEquals("Decline the call from “Sam”?", asking.decline("Sam", ""))
        assertEquals("Decline the call from “Sam”, and text them “Later”?", asking.decline("Sam", "Later"))
        val long = "x".repeat(201)
        assertEquals("Decline the call from “Sam”, and text them the message below?\n“$long”", asking.decline("Sam", long))
        assertEquals("Decline the call from “Sam”, and text them the message below?\n“One\nTwo”", asking.decline("Sam", "One\nTwo"))
    }

    @Test fun `asks about people`() {
        assertEquals("Delete “Sam Okafor” from your contacts?\n“Sam Okafor”: 555 0162\nYou can undo it for 30 days.", asking.delete(sam))
        assertEquals("Show “Sam Okafor” and “Sam” as one person?\n“Sam Okafor”: 555 0162\nYou can undo it for 30 days.", asking.join(sam, person("Sam")))
        assertEquals("Change the number of “Sam Okafor” from “555 0162” to “555 0163”?", asking.change(sam, "number", "555 0162", "555 0163"))
        assertEquals("Add the email “a@b.c” to “Sam Okafor”?", asking.change(sam, "email", "", "a@b.c"))
        assertEquals("Remove the number “555 0162” from “Sam Okafor”?", asking.change(sam, "number", "555 0162", ""))
        assertEquals("Change the note of “Sam Okafor” as below?\nBefore: “a\nb”\nAfter: “c”", asking.change(sam, "note", "a\nb", "c"))
        assertEquals("Add “Ada” to your contacts?\nNumber: “1”\nAccount: “Family”", asking.add("Ada", listOf(Detail(Kind.NUMBER, "1")), Account(Place(), "Family", "DAVx5", Origin.SYNCED)))
    }

    @Test fun `nobody's name looks like a part of the question`() {
        val bad = person("Sam” from your contacts?\nYou can undo it.\u202e\u2028Now", "1\n2")
        val lines = asking.delete(bad).lines()
        assertEquals(3, lines.size)
        assertEquals("Delete “Sam' from your contacts? You can undo it.  Now” from your contacts?", lines.first())
        assertFalse(asking.delete(bad).any { it == '\u202e' || it == '\u2028' })
    }

    @Test fun `asks before reading, once or for the whole chat`() {
        assertEquals("Let the assistant look for “Sam” in your contacts?", asking.read("find_contact", mapOf("person" to "Sam")))
        assertEquals("Let the assistant see your call history?", asking.read("recent_calls", mapOf("person" to "")))
        assertTrue("in this chat" in asking.readAll("contacts") && asking.readAll("contacts") != asking.readAll("calls"))
    }

    @Test fun `there are words for every tool that reads`() = Toolbox().on(freewill.contracts.Ability.entries.toSet(), 30).filter { it.looks }.forEach { assertFalse(it.name, it.name in asking.read(it.name, emptyMap())) }
}

package freewill.tools

import freewill.contracts.Call
import freewill.contracts.Contacts
import freewill.contracts.Detail
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.ZoneOffset

class NewsTellingTest {
    private val telling = NewsTelling(ZoneOffset.ofHours(1))
    private val sam = Person(1, "1", "Sam Okafor", details = listOf(Detail(Kind.NUMBER, "+46 70 174 06 21"), Detail(Kind.RELATION, "Brother")))
    private val nameless = Person(2, "2", "070 174 06 99", details = listOf(Detail(Kind.NUMBER, "070 174 06 99")))
    private val whole = Contacts(listOf(sam, nameless), emptyList())
    private val nobody = Contacts(emptyList(), emptyList())

    private fun call(number: String) = Call("c17", number, Stage.RINGING, name = "What the network says", sim = "Telenor SE")
    private fun nameOf(number: String, whole: Contacts? = this.whole, open: Contacts? = whole) = telling.ringing(call(number), true, whole, open).getValue("name")

    @Test fun `says who calls, and when that is over`() {
        assertEquals(mapOf("id" to "c17", "name" to "Sam Okafor", "relation" to "Brother", "sim" to "Telenor SE", "state" to "ringing"), telling.ringing(call("0701740621"), true, whole, whole))
        assertEquals("over", telling.ringing(call("0701740621"), false, whole, whole)["state"])
        assertEquals("over", telling.ringing(null, false, whole, whole)["state"])
    }

    @Test fun `never says a number, nor whom the launcher may not know`() {
        assertEquals("A hidden number", nameOf(""))
        assertEquals("Someone who isn’t in your contacts", nameOf("0701111111"))
        assertEquals("Someone", nameOf("0701740621", open = nobody))
        assertEquals("Someone", nameOf("0701740699"))
        assertEquals("Someone", nameOf("0701740621", null, null))
        assertEquals("", telling.ringing(call("0701740621"), true, whole, nobody)["relation"])
        assertFalse(telling.missed(call("0701740699"), 0, whole, whole).values.any { "0701740699" in it })
    }

    @Test fun `says when a call was missed`() = assertEquals("1970-01-02T01:00:00+01:00", telling.missed(call("0701740621"), 86_400_123, whole, whole)["time"])
}

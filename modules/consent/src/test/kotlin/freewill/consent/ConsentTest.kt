package freewill.consent

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentTest {
    private var time = 1_000L
    private val codes = Codes { time }
    private val sam = mapOf("person" to "Sam")

    private fun make() = codes.make("delete_contact", sam, "Delete Sam?")
    private fun take(code: String, tool: String = "delete_contact", values: Map<String, String> = sam) = codes.take(code, tool, values)

    @Test fun `a code works once`() {
        val code = make()
        assertEquals("Delete Sam?", take(code))
        assertNull(take(code))
        assertNotEquals(make(), make())
    }

    @Test fun `a code is only for the same tool and values, and trying it uses it up`() {
        make().let { assertNull(take(it, tool = "join_contacts")); assertNull(take(it)) }
        make().let { assertNull(take(it, values = mapOf("person" to "Ada"))); assertNull(take(it)) }
        assertNull(take("made up"))
    }

    @Test fun `a code works for five minutes`() {
        val (one, other) = make() to make()
        time += Codes.LIFE_MS
        assertEquals("Delete Sam?", take(one))
        time++
        assertNull(take(other))
    }

    @Test fun `another start of the app knows no code`() = assertNull(Codes { time }.take(make(), "delete_contact", sam))

    @Test fun `only the latest questions are kept`() {
        val all = List(Codes.MOST + 1) { make() }
        assertNull(take(all.first()))
        assertTrue(all.drop(1).all { take(it) != null })
    }

    @Test fun `two calls at once can't both use a code`() {
        val pool = Executors.newFixedThreadPool(8)
        repeat(200) {
            val code = make()
            assertEquals(1, pool.invokeAll(List(8) { Callable { take(code) } }).count { it.get() != null })
        }
        pool.shutdown()
    }

    @Test fun `a chat may read only the part that it got a yes for`() {
        val readers = Readers()
        readers.allow("a", "calls")
        assertTrue(readers.may("a", "calls"))
        assertFalse(readers.may("a", "contacts") || readers.may("b", "calls") || readers.may("", "calls"))
    }
}

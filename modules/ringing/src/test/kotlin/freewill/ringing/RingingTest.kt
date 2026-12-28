package freewill.ringing

import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RingingTest {
    private val done = mutableListOf<String>()
    private val waiting = mutableListOf<Pair<Long, () -> Unit>>()
    private var now = 0L
    private var heard = true
    private var hush = { }
    private val bell = object : Bell {
        override val sounds get() = heard
        override fun hush(number: String) { hush(); done += "hush $number" }
        override fun rest(number: String) { done += "rest $number" }
        override fun ringOn() { done += "ring" }
        override fun stop() { done += "stop" }
    }
    private val ringing = Ringing(bell) { after, job -> waiting += (now + after) to job }

    /** Lets [seconds] go by, long enough for everything if none are given. */
    private fun pass(seconds: Long = 100) {
        now += seconds * 1000
        waiting.filter { it.first <= now }.sortedBy { it.first }.also(waiting::removeAll).forEach { it.second() }
    }
    private fun calls(stage: Stage, id: String = "1") = Calls(listOf(Call(id, "070", stage)))
    private fun rings(id: String = "1") = ringing.follow(calls(Stage.RINGING, id))

    @Test fun `rings on by itself after 12 seconds`() {
        rings()
        assertTrue(ringing.pause("1", "070"))
        ringing.silenced() // Android's word about the pause itself
        ringing.follow(calls(Stage.RINGING))
        pass(11)
        assertEquals(listOf("hush 070"), done)
        pass(1)
        assertEquals(listOf("hush 070", "ring"), done)
        ringing.follow(calls(Stage.TALKING))
        assertEquals("stop", done.last())
    }

    @Test fun `each pause starts the 12 seconds again, for 45 seconds at most`() {
        rings()
        repeat(4) { assertTrue(ringing.pause("1", "070")); pass(11) }
        assertEquals(listOf("hush 070"), done)
        pass(1)
        assertEquals(listOf("hush 070", "ring"), done)
        assertFalse(ringing.pause("1", "070"))
        pass()
        assertEquals(listOf("hush 070", "ring"), done)
    }

    @Test fun `is paused again after it rang on, and silencing it still holds`() {
        rings()
        ringing.pause("1", "070")
        ringing.silenced()
        pass(12)
        assertTrue(ringing.pause("1", "070"))
        assertEquals(listOf("hush 070", "ring", "rest 070"), done)
        pass(12)
        assertEquals("ring", done.last())
        ringing.silenced()
        assertFalse(ringing.pause("1", "070"))
        pass()
        assertEquals(listOf("ring", "stop"), done.takeLast(2))
    }

    @Test fun `stays silent once the call is over`() {
        rings()
        ringing.pause("1", "070")
        ringing.follow(Calls())
        pass()
        assertFalse("ring" in done)
    }

    @Test fun `stays silent once the person wants that, during the pause and after it`() {
        rings()
        ringing.pause("1", "070")
        repeat(2) { ringing.silenced() }
        pass()
        assertFalse("ring" in done)
        rings("2")
        ringing.pause("2", "071")
        ringing.silenced()
        pass()
        done.clear()
        ringing.silenced()
        assertEquals(listOf("stop"), done)
    }

    @Test fun `leaves a phone alone that isn't heard`() {
        heard = false
        rings()
        assertFalse(ringing.pause("1", "070"))
        pass()
        assertEquals(emptyList<String>(), done)
    }

    @Test fun `a pause that fails changes nothing`() {
        rings()
        hush = { error("fault") }
        assertThrows(IllegalStateException::class.java) { ringing.pause("1", "070") }
        pass()
        assertEquals(emptyList<String>(), done)
        hush = { }
        assertTrue(ringing.pause("1", "070"))
    }

    @Test fun `the old call's end of the pause doesn't ring for a new one`() {
        rings()
        ringing.pause("1", "070")
        rings("2")
        pass(5)
        ringing.pause("2", "071")
        pass(7)
        assertFalse("ring" in done)
        pass()
        assertEquals("ring", done.last())
    }

    @Test fun `never rings for a call that ended just before the pause`() {
        rings()
        ringing.follow(Calls())
        assertFalse(ringing.pause("1", "070"))
        pass()
        assertEquals(emptyList<String>(), done)
    }
}

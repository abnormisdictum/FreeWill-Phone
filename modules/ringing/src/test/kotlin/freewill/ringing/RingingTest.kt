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
    private val waiting = mutableListOf<() -> Unit>()
    private var heard = true
    private var hush = { }
    private val bell = object : Bell {
        override val sounds get() = heard
        override fun hush(number: String) { hush(); done += "hush $number" }
        override fun ringOn() { done += "ring" }
        override fun stop() { done += "stop" }
    }
    private val ringing = Ringing(bell) { after, job -> assertEquals(12_000, after); waiting += job }

    private fun pass() = waiting.toList().also { waiting.clear() }.forEach { it() }
    private fun calls(stage: Stage, id: String = "1") = Calls(listOf(Call(id, "070", stage)))
    private fun rings(id: String = "1") = ringing.follow(calls(Stage.RINGING, id))

    @Test fun `rings on by itself, and is paused once for a call`() {
        rings()
        assertTrue(ringing.pause("1", "070"))
        ringing.silenced() // Android's word about the pause itself
        ringing.follow(calls(Stage.RINGING))
        pass()
        assertTrue(ringing.pause("1", "070"))
        pass()
        assertEquals(listOf("hush 070", "ring"), done)
        ringing.follow(calls(Stage.TALKING))
        assertEquals("stop", done.last())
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
        ringing.pause("2", "071")
        waiting.removeAt(0)()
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

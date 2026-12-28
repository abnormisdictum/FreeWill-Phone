package freewill.app

import freewill.contracts.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SlotTest {
    private var made = 0
    private var noted = 0
    private val slot = Slot("Test", {}, { _, _ -> noted++ }) { "module".also { made++ } }

    private fun fail() = assertThrows(Problem::class.java) { slot.use { error("fault") } }

    @Test fun `makes a module afresh after a fault, and leaves it off after four`() {
        repeat(3) { fail() }
        assertEquals("module", slot.use { it })
        assertEquals(4, made)
        repeat(4) { fail() }
        assertTrue(slot.broken)
        assertEquals(7, noted)
        assertThrows(Problem::class.java) { slot.use { it } }
        slot.tryAgain()
        assertEquals("module", slot.use { it })
    }

    @Test fun `what can happen in normal use is no fault`() {
        repeat(9) { assertEquals("No room", assertThrows(Problem::class.java) { slot.use { throw Problem("No room") } }.message) }
        assertFalse(slot.broken)
        assertEquals(1, made)
    }
}

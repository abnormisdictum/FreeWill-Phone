package freewill.app

import freewill.contracts.Ability
import freewill.contracts.CALL_ID
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Code
import freewill.contracts.News
import freewill.contracts.Problem
import freewill.contracts.Stage
import freewill.contracts.Tool
import freewill.tools.Toolbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** What the launcher may do while the phone is locked, and without a question from this app. */
class LockedTest {
    private val calls = LauncherCalls({ error("No module is needed to decide this.") }) { Calls(listOf(Call("1", "070", Stage.RINGING), Call("2", "071", Stage.TALKING))) }
    private val tools: List<Tool> = Toolbox().on(Ability.entries.toSet() + News.entries, 30)

    private fun works(values: Map<String, String>) = tools.filter { calls.isForRinging(it, values) }.map { it.name }.toSet()

    @Test fun `only pausing, answering and declining the call that rings`() = assertEquals(setOf("pause_ringing", "answer_call", "decline_call"), works(mapOf(CALL_ID to "1", "message" to "")))

    @Test fun `nothing without a mark, or with words to send`() {
        assertEquals(emptySet<String>(), works(emptyMap()))
        assertEquals(emptySet<String>(), works(mapOf(CALL_ID to "")))
        assertEquals(setOf("pause_ringing", "answer_call"), works(mapOf(CALL_ID to "1", "message" to "Later")))
    }

    @Test fun `another call than the one that rings is left alone`() = listOf("pause_ringing", "answer_call", "decline_call").forEach { name ->
        listOf("2", "3").forEach { mark -> assertEquals(Code.CHANGED, assertThrows(Problem::class.java) { calls.plan(tools.first { it.name == name }, mapOf(CALL_ID to mark, "message" to "", "speaker" to ""), true) }.code) }
    }
}

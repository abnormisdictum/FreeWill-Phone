package freewill.undo

import freewill.contracts.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.rules.TemporaryFolder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 36])
class UndoStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private var time = System.currentTimeMillis()
    private val store by lazy { UndoStore(folder.root.resolve("undo")) { time } }

    @Test fun `keeps every kind of undoing as it was`() {
        listOf(
            Undoing.Remove(listOf(1, 2)), Undoing.PutBack(listOf(Kept("Sam", "{\"a\":1}", 3))), Undoing.Return(4, Kept("Sam", "{}", 3), listOf(5, 6)), Undoing.Bind(listOf(1L to 2L), false),
            Undoing.Change(listOf(Edit(1, Detail(Kind.NUMBER, "1", "Mobile"), null), Edit(1, null, Detail(Kind.EMAIL, "a@b")))),
        ).forEach { how -> assertEquals(how, store.find(store.keep("It", how))?.how) }
    }

    @Test fun `lists the latest first, and forgets`() {
        val first = store.keep("First", Undoing.Remove(listOf(1)))
        time += 1000
        store.keep("Second", Undoing.Remove(listOf(2)))
        assertEquals(listOf("Second", "First"), store.all().map { it.what })
        store.forget(first)
        assertNull(store.find(first))
    }

    @Test fun `forgets after 30 days`() {
        val id = store.keep("Old", Undoing.Remove(listOf(1)))
        time += 31L * 24 * 60 * 60 * 1000
        assertNull(store.find(id))
        assertEquals(emptyList<Undo>(), store.all())
    }

    @Test fun `a name that leads out of the folder finds nothing`() = assertNull(store.find("../secret"))
}

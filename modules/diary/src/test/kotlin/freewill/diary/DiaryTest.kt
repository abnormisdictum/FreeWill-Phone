package freewill.diary

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.rules.TemporaryFolder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 36])
class DiaryTest {
    @get:Rule val folder = TemporaryFolder()
    private var time = 1_000_000L
    private val diary by lazy { Diary(folder.root.resolve("deeds.txt")) { time } }

    @Test fun `keeps what was done for 30 days`() {
        diary.note("Looked for “Sam”", "Found\n2")
        time += 20L * 24 * 60 * 60 * 1000
        diary.note("Later", "Done")
        assertEquals(listOf("Looked for “Sam”" to "Found\n2", "Later" to "Done"), diary.read().map { it.what to it.result })
        time += 11L * 24 * 60 * 60 * 1000
        assertEquals(listOf("Later"), diary.read().map { it.what })
        diary.clear()
        assertEquals(0, diary.read().size)
    }
}

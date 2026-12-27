package freewill.drawing

import androidx.compose.ui.unit.dp
import freewill.contracts.Accent
import freewill.contracts.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LooksTest {
    @Test fun `every theme can be read with every accent`() = (Theme.entries - Theme.PHONE - Theme.WALLPAPER).forEach { theme ->
        Accent.entries.forEach { accent ->
            palette(theme, accent).run {
                val words = listOf(ink, soft, this.accent, launcher).flatMap { listOf(it to ground, it to card) } + listOf(onAccent to this.accent, ink to tint)
                words.forEach { (front, back) -> assertTrue("$theme $accent $front on $back is ${contrast(front, back)}", contrast(front, back) >= 4.5f) }
            }
        }
    }

    @Test fun `the window decides the layout, not the device`() {
        assertEquals(Room.NARROW, roomFor(411.dp, 891.dp))
        assertEquals(Room.LOW, roomFor(891.dp, 411.dp))
        assertEquals(Room.MIDDLE, roomFor(800.dp, 1280.dp))
        assertEquals(Room.WIDE, roomFor(1280.dp, 800.dp))
    }
}

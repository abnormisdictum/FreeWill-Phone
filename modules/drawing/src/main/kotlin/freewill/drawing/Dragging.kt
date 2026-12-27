package freewill.drawing

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.toOffset

/**
 * Lets one thing in a grid be carried to another place. [onOver] hears when what is carried lies over another one,
 * and [onDrop] when the finger lets go, with whether it had moved at all.
 */
internal class Dragging(private val grid: LazyGridState, private val onOver: (Any, Any) -> Unit, private val onDrop: (Any, Boolean) -> Unit) {
    /** The key of what is carried, or nothing. */
    var carried by mutableStateOf<Any?>(null)
        private set
    private var at by mutableStateOf(Offset.Zero)
    private var moved = false

    fun lift(key: Any) {
        val item = shown(key) ?: return
        at = item.offset.toOffset()
        moved = false
        carried = key
    }

    /** How far what is carried lies from where the grid has it. */
    fun shift(key: Any): Offset = if (key == carried) shown(key)?.let { at - it.offset.toOffset() } ?: Offset.Zero else Offset.Zero

    /** Follows the finger from the moment something was lifted. Until then the finger scrolls and taps as always. */
    val follow = Modifier.pointerInput(this) {
        val slop = viewConfiguration.touchSlop
        awaitPointerEventScope {
            var way = Offset.Zero
            while (true) {
                val finger = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                if (carried == null) { way = Offset.Zero; continue }
                if (finger.pressed) {
                    way += finger.positionChange()
                    if (moved || way.getDistance() > slop) by(if (moved) finger.positionChange() else way)
                } else drop()
                finger.consume()
            }
        }
    }

    private fun by(way: Offset) {
        moved = true
        at += way
        settle()
    }

    /** Changes places with the one below, if it lies over another. */
    private fun settle() {
        val key = carried ?: return
        val own = shown(key) ?: return
        val middle = at + Offset(own.size.width / 2f, own.size.height / 2f)
        val over = grid.layoutInfo.visibleItemsInfo.find { it.key != key && middle.x >= it.offset.x && middle.x < it.offset.x + it.size.width && middle.y >= it.offset.y && middle.y < it.offset.y + it.size.height } ?: return
        // Without this the grid would follow its first item when that one is carried away.
        grid.requestScrollToItem(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
        onOver(key, over.key)
    }

    private fun drop() {
        val key = carried ?: return
        carried = null
        onDrop(key, moved)
    }

    /** Scrolls while something is held over the upper or lower edge. Runs as long as something is carried. */
    suspend fun scrollAtEdges() {
        while (carried != null) {
            withFrameNanos {}
            val tall = shown(carried ?: return)?.size?.height ?: continue
            val beyond = (at.y + tall * .75f - grid.layoutInfo.viewportEndOffset).coerceAtLeast(0f) + (at.y + tall * .25f - grid.layoutInfo.viewportStartOffset).coerceAtMost(0f)
            if (moved && beyond != 0f && grid.scrollBy(beyond * SPEED) != 0f) settle()
        }
    }

    private fun shown(key: Any): LazyGridItemInfo? = grid.layoutInfo.visibleItemsInfo.find { it.key == key }

    private companion object {
        const val SPEED = .12f
    }
}

/** This list with [one] in the place of [other], and those between them closed up. */
internal fun <T> List<T>.carried(one: T, other: T): List<T> = toMutableList().apply { val to = indexOf(other); if (remove(one)) add(to.coerceIn(0, size), one) }

package freewill.contracts

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * How a picture lies behind the square window that is cut out of it: turned by quarter [turns], perhaps
 * [mirrored], [zoom]ed from just filling the window, and moved by [x] and [y] windows.
 */
data class Framing(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f, val turns: Int = 0, val mirrored: Boolean = false) {
    /** How much a picture of [width] by [height] grows to lie behind a window of [side]. */
    fun scale(width: Int, height: Int, side: Float) = side * zoom / min(width, height)

    /** The same, but so that the window has no empty edge. */
    fun kept(width: Int, height: Int): Framing {
        val (across, down) = if (turns % 2 == 0) width to height else height to width
        val short = min(width, height).toFloat()
        return copy(x = within(x, across / short), y = within(y, down / short))
    }

    private fun within(moved: Float, sides: Float) = max(0f, (sides * zoom - 1) / 2).let { room -> if (abs(moved) <= room) moved else moved.coerceIn(-room, room) }

    companion object {
        const val MOST_ZOOM = 5f
    }
}

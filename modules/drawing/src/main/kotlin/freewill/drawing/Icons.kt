package freewill.drawing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The icons, drawn as thin lines on a 24 by 24 grid. */
internal object Icons {
    val back = icon("M15 5l-7 7 7 7")
    val right = icon("M9 5l7 7-7 7")
    val down = icon("M6 9l6 6 6-6")
    val close = icon("M6 6l12 12M18 6L6 18")
    val check = icon("M5 12.5l4.5 4.5L19 7")
    val plus = icon("M12 5v14M5 12h14")
    val search = icon("M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0zM16 16l5 5")
    val funnel = icon("M4 6h16M7 12h10M10 18h4")
    val phone = icon("M6 3h3l2 5-2.5 1.8a12 12 0 0 0 5.7 5.7L16 13l5 2v3a3 3 0 0 1-3 3A15 15 0 0 1 3 6a3 3 0 0 1 3-3z")
    val hangUp = icon("M3 15.500c-.8-1.700-.5-3.300.8-4.500C6 9 9 8 12 8s6 1 8.200 3c1.300 1.200 1.600 2.800.8 4.500l-4.600-1.200v-2.600c-2.800-.9-6-.9-8.800 0v2.600z")
    val text = icon("M4 5h16v11H9l-5 4z")
    val video = icon("M5 7h8a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2zM15 11l6-3v8l-6-3")
    val mail = icon("M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2zM4 7l8 6 8-6")
    val pin = icon("M12 21s7-6.5 7-12a7 7 0 0 0-14 0c0 5.5 7 12 7 12zM9.5 9a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z")
    val globe = icon("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM3.5 12h17M12 3.5c-5 5-5 12 0 17c5-5 5-12 0-17z")
    val person = icon("M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM4 21c1-5 4-7 8-7s7 2 8 7")
    val join = icon("M6 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM3 21c.8-5 3.5-7 7-7M17 13v8M13 17h8")
    val star = icon(STAR)
    val starred = icon(STAR, filled = true)
    val pencil = icon("M4 20l1-4.5L16 4.500l3.500 3.500L8.500 19zM13.500 7l3.500 3.500")
    val turn = icon("M19 12a7 7 0 1 1-2-5l2 2M19 4v5h-5")
    val undo = icon("M5 12a7 7 0 1 0 2-5l-2 2M5 4v5h5")
    val mirror = icon("M12 3v18M9 7L3 17h6zM15 7l6 10h-6z")
    val photo = icon("M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2zM7.2 10a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0zM4 18l6-5 3 2 3-3 5 5")
    val camera = icon("M4 8h4l1.5-3h5L16 8h4v11H4zM8.5 13a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z")
    val share = icon("M12 15V3M8 7l4-4 4 4M5 12v8h14v-8")
    val move = icon("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM9 13h6M12.5 10.500l2.500 2.500-2.500 2.500")
    val hide = icon("M3 12c2-4 5-6 9-6s7 2 9 6c-2 4-5 6-9 6s-7-2-9-6zM4 20L20 4")
    val bin = icon("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5")
    val clock = icon("M3.500 12a8.500 8.500 0 1 0 17 0a8.500 8.500 0 1 0 -17 0zM12 7v5l3.500 2")
    val keypad = icon("M6 6h.01M12 6h.01M18 6h.01M6 12h.01M12 12h.01M18 12h.01M6 18h.01M12 18h.01M18 18h.01", 3f)
    val voicemail = icon("M2.500 12a3.500 3.500 0 1 0 7 0a3.500 3.500 0 1 0 -7 0zM14.500 12a3.500 3.500 0 1 0 7 0a3.500 3.500 0 1 0 -7 0zM6 15.500h12")
    val came = icon("M18 6L6 18M6 9v9h9")
    val went = icon("M6 18L18 6M9 6h9v9")
    val missed = icon("M4 7l8 8 8-8M20 13V7h-6")
    val erase = icon("M8 5h13v14H8l-6-7zM11 9l6 6M17 9l-6 6")
    val sim = icon("M10 2.500h7.500a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2V8z")
    val swap = icon("M7 4L3.500 7.500 7 11M3.500 7.500H20M17 13l3.500 3.500L17 20M20.500 16.500H4")
    val gear = icon("M10.21 5.34L10.51 2.62A9.5 9.5 0 0 1 13.49 2.62L13.79 5.34A6.9 6.9 0 0 1 16.88 7.12L19.38 6.02A9.5 9.5 0 0 1 20.87 8.60L18.66 10.21A6.9 6.9 0 0 1 18.66 13.79L20.87 15.40A9.5 9.5 0 0 1 19.38 17.98L16.88 16.88A6.9 6.9 0 0 1 13.79 18.66L13.49 21.38A9.5 9.5 0 0 1 10.51 21.38L10.21 18.66A6.9 6.9 0 0 1 7.12 16.88L4.62 17.98A9.5 9.5 0 0 1 3.13 15.40L5.34 13.79A6.9 6.9 0 0 1 5.34 10.21L3.13 8.60A9.5 9.5 0 0 1 4.62 6.02L7.12 7.12A6.9 6.9 0 0 1 10.21 5.34zM9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    val mute = icon("M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0zM5 11a7 7 0 0 0 14 0M12 18v3M4 3l16 18")
    val speaker = icon("M4 9v6h4l5 4V5L8 9zM16 9a4 4 0 0 1 0 6M18.500 6.500a8 8 0 0 1 0 11")
    val pause = icon("M8 5v14M16 5v14", 2.4f)
    val headset = icon("M4 15v-3a8 8 0 0 1 16 0v3M4 14h3v6H6a2 2 0 0 1-2-2zM20 14h-3v6h1a2 2 0 0 0 2-2z")
    val grid = icon("M4 4h7v7h-7zM13 4h7v7h-7zM4 13h7v7h-7zM13 13h7v7h-7z")
    val list = icon("M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01")
    val sync = icon("M4 12a8 8 0 0 1 14-5l2 2M20 4v5h-5M20 12a8 8 0 0 1-14 5l-2-2M4 20v-5h5")

    /** The launcher's own line. It is always orange. */
    val wave = icon("M2 12c2 0 2-3 4-3s2.5 8 5 8 2.500-11 5-11 2.500 6 6 6", 2.4f)

    private const val STAR = "M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.9-5.2-2.8-5.2 2.800 1-5.900L3.500 9.700l5.900-.8z"

    private fun icon(path: String, width: Float = 1.8f, filled: Boolean = false) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), fill = if (filled) SolidColor(Color.Black) else null, stroke = SolidColor(Color.Black), strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
}

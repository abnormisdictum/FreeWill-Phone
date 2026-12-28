package freewill.drawing

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.graphics.scale

/** How a call looks: the [photo], if there is one, the colour [near] it, the [deep] one that this runs into, and the [letter] shown without a photo. */
internal class CallLook(val photo: ImageBitmap?, val near: Color, val deep: Color, val letter: Color = near)

/** The look for the photo at [from], or for a [name] without one. Until the photo is there, only the colour of the name is. */
@Composable
internal fun callLook(from: String, name: String): CallLook {
    val source = LocalPhotos.current
    val side = with(LocalDensity.current) { SIDE.roundToPx() }
    val waiting = plainLook(name).let { if (from.isEmpty()) it else CallLook(null, it.near, it.deep) }
    val look by produceState(waiting, from, name, source) {
        value = if (from.isEmpty()) plainLook(name) else withContext(Dispatchers.IO) { source.load(from, side)?.let(::photoLook) ?: plainLook(name) }
    }
    return look
}

private fun photoLook(photo: Bitmap): CallLook = calm(mainColour(photo)).let { CallLook(photo.asImageBitmap(), it, darker(it, .6f)) }

/** Someone without a photo has a colour of their own, always the same. */
internal fun plainLook(name: String): CallLook = calm(Color.hsl(Math.floorMod(name.hashCode(), 360).toFloat(), .44f, .29f)).let { CallLook(null, it, it, Color.White.copy(alpha = .2f).compositeOver(it)) }

/** The mean colour of the lower half of [photo], which is where it fades out. */
private fun mainColour(photo: Bitmap): Color {
    val small = photo.scale(GRAIN, GRAIN).copy(Bitmap.Config.ARGB_8888, false)
    val lower = IntArray(GRAIN * GRAIN / 2).also { small.getPixels(it, 0, GRAIN, 0, GRAIN / 2, GRAIN, GRAIN / 2) }.map(::Color)
    fun mean(part: (Color) -> Float) = lower.map(part).average().toFloat()
    return Color(mean(Color::red), mean(Color::green), mean(Color::blue))
}

/** [colour], made darker until white words are easy to read on it, and on the buttons that lie on it. */
internal fun calm(colour: Color): Color = generateSequence(colour) { darker(it, .95f) }.first { contrast(SOFT, BUTTON.compositeOver(it)) >= 4.5f }

private fun darker(colour: Color, by: Float) = Color(colour.red * by, colour.green * by, colour.blue * by)

/** The colours for words and buttons on [look], whatever the theme is. */
internal fun Palette.on(look: CallLook) = copy(ground = look.deep, card = BUTTON, ink = Color.White, soft = SOFT, line = BUTTON, accent = Color.White, onAccent = Color(0xFF0B1A20), tint = BUTTON, dark = true)

/** The photo or the letter over all the room there is. Its last third fades out, to the right if it lies [sideways]. */
@Composable
internal fun CallPicture(look: CallLook, name: String, sideways: Boolean, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.clipToBounds().clearAndSetSemantics {}, Alignment.Center) {
    if (look.photo != null) {
        val fade = listOf(Color.Black, Color.Transparent).let { if (sideways) Brush.horizontalGradient(.7f to it[0], .98f to it[1]) else Brush.verticalGradient(.66f to it[0], .98f to it[1]) }
        val shade = Brush.verticalGradient(0f to Color.Black.copy(alpha = .35f), .14f to Color.Transparent) // the clock of the phone is read on it
        Image(look.photo, null, Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent { drawContent(); drawRect(shade); drawRect(fade, blendMode = BlendMode.DstIn) }, contentScale = ContentScale.Crop)
    } else if (look.letter != look.near) {
        val size = with(LocalDensity.current) { minOf(maxWidth, maxHeight).toSp() }
        Text(name.firstOrNull()?.takeIf(Char::isLetter)?.uppercase() ?: "?", style = Type.title.copy(fontSize = size, lineHeight = size), color = look.letter, maxLines = 1, softWrap = false)
    }
}

/** What lies behind the words, in one piece with the picture. */
internal fun Modifier.callGround(look: CallLook, sideways: Boolean) = background(if (sideways) Brush.horizontalGradient(.45f to look.near, 1f to look.deep) else Brush.verticalGradient(.45f to look.near, 1f to look.deep))

/** Lies on a photo, so that words can be read there. */
internal val VEIL = Color(0x9E081218)

private val SOFT = Color(0xFFE3ECEF)
private val BUTTON = Color.White.copy(alpha = .17f)
private val SIDE = 600.dp
private const val GRAIN = 16

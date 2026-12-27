package freewill.drawing

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import freewill.contracts.Contacts
import freewill.contracts.Person
import freewill.contracts.Shape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where photos come from, and the contacts they belong to: when those change, photos are fetched again. */
internal class PhotoSource(val contacts: Contacts?, val load: (String, Int) -> Bitmap?)

internal val LocalPhotos = compositionLocalOf { PhotoSource(null) { _, _ -> null } }

internal fun outline(shape: Shape) = when (shape) {
    Shape.CIRCLE -> RoundedCornerShape(50)
    Shape.ROUNDED -> RoundedCornerShape(30)
    Shape.SQUARE -> RoundedCornerShape(4)
    Shape.ARCH -> RoundedCornerShape(50, 50, 12, 12)
    Shape.LEAF -> RoundedCornerShape(50, 10, 50, 10)
}

/** The picture at [from], fetched off the screen's thread; null until it is there. */
@Composable
internal fun loaded(from: String, side: Int): ImageBitmap? {
    val source = LocalPhotos.current
    val picture by produceState<ImageBitmap?>(null, from, side, source) { value = if (from.isEmpty()) null else withContext(Dispatchers.IO) { source.load(from, side)?.asImageBitmap() } }
    return picture
}

/** [person]'s photo cut out in [shape], or their first letter. The name is always written beside it, so a screen reader passes over it. */
@Composable
internal fun Portrait(person: Person, size: Dp, shape: Shape) {
    Box(Modifier.size(size).clip(outline(shape))) { Face(person.photo, person.name, size) }
}

/** The photo at [from] over all the room there is, [size] at most, or the first letter of [name]. */
@Composable
internal fun Face(from: String, name: String, size: Dp) {
    val colours = LocalPalette.current
    val picture = loaded(from, with(LocalDensity.current) { size.roundToPx() })
    Box(Modifier.fillMaxSize().background(colours.tint).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(name.trim().take(1).uppercase(), style = Type.title.copy(fontSize = (size.value * .42f).sp, lineHeight = (size.value * .5f).sp), color = colours.ink)
    }
}

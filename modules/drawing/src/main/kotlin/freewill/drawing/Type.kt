package freewill.drawing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The two typefaces, both packed into the app, and how each kind of text is set. */
@OptIn(ExperimentalTextApi::class)
internal object Type {
    private fun font(file: Int, weight: Int) = Font(file, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

    private val display = FontFamily(font(R.font.bricolage_grotesque, 500), font(R.font.bricolage_grotesque, 600))
    private val words = FontFamily(font(R.font.hanken_grotesk, 400), font(R.font.hanken_grotesk, 600))

    val huge = TextStyle(fontFamily = display, fontWeight = FontWeight(600), fontSize = 44.sp, lineHeight = 47.sp, letterSpacing = (-0.02).em)
    val title = TextStyle(fontFamily = display, fontWeight = FontWeight(600), fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em)
    val letter = title.copy(fontSize = 18.sp, lineHeight = 26.sp)
    val body = TextStyle(fontFamily = words, fontSize = 17.sp, lineHeight = 25.sp)
    val strong = body.copy(fontWeight = FontWeight(600))
    val button = strong.copy(fontSize = 16.sp)
    val heading = strong.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val small = body.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val tiny = body.copy(fontSize = 13.sp, lineHeight = 18.sp)
}

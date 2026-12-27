package freewill.drawing

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import freewill.contracts.Accent
import freewill.contracts.Theme
import kotlin.math.min

/**
 * The colours of a theme: the ground, what lies on it, words, softer words, thin lines, the accent with the
 * words on it, a tint of it for quieter things, and [launcher], the orange that marks LocalAI Launcher alone.
 */
internal data class Palette(val ground: Color, val card: Color, val ink: Color, val soft: Color, val line: Color, val accent: Color, val onAccent: Color, val tint: Color, val launcher: Color, val dark: Boolean)

internal val LocalPalette = compositionLocalOf { palette(Theme.LIGHT, Accent.GREEN) }

/** For what went wrong, such as a missed call. */
internal val Palette.wrong get() = if (dark) Color(0xFFFFB3AB) else Color(0xFF8F1D1D)

/** The palette for what the person chose, on a phone that is dark now or not. */
internal fun palette(theme: Theme, accent: Accent, phoneIsDark: Boolean, context: Context): Palette = when {
    theme == Theme.PHONE -> palette(if (phoneIsDark) Theme.DARK else Theme.LIGHT, accent)
    theme != Theme.WALLPAPER -> palette(theme, accent)
    Build.VERSION.SDK_INT >= 31 -> wallpaper(phoneIsDark, context)
    else -> palette(Theme.PHONE, accent, phoneIsDark, context)
}

/** Each accent as a hue and how strong it is. */
private fun hue(accent: Accent) = when (accent) {
    Accent.GREEN -> 163f to .83f
    Accent.TEAL -> 188f to .85f
    Accent.BLUE -> 222f to .72f
    Accent.VIOLET -> 262f to .5f
    Accent.BERRY -> 322f to .5f
    Accent.RED -> 350f to .62f
    Accent.GOLD -> 43f to .88f
    Accent.SLATE -> 205f to .2f
}

/** Every colour comes from the accent's hue. The accent itself is made darker or lighter until it is easy to read. */
internal fun palette(theme: Theme, accent: Accent): Palette {
    val (hue, strength) = hue(accent)
    val quiet = min(strength, .4f)
    fun tone(light: Float, part: Float) = Color.hsl(hue, quiet * part, light)
    val dark = theme == Theme.DARK || theme == Theme.BLACK
    val base = when (theme) {
        Theme.BLACK -> Palette(Color.Black, tone(.09f, .6f), tone(.93f, .5f), tone(.74f, .4f), tone(.26f, .6f), Color.Black, Color.Black, tone(.18f, 1f), ORANGE_ON_DARK, true)
        Theme.DARK -> Palette(tone(.095f, .8f), tone(.16f, .75f), tone(.93f, .5f), tone(.74f, .4f), tone(.29f, .6f), Color.Black, tone(.095f, .8f), tone(.22f, 1f), ORANGE_ON_DARK, true)
        Theme.CONTRAST -> Palette(Color.White, Color.White, Color.Black, Color.Black, Color.Black, Color.Black, Color.White, tone(.9f, 1f), Color(0xFF7A2300), false)
        else -> Palette(tone(.885f, .6f), tone(.968f, .8f), tone(.095f, 1f), tone(.29f, .45f), tone(.76f, .45f), Color.Black, Color.White, tone(.82f, .8f), Color(0xFFB0370B), false)
    }
    val strong = if (dark) readable(hue, strength, .62f, .02f, listOf(base.ground, base.card), 7f)
    else readable(hue, strength, .32f, -.01f, listOf(base.ground, base.card, base.tint), if (theme == Theme.CONTRAST) 10f else 5f)
    return base.copy(accent = strong)
}

private fun readable(hue: Float, strength: Float, from: Float, step: Float, on: List<Color>, contrast: Float): Color =
    generateSequence(from) { it + step }.takeWhile { it in 0f..1f }.map { Color.hsl(hue, strength, it) }.first { colour -> on.all { contrast(colour, it) >= contrast } }

/** How well one colour can be read on another, from 1 to 21. */
internal fun contrast(one: Color, other: Color): Float {
    val (low, high) = listOf(one.luminance(), other.luminance()).sorted()
    return (high + .05f) / (low + .05f)
}

private val ORANGE_ON_DARK = Color(0xFFFF9468)

@RequiresApi(31)
private fun wallpaper(dark: Boolean, context: Context) = (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).let {
    Palette(it.surface, it.surfaceContainerHigh, it.onSurface, it.onSurfaceVariant, it.outlineVariant, it.primary, it.onPrimary, it.secondaryContainer, if (dark) ORANGE_ON_DARK else Color(0xFFB0370B), dark)
}

/** [palette] for Material's own parts, such as switches and sliders. */
internal fun scheme(palette: Palette): ColorScheme = (if (palette.dark) darkColorScheme() else lightColorScheme()).copy(
    primary = palette.accent, onPrimary = palette.onAccent, background = palette.ground, onBackground = palette.ink,
    surface = palette.ground, onSurface = palette.ink, surfaceVariant = palette.card, onSurfaceVariant = palette.soft,
    surfaceContainerHighest = palette.card, surfaceContainerHigh = palette.card, surfaceContainer = palette.card, surfaceContainerLow = palette.card,
    secondaryContainer = palette.tint, onSecondaryContainer = palette.ink, outline = palette.soft, outlineVariant = palette.line,
)

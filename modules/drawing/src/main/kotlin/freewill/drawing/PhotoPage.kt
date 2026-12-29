package freewill.drawing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import freewill.contracts.Event
import freewill.contracts.Framing
import freewill.contracts.Page
import freewill.contracts.Shape
import freewill.contracts.View

/** Cuts a photo out of a picture: move it with a finger, zoom with two or with the slider, turn, mirror, and choose a shape. */
@Composable
internal fun PhotoPage(view: View, drafts: Drafts, on: (Event) -> Unit) {
    val person = view.current.takeIf { Page.FORM !in view.trail }
    var shape by remember { mutableStateOf(person?.let(view.choices::shapeOf) ?: view.form?.shape ?: view.choices.shape) }
    var everyone by remember { mutableStateOf(false) }
    val picture = loaded(view.picture, 1080)
    val framing = drafts.framing.value
    val change = { new: Framing -> drafts.framing.value = if (picture == null) new else new.kept(picture.width, picture.height) }

    val bar: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            WordButton("Cancel", weight = Weight.LINE, tall = 48.dp) { on(Event.Back) }
            if (picture != null) WordButton("Save", tall = 48.dp) { on(Event.SavePicture(framing, shape, everyone)) }
        }
    }
    val editor: @Composable (Modifier) -> Unit = { modifier -> if (picture == null) NoPicture(modifier) else Editor(picture, framing, shape, modifier, change) }
    val controls: @Composable () -> Unit = {
        if (picture != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(outline(shape))) { Canvas(Modifier.fillMaxSize()) { picture(picture, framing, size.minDimension) } }
                Box(Modifier.size(46.dp).clip(outline(shape))) { Canvas(Modifier.fillMaxSize()) { picture(picture, framing, size.minDimension) } }
                Small("How it looks in your lists")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Zoom", style = Type.button, color = LocalPalette.current.ink)
                Slider(framing.zoom, { change(framing.copy(zoom = it)) }, Modifier.weight(1f).semantics { contentDescription = "Zoom" }, valueRange = 1f..Framing.MOST_ZOOM)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (picture != null) {
                Tool("Turn", Icons.turn) { change(framing.copy(turns = (framing.turns + 1) % 4)) }
                Tool("Mirror", Icons.mirror) { change(framing.copy(mirrored = !framing.mirrored, x = -framing.x)) }
            }
            Tool("Gallery", Icons.photo) { on(Event.PickPicture(false)) }
            Tool("Camera", Icons.camera) { on(Event.PickPicture(true)) }
        }
        if (view.pictured.isNotEmpty()) ChipRow { view.pictured.forEach { entry -> Chip("From ${view.contacts?.account(entry.place)?.label}", false) { on(Event.PictureOf(entry)) } } }
        val silent = person?.reaches.orEmpty().map { it.app }.distinct() - view.pictured.mapNotNull { view.contacts?.account(it.place)?.label }.toSet()
        if (silent.isNotEmpty()) Small("${together(silent)} ${if (silent.size == 1) "doesn’t" else "don’t"} give photos to other apps. A picture that you share to Gjallarhorn Phone from any app can be used here.")
        if (picture != null) {
            Shapes(shape) { shape = it }
            SwitchRow("Use this shape for everyone", on = everyone, line = false) { everyone = it }
        }
    }
    if (LocalRoom.current == Room.NARROW) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) { bar(); editor(Modifier.fillMaxWidth()); controls() }
    else Row(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Box(Modifier.weight(1f).widthIn(max = 640.dp), contentAlignment = Alignment.Center) { editor(Modifier) }
        Column(Modifier.weight(1f).widthIn(max = 480.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) { bar(); controls() }
    }
}

@Composable
private fun NoPicture(modifier: Modifier) = Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(32.dp)).background(LocalPalette.current.card), contentAlignment = Alignment.Center) { Text("Choose a picture from the gallery, or take one.", Modifier.padding(24.dp), style = Type.body, color = LocalPalette.current.soft, textAlign = TextAlign.Center) }

/** The picture behind its window. What will be cut away is darker. */
@Composable
private fun Editor(picture: ImageBitmap, framing: Framing, shape: Shape, modifier: Modifier, change: (Framing) -> Unit) {
    val now by rememberUpdatedState(framing)
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(32.dp)).background(Color(0xFF0E2219)).semantics { contentDescription = "The picture. Move it with a finger." }.pointerInput(picture) {
        detectTransformGestures { _, moved, zoomed, _ ->
            val window = size.width * WINDOW
            change(now.copy(zoom = (now.zoom * zoomed).coerceIn(1f, Framing.MOST_ZOOM), x = now.x + moved.x / window, y = now.y + moved.y / window))
        }
    }) {
        val window = size.minDimension * WINDOW
        picture(picture, framing, window)
        val hole = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addPath(Path().apply { addOutline(outline(shape).createOutline(Size(window, window), layoutDirection, this@Canvas)) }, center - Offset(window / 2, window / 2))
        }
        drawPath(hole, Color(0xFF0E2219), alpha = .62f)
        translate(center.x - window / 2, center.y - window / 2) { drawOutline(outline(shape).createOutline(Size(window, window), layoutDirection, this), Color.White, style = Stroke(2.dp.toPx())) }
    }
}

/** How much of the editor its window takes. */
private const val WINDOW = .84f

/** [picture] as it lies behind a window of [window] in the middle, in the same steps as when it is cut out for good. */
private fun DrawScope.picture(picture: ImageBitmap, framing: Framing, window: Float) {
    val scale = framing.scale(picture.width, picture.height, window)
    withTransform({
        translate(center.x + window * framing.x, center.y + window * framing.y)
        scale(if (framing.mirrored) -scale else scale, scale, Offset.Zero)
        rotate(framing.turns * 90f, Offset.Zero)
    }) { drawImage(picture, Offset(-picture.width / 2f, -picture.height / 2f)) }
}

@Composable
private fun RowScope.Tool(name: String, icon: ImageVector, onClick: () -> Unit) = Column(Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp)).background(LocalPalette.current.card).clickable(role = Role.Button, onClick = onClick).padding(4.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    Icon(icon, null, Modifier.size(22.dp), tint = LocalPalette.current.ink)
    OneLine(name, Type.heading, LocalPalette.current.ink)
}

/** The shapes that a photo can have, of which one is [chosen]. */
@Composable
internal fun Shapes(chosen: Shape, onChoose: (Shape) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    val colours = LocalPalette.current
    Shape.entries.forEach { shape ->
        Column(Modifier.weight(1f).heightIn(min = 74.dp).clip(ROUND).border(1.5.dp, if (shape == chosen) colours.accent else Color.Transparent, ROUND).selectable(shape == chosen, role = Role.RadioButton) { onChoose(shape) }.padding(vertical = 6.dp), Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Box(Modifier.size(32.dp).clip(outline(shape)).background(colours.accent))
            OneLine(shape.name.lowercase().replaceFirstChar(Char::uppercase), Type.tiny, colours.ink)
        }
    }
}

package freewill.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.util.LruCache
import androidx.core.content.FileProvider
import freewill.contracts.Framing
import freewill.contracts.Problem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Loads pictures and cuts photos out of them. */
class Photos(private val context: Context) {
    private val loaded = object : LruCache<String, Bitmap>(MOST_KILOBYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    /** The picture at [from], at least [side] wide and high if it has that much, the right way up; null when it can't be read. */
    fun load(from: String, side: Int): Bitmap? {
        val key = "$side $from"
        return loaded[key] ?: decode(from, side)?.also { loaded.put(key, it) }
    }

    /** Contacts changed, and perhaps a photo with them. */
    fun forget() = loaded.evictAll()

    private fun decode(from: String, side: Int): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(from))) { decoder, about, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val times = side.toFloat() / minOf(about.size.width, about.size.height)
            if (times < 1) decoder.setTargetSize((about.size.width * times).toInt().coerceAtLeast(1), (about.size.height * times).toInt().coerceAtLeast(1))
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** The square that shows through the window, as a JPEG. */
    fun cut(from: String, framing: Framing): ByteArray {
        val picture = decode(from, SIDE) ?: throw Problem("That picture can't be opened.")
        val square = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        Canvas(square).run {
            drawColor(android.graphics.Color.WHITE) // for pictures with see-through parts
            place(picture, framing)
        }
        return ByteArrayOutputStream().also { square.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }.toByteArray()
    }

    /** The last thing said here is the first done to the picture, as the drawing module does on the screen. */
    private fun Canvas.place(picture: Bitmap, framing: Framing) {
        val scale = framing.scale(picture.width, picture.height, SIDE.toFloat())
        translate(SIDE * (0.5f + framing.x), SIDE * (0.5f + framing.y))
        scale(if (framing.mirrored) -scale else scale, scale)
        rotate(framing.turns * 90f)
        drawBitmap(picture, -picture.width / 2f, -picture.height / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /** Keeps [picture] until the new person is saved. Gives where it is. */
    fun hold(picture: ByteArray): String = Uri.fromFile(File(folder(), "new-${System.nanoTime()}.jpg").apply { writeBytes(picture) }).toString()

    /** Keeps a picture that another app sent, made anew, as that app lets it be seen only for a moment. */
    fun bring(from: String): String {
        val picture = decode(from, 2 * SIDE) ?: throw Problem("That picture can't be opened.")
        return hold(ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }.toByteArray())
    }

    /** What was held at [where]. */
    fun held(where: String): ByteArray = File(requireNotNull(Uri.parse(where).path)).readBytes()

    /** An empty place for the camera to put its picture in. */
    fun placeForCamera(): Uri = FileProvider.getUriForFile(context, "${context.packageName}.camera", File(folder(), "camera-${System.nanoTime()}.jpg"))

    /** Deletes what the camera and unsaved people left here. */
    fun tidy() { folder().listFiles()?.forEach(File::delete) }

    private fun folder() = File(context.cacheDir, "pictures").apply { mkdirs() }

    private companion object {
        const val SIDE = 720
        const val QUALITY = 90
        const val MOST_KILOBYTES = 48 * 1024
    }
}

/** Has a name of its own, so that it can't clash with another library's. */
class CameraProvider : FileProvider()

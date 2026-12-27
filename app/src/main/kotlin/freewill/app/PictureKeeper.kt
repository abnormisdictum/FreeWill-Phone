package freewill.app

import freewill.contracts.Choices
import freewill.contracts.Entry
import freewill.contracts.Event
import freewill.contracts.Form
import freewill.contracts.Page
import freewill.contracts.Problem
import freewill.contracts.Shape
import freewill.contracts.View
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Leads someone's photo from the gallery or the camera to their card. */
class PictureKeeper(private val modules: Modules, private val view: MutableStateFlow<View>, private val screens: Screens) {

    /** Opens the page for the photo of the person on the screen, or of the new one in [form]. */
    fun start(form: Form?) {
        val person = view.value.current.takeIf { form == null }
        val pictured = if (person == null) emptyList() else modules.contacts.use { it.pictured(person.entries) }
        view.update { it.copy(form = form ?: it.form, pictured = pictured, picture = if (form == null) it.current?.photo.orEmpty() else form.photo, trail = it.trail - Page.PHOTO + Page.PHOTO) }
    }

    /** Takes the photo that [entry] has already, such as from another app. */
    fun take(entry: Entry) {
        val photo = modules.contacts.use { it.pictureOf(entry) }
        val held = modules.photos.use { it.hold(photo) }
        view.update { it.copy(picture = held) }
    }

    /** Another app sent the picture at [from]. The person says whose it is. */
    fun receive(from: String) {
        val held = modules.photos.use { it.bring(from) }
        view.update { it.copy(sent = held, trail = listOf(Page.PEOPLE, Page.PHOTO_FOR)) }
    }

    suspend fun pick(camera: Boolean) {
        val picked = screens.picture(if (camera) modules.photos.use { it.placeForCamera() } else null) ?: return
        view.update { it.copy(picture = picked.toString()) }
    }

    /** Cuts the photo out and gives it to whom it is for. Returns the choices when a shape changed them. */
    fun save(how: Event.SavePicture): Choices? {
        val now = view.value
        if (now.picture.isEmpty()) throw Problem("Choose a picture first.")
        val square = modules.photos.use { it.cut(now.picture, how.framing) }
        if (Page.FORM in now.trail) return hold(square, how)
        val person = now.current ?: throw Problem("That person is no longer in your contacts.")
        val entry = person.entries.find { now.contacts!!.own(it) } ?: throw Problem("An app added this person. Change something on the card first, then they can have a photo from you.")
        modules.contacts.use { it.picture(entry.id, square) }
        return shaped(entry.id, how.shape, how.everyone)
    }

    /** Someone new has no card yet: the photo waits with the form. */
    private fun hold(square: ByteArray, how: Event.SavePicture): Choices? {
        val photo = modules.photos.use { it.hold(square) }
        view.update { it.copy(form = it.form?.copy(photo = photo, shape = how.shape.takeUnless { how.everyone })) }
        return if (how.everyone) view.value.choices.copy(shape = how.shape) else null
    }

    /** Gives a new [entry] the photo that waited in [form]. */
    fun give(entry: Long, form: Form): Choices? {
        modules.contacts.use { it.picture(entry, modules.photos.use { photos -> photos.held(form.photo) }) }
        return form.shape?.let { shaped(entry, it, everyone = false) }
    }

    private fun shaped(entry: Long, shape: Shape, everyone: Boolean): Choices = view.value.choices.let { if (everyone) it.copy(shape = shape, shapes = it.shapes - entry) else it.copy(shapes = it.shapes + (entry to shape)) }
}

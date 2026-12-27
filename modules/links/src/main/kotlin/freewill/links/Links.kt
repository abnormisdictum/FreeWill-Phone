package freewill.links

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.telecom.TelecomManager
import freewill.contracts.Detail
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.contracts.Problem
import freewill.contracts.Reach

/** Opens other apps for what this one doesn't do itself. The person sees each of them and goes on there. */
class Links(private val context: Context) {
    /** Whether there is another app that calls, for as long as this one isn't the phone app. */
    val canCall get() = phoneApp() != null
    val canText get() = isThere(text("1"))
    val hasDavx5 get() = davx5() != null

    fun call(number: String) = open(dial(number).setPackage(phoneApp()), "There is no phone app here.")
    fun show(screen: Intent) = open(screen, "Android has no such page here.")
    fun text(person: String, number: String) = open(text(number), "There is no app for messages here, to text $person.")

    /** Opens [detail] in the app for its kind. */
    fun follow(detail: Detail) = when (detail.kind) {
        Kind.EMAIL -> open(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", detail.value, null)), "There is no app for email here.")
        Kind.ADDRESS -> open(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(detail.value)}")), "There is no app for maps here.")
        Kind.WEBSITE -> open(Intent(Intent.ACTION_VIEW, webAddress(detail.value)), "There is no browser here.")
        else -> Unit
    }

    /** Opens the chat or call in the app that added it. */
    fun into(reach: Reach) = open(Intent(Intent.ACTION_VIEW).setDataAndType(ContentUris.withAppendedId(Data.CONTENT_URI, reach.id), reach.mark), "${reach.app} isn't here any more.")

    /** Hands the card to an app that the person chooses. */
    fun share(person: Person) {
        val card = Intent(Intent.ACTION_SEND).setType("text/x-vcard").putExtra(Intent.EXTRA_STREAM, Uri.withAppendedPath(Contacts.CONTENT_VCARD_URI, person.key)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        open(Intent.createChooser(card, person.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "There is no app here to share with.")
    }

    fun openDavx5() = open(davx5() ?: throw Problem("DAVx5 isn't on this phone."), "DAVx5 isn't on this phone.")

    private fun phoneApp(): String? = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.takeIf { it != context.packageName }
    private fun davx5(): Intent? = context.packageManager.getLaunchIntentForPackage("at.bitfire.davdroid")
    private fun dial(number: String) = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
    private fun text(number: String) = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
    private fun isThere(what: Intent) = what.resolveActivity(context.packageManager) != null

    private fun open(what: Intent, otherwise: String) = try {
        context.startActivity(what.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (none: ActivityNotFoundException) {
        throw Problem(otherwise, cause = none)
    } catch (refused: SecurityException) {
        throw Problem(otherwise, cause = refused)
    }
}

/** A website as people write it, "okafor.example", made whole. Nothing but a website comes out of it. */
internal fun webAddress(written: String): Uri = Uri.parse(written.trim()).let { if (it.scheme?.lowercase() in setOf("http", "https")) it else Uri.parse("https://" + written.trim().substringAfter("://")) }

package freewill.app

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.Intents.Insert
import android.provider.CallLog.Calls
import androidx.core.content.IntentCompat
import freewill.contracts.Detail
import freewill.contracts.Form
import freewill.contracts.Kind

/** What another app asks for by opening this one. None of it changes a contact before the person taps Save. */
sealed interface Wish {
    data class Show(val where: Uri) : Wish
    data class Change(val where: Uri, val extra: Form) : Wish
    data class Add(val form: Form) : Wish
    data class AddTo(val form: Form) : Wish
    /** Puts a number on the keypad. Nobody is called before the person taps Call. */
    data class Dial(val number: String) : Wish
    data object Recent : Wish
    data class Photo(val where: Uri) : Wish

    companion object {
        fun from(intent: Intent): Wish? = when (intent.action) {
            Intent.ACTION_VIEW -> contact(intent)?.let(::Show) ?: dial(intent) ?: Recent.takeIf { intent.type == Calls.CONTENT_TYPE }
            Intent.ACTION_DIAL -> dial(intent) ?: Dial("")
            Intent.ACTION_CALL_BUTTON -> Recent
            Intent.ACTION_EDIT -> contact(intent)?.let { Change(it, form(intent)) }
            Intent.ACTION_INSERT -> Add(form(intent))
            Intent.ACTION_INSERT_OR_EDIT -> AddTo(form(intent))
            Intent.ACTION_SEND -> picture(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_ATTACH_DATA -> picture(intent.data)
            else -> null
        }

        private fun contact(intent: Intent) = intent.data?.takeIf { it.scheme == "content" && it.authority == "com.android.contacts" }

        private fun dial(intent: Intent) = intent.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart?.let { Dial(it.filter { key -> key.isDigit() || key in "+*#,;" }.take(MOST_KEYS)) }

        /** Only what another app hands over, and never a file of this app's own. */
        private fun picture(where: Uri?) = where?.takeIf { it.scheme == "content" && it.authority?.startsWith(BuildConfig.APPLICATION_ID) != true }?.let(::Photo)

        /** What the other app already knows, for the person to look at in the form. */
        private fun form(intent: Intent) = Form(
            name = text(intent, Insert.NAME),
            details = listOf(
                Detail(Kind.NUMBER, text(intent, Insert.PHONE), "Mobile"), Detail(Kind.NUMBER, text(intent, Insert.SECONDARY_PHONE), "Other"),
                Detail(Kind.EMAIL, text(intent, Insert.EMAIL), "Home"), Detail(Kind.EMAIL, text(intent, Insert.SECONDARY_EMAIL), "Other"),
                Detail(Kind.ADDRESS, text(intent, Insert.POSTAL), "Home"), Detail(Kind.COMPANY, text(intent, Insert.COMPANY)), Detail(Kind.NOTE, text(intent, Insert.NOTES)),
            ).filter { it.value.isNotBlank() },
        )

        private fun text(intent: Intent, name: String) = intent.getCharSequenceExtra(name)?.toString().orEmpty().take(MOST_LETTERS)

        private const val MOST_KEYS = 60
        private const val MOST_LETTERS = 2_000
    }
}

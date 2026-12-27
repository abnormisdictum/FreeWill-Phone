package freewill.app

import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import freewill.contracts.Detail
import freewill.contracts.Kind
import freewill.contracts.Person
import freewill.drawing.PickScreen

/** Lets the person choose whom, or which number, another app gets. That app may then read this one, and nothing else. */
class PickActivity : ComponentActivity() {
    private val app get() = application as PhoneApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.screens.open = this
        val kind = wanted()
        setContent {
            val view by app.view.collectAsState()
            PickScreen(view, kind, app::photo, app.orchestrator::on, ::give, ::finish)
        }
    }

    override fun onResume() {
        super.onResume()
        app.screens.open = this
        app.orchestrator.shown()
    }

    override fun onDestroy() {
        if (app.screens.open === this) app.screens.open = null
        super.onDestroy()
    }

    /** What the other app wants of a person: null for the whole card. */
    private fun wanted(): Kind? = when (intent.resolveType(this)) {
        Phone.CONTENT_TYPE, Phone.CONTENT_ITEM_TYPE -> Kind.NUMBER
        Email.CONTENT_TYPE, Email.CONTENT_ITEM_TYPE -> Kind.EMAIL
        StructuredPostal.CONTENT_TYPE, StructuredPostal.CONTENT_ITEM_TYPE -> Kind.ADDRESS
        else -> null
    }

    private fun give(person: Person, detail: Detail?) {
        val where: Uri? = if (detail == null) Contacts.getLookupUri(person.id, person.key) else ContentUris.withAppendedId(Data.CONTENT_URI, detail.id)
        setResult(Activity.RESULT_OK, Intent().setData(where).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        finish()
    }
}

package freewill.app

import android.content.Context
import android.content.Intent
import freewill.alerts.CallAlert
import freewill.calls.Telephone
import freewill.calls.Voicemail
import freewill.log.CallLogBook
import freewill.contacts.PhoneContacts
import freewill.contracts.Outcome
import freewill.contracts.Tool
import freewill.contracts.View
import freewill.diary.Diary
import freewill.editing.Editing
import freewill.finding.Finding
import freewill.github.GitHub
import freewill.links.Links
import freewill.mcp.Mcp
import freewill.photos.Photos
import freewill.security.Security
import freewill.settings.SettingsHandler
import freewill.tools.Telling
import freewill.tools.Toolbox
import freewill.undo.UndoStore
import freewill.updates.Installer
import freewill.updates.Releases
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Every module, each in its own [Slot]. This is the only place that knows how they are made and what each is handed. */
class Modules(context: Context, private val view: MutableStateFlow<View>, run: (Tool, Map<String, String>) -> Outcome) {
    private val slots = mutableListOf<Slot<*>>()

    val contacts = slot("Contacts") { PhoneContacts(context) }
    val finding = slot("Finding people") { Finding() }
    val editing = slot("Editing") { Editing() }
    val photos = slot("Photos") { Photos(context) }
    val settings = slot("Settings") { SettingsHandler(context) }
    val links = slot("Other apps") { Links(context) }
    val telephone = slot("Calls") { Telephone(context) }
    val voicemail = slot("Voicemail") { Voicemail(context) }
    val log = slot("Recent calls") { CallLogBook(context) }
    val alert = slot("Notifications") { CallAlert(context, Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    val undo = slot("Undo") { UndoStore(File(context.filesDir, "undo")) }
    val diary = slot("What the launcher did") { Diary(File(context.filesDir, "deeds.txt")) }
    val security = slot("Security") { Security(context) }
    val toolbox = slot("Tools") { Toolbox() }
    val telling = slot("Answers") { Telling() }
    val github = slot("GitHub") { GitHub() }
    val releases = slot("Releases") { Releases(BuildConfig.VERSION_NAME, "https://api.github.com/repos/$REPOSITORY/releases/latest", "https://github.com/$REPOSITORY/releases/download/") { version -> "FreeWill-Phone-$version.apk" } }
    val installer = slot("Installer") { Installer(context) }
    val mcp = slot("Launcher messages") { Mcp(BuildConfig.VERSION_NAME, { name -> toolbox.use { it.find(name, abilities()) } }, { toolbox.use { it.on(abilities()) } }, run) }

    fun tryAgain(name: String) = slots.first { it.name == name }.tryAgain()

    /** The choices as they are kept, and not as shown, because the launcher may ask before there is a screen. */
    fun choices() = settings.use { it.read() }

    private fun abilities() = choices().abilities

    private fun <M : Any> slot(name: String, make: () -> M) = Slot(name, { view.update { now -> now.copy(broken = slots.filter { it.broken }.map { it.name }) } }, make).also(slots::add)

    private companion object {
        /** Where new versions of this app come from. */
        const val REPOSITORY = "abnormisdictum/FreeWill-Phone"
    }
}

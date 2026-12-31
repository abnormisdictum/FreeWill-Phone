package freewill.app

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import freewill.announcing.LauncherLine
import freewill.alerts.CallAlert
import freewill.blocking.Blocking
import freewill.calls.Telephone
import freewill.calls.Voicemail
import freewill.log.CallLogBook
import freewill.logbook.Logbook
import freewill.consent.Codes
import freewill.consent.Readers
import freewill.contacts.PhoneContacts
import freewill.contracts.Asked
import freewill.contracts.Newsroom
import freewill.contracts.Problem
import freewill.contracts.Reply
import freewill.contracts.Switch
import freewill.contracts.View
import freewill.diary.Diary
import freewill.editing.Editing
import freewill.finding.Finding
import freewill.github.GitHub
import freewill.links.Links
import freewill.mcp.Mcp
import freewill.photos.Photos
import freewill.ringing.PhoneBell
import freewill.ringing.Ringing
import freewill.security.Security
import freewill.settings.SettingsHandler
import freewill.tools.Asking
import freewill.tools.CallPicking
import freewill.tools.CallTelling
import freewill.tools.Dialling
import freewill.tools.NewsTelling
import freewill.tools.Telling
import freewill.tools.Times
import freewill.tools.Toolbox
import freewill.undo.UndoStore
import freewill.updates.Installer
import freewill.updates.Releases
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Every module, each in its own [Slot]. This is the only place that knows how they are made and what each is handed. */
class Modules(context: Context, private val view: MutableStateFlow<View>, news: Newsroom, run: (Asked) -> Reply) {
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
    val ringing = slot("Ringing") { Ringing(PhoneBell(context)) { after, job -> Handler(Looper.getMainLooper()).postDelayed(job, after) } }
    val alert = slot("Notifications") { CallAlert(context, Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    val undo = slot("Undo") { UndoStore(File(context.filesDir, "undo")) }
    val diary = slot("What the launcher did") { Diary(File(context.filesDir, "deeds.txt")) }
    val security = slot("Security") { Security(context) }
    val toolbox = slot("Tools") { Toolbox() }
    val asking = slot("Questions") { Asking() }
    val codes = slot("Codes for a yes") { Codes() }
    val readers = slot("Who may read") { Readers() }
    val telling = slot("Answers") { Telling() }
    val callTelling = slot("Answers about calls") { CallTelling() }
    val callPicking = slot("Picking calls") { CallPicking() }
    val dialling = slot("Dialling") { Dialling() }
    val times = slot("Times") { Times() }
    val blocking = slot("Blocked numbers") { Blocking(context) }
    val github = slot("GitHub") { GitHub() }
    val releases = slot("Releases") { Releases(BuildConfig.VERSION_NAME, "https://api.github.com/repos/$REPOSITORY/releases/latest", "https://github.com/$REPOSITORY/releases/download/") { version -> "Gjallarhorn-Phone-$version.apk" } }
    val installer = slot("Installer") { Installer(context) }
    val newsTelling = slot("Words for the news") { NewsTelling() }
    val line = slot("Telling the launcher") { LauncherLine(context) }
    val mcp = slot("Launcher messages") { Mcp(BuildConfig.VERSION_NAME, { name -> toolbox.use { it.find(name, abilities(), choices().callDays) } }, { toolbox.use { it.on(abilities(), choices().callDays) } }, news, ::note, run) }
    val logbook: Slot<Logbook> = slot("Debug log") { Logbook(context) { choices().verbose } }

    fun tryAgain(name: String) = slots.first { it.name == name }.tryAgain()

    /** Puts [text] in the debug log. It must not hold the person's words, or anyone's name or number. */
    fun note(text: String, fault: Throwable? = null) { try { logbook.use { it.note(text, fault) } } catch (_: Problem) { } }

    /** As [note], for a small [step] that only a verbose log has. */
    fun detail(step: String) { try { logbook.use { it.detail(step) } } catch (_: Problem) { } }

    /** Notes where [problem] came from while doing [what], but not its message, which can hold a name. */
    fun note(what: String, problem: Problem) = note("$what: ${problem.code} from ${problem.stackTrace.firstOrNull()}" + problem.cause?.let { ", because of ${it.javaClass.name}" }.orEmpty())

    /** The choices as they are kept, and not as shown, because the launcher may ask before there is a screen. */
    fun choices() = settings.use { it.read() }

    /** What is switched on and can work now: calls belong to the phone app. */
    private fun abilities(): Set<Switch> = choices().switches.let { all -> if (all.none { it.ofCalls } || telephone.use { it.isPhoneApp }) all else all.filterNot { it.ofCalls }.toSet() }

    private fun <M : Any> slot(name: String, make: () -> M) = Slot(name, { view.update { now -> now.copy(broken = slots.filter { it.broken }.map { it.name }) } }, ::note, make).also(slots::add)

    private companion object {
        /** Where new versions of this app come from. */
        const val REPOSITORY = "abnormisdictum/Gjallarhorn-Phone"
    }
}

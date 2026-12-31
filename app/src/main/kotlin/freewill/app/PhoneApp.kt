package freewill.app

import android.app.Application
import android.graphics.Bitmap
import freewill.contracts.Answerer
import freewill.contracts.Act
import freewill.contracts.CallListener
import freewill.contracts.Calls
import freewill.contracts.Choices
import freewill.contracts.Problem
import freewill.contracts.View
import freewill.door.LauncherDoor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Holds what lives as long as the app does, so that turning the phone or leaving the screen loses nothing. */
class PhoneApp : Application(), Answerer, CallListener {
    val view = MutableStateFlow(View())
    val screens by lazy { Screens(this) }
    val news = NewsDesk({ modules }, { LauncherDoor.open(this, it) }) { view.value.calls }
    val modules: Modules by lazy { Modules(this, view, news) { asked -> desk.answer(asked) } }
    private val changer by lazy { Changer(modules) { numbers -> keep(modules.choices().followed(numbers)) } }
    private val desk = LauncherDesk({ modules }, LauncherPeople({ modules }) { changer }, LauncherCalls({ modules }) { view.value.calls }, LauncherNotes { modules }) { choices -> view.update { it.copy(choices = choices) } }
    val orchestrator: Orchestrator by lazy { Orchestrator(modules, changer, view, screens, news).also(Orchestrator::start) }

    override fun onCreate() {
        super.onCreate()
        try { modules.logbook.use { it.watchCrashes() } } catch (_: Problem) { }
        modules.note("Started")
    }

    private val calls by lazy { CallDesk(this, modules, view).also { orchestrator } }
    override fun onCalls(calls: Calls) = this.calls.show(calls)
    override fun onSilenced() = this.calls.silenced()
    override fun act(act: Act) = calls.act(act)

    private fun keep(choices: Choices) {
        modules.settings.use { it.write(choices) }
        view.update { it.copy(choices = choices) }
    }

    /** The picture at [from] for the screen; none when the module for photos has a fault. */
    fun photo(from: String, side: Int): Bitmap? = try {
        modules.photos.use { it.load(from, side) }
    } catch (_: Problem) {
        null
    }

    override fun answer(caller: String?, uid: Int, message: String): String? {
        if (!modules.security.use { it.isLauncher(caller, uid) }) { modules.note("Refused $caller, which isn't the launcher"); throw SecurityException("Only Alfodr Launcher may ask this.") }
        return modules.mcp.use { it.answer(message) }
    }
}

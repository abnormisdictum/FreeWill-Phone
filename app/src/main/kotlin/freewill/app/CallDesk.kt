package freewill.app

import freewill.contracts.Act
import freewill.contracts.Calls
import freewill.contracts.Notice
import freewill.contracts.Problem
import freewill.contracts.Stage
import freewill.contracts.View
import freewill.contracts.nameOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Shows the calls that Android hands over, and passes on at once what is done in them, without waiting for anything else in the app. */
class CallDesk(private val app: PhoneApp, private val modules: Modules, private val view: MutableStateFlow<View>) {
    /** Notes are written one after the other, away from the call, which mustn't wait for them. */
    private val notes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    init {
        // Who calls may only be known once the contacts were read, so the notification follows both.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { view.map { it.calls.first to it.contacts }.distinctUntilChanged().collect { alert() } }
    }

    fun show(calls: Calls) {
        val before = view.value.calls
        view.update { it.copy(calls = calls) }
        notes.launch { modules.detail("Calls: ${calls.all.joinToString { "${it.stage}" }.ifEmpty { "none" }}, sound: ${calls.route}, muted: ${calls.muted}") }
        calls.all.find { it.trouble.isNotEmpty() }?.let { call -> notes.launch { modules.note("A call didn't work: ${call.trouble}") }; view.update { it.copy(notice = Notice(call.trouble)) } }
        if (before.first == null && calls.first != null) app.orchestrator.called()
        guarded { modules.ringing.use { it.follow(calls) } }
        app.news.changed(before, calls)
        // A call that someone makes opens its screen here. When the phone rings, Android decides, by the notification.
        if (calls.all.any { it.stage == Stage.CALLING || it.stage == Stage.WHICH_SIM } && before.all.none { it.stage == Stage.CALLING || it.stage == Stage.WHICH_SIM }) guarded { app.startActivity(app.screens.call()) }
    }

    fun silenced() = guarded { modules.ringing.use { it.silenced() } }

    fun act(act: Act) = guarded { notes.launch { modules.detail("In a call: ${act.javaClass.simpleName}") }; modules.telephone.use { it.act(act) } }

    private fun alert() = guarded {
        val now = view.value
        val call = now.calls.first
        val person = call?.let { now.contacts?.who(it.number) }
        modules.alert.use { it.show(call, call?.let { nameOf(it, now.contacts) }.orEmpty(), person?.photo?.takeIf(String::isNotEmpty)?.let { app.photo(it, FACE) }) }
    }

    private fun guarded(job: () -> Unit) = try {
        job()
    } catch (problem: Problem) {
        notes.launch { modules.note("In a call", problem) }
        view.update { it.copy(notice = Notice(problem.message)) }
    } catch (fault: Exception) {
        notes.launch { modules.note("Unexpected in a call", fault) }
        Unit
    }

    private companion object {
        const val FACE = 192
    }
}

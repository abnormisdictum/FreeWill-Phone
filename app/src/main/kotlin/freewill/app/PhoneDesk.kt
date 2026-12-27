package freewill.app

import freewill.contracts.Detail
import freewill.contracts.Form
import freewill.contracts.Kind
import freewill.contracts.Page
import freewill.contracts.PhoneEvent
import freewill.contracts.Sim
import freewill.contracts.View
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Leads what the person does about calls to the modules for it. What happens in a call itself goes through [CallDesk]. */
class PhoneDesk(private val modules: Modules, private val view: MutableStateFlow<View>, private val screens: Screens, private val logChanged: () -> Unit) {
    private var watching = false

    suspend fun on(event: PhoneEvent) {
        when (event) {
            PhoneEvent.BecomePhoneApp -> { screens.becomePhoneApp(modules.telephone.use { it.question() }); look(); view.update { it.copy(refused = !it.isPhoneApp) } }
            PhoneEvent.ShowAppInfo -> modules.links.use { it.show(screens.appInfo()) }
            is PhoneEvent.Type -> type(event.typed)
            is PhoneEvent.Dial -> call(event.number, event.sim)
            is PhoneEvent.CallVoicemail -> modules.telephone.use { it.callVoicemail(event.sim) }
            is PhoneEvent.Write -> modules.links.use { it.text(event.number, event.number) }
            is PhoneEvent.KeepNumber -> view.update { it.copy(extra = Form(details = listOf(Detail(Kind.NUMBER, event.number, "Mobile"))), trail = it.trail + Page.ADD_TO) }
            is PhoneEvent.Forget -> { modules.log.use { it.forget(event.calls) }; read() }
            PhoneEvent.ForgetAll -> { modules.log.use { it.forgetAll() }; read() }
            PhoneEvent.ShowBlocked -> modules.telephone.use { it.blocked() }.let { page -> modules.links.use { it.show(page) } }
            PhoneEvent.ChangeUsualSim -> modules.telephone.use { it.simPage }.let { page -> modules.links.use { it.show(page) } }
            PhoneEvent.ShowCall -> modules.links.use { it.show(screens.call()) }
        }
    }

    /** Looks whether this is the phone app now, and what SIMs there are. */
    fun look() {
        val isIt = modules.telephone.use { it.isPhoneApp }
        val sims = if (isIt) modules.telephone.use { it.sims() } else emptyList()
        val canCall = isIt || modules.links.use { it.canCall }
        val usual = if (sims.size > 1) modules.telephone.use { it.usualSim() }?.takeIf(sims::contains) else null
        val canSet = sims.size > 1 && modules.telephone.use { it.hasSimPage }
        view.update { it.copy(isPhoneApp = isIt, canBePhoneApp = modules.telephone.use { phone -> phone.canBePhoneApp }, sims = sims, usualSim = usual, canSetSim = canSet, canCall = canCall) }
        if (isIt) modules.voicemail.use { it.watch(sims) { waiting -> view.update { now -> now.copy(voicemail = waiting) } } }
    }

    /** Reads the list of calls, if this is the phone app. */
    fun read() {
        if (!view.value.isPhoneApp) return
        val past = modules.log.use { it.read() }
        view.update { it.copy(past = past) }
        if (!watching) { modules.log.use { it.watch(logChanged) }; watching = true }
        if (view.value.page == Page.RECENT) modules.telephone.use { it.seenMissed() }
    }

    /** The person had a look at the missed calls. */
    fun seen() { if (view.value.past.any { it.unseen }) modules.log.use { it.seen() } }

    fun type(typed: String) {
        val people = view.value.contacts?.people.orEmpty()
        view.update { it.copy(dialled = modules.finding.use { finding -> finding.dialled(typed, people) }) }
    }

    /** Calls [number], here or in the app that the person uses for calls. */
    fun call(number: String, sim: Sim? = null) = if (modules.telephone.use { it.isPhoneApp }) modules.telephone.use { it.call(number, sim) } else modules.links.use { it.call(number) }
}

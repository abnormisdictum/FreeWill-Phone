@file:Suppress("DEPRECATION") // What replaces the audio state is only there from Android 14 on, and a call's own state from Android 12 on.

package freewill.calls

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Process
import android.telecom.Call.Details
import android.telecom.CallAudioState
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import freewill.contracts.Call
import freewill.contracts.Calls
import freewill.contracts.Route
import freewill.contracts.Sim
import freewill.contracts.Stage
import freewill.contracts.componentOf
import freewill.contracts.idOf
import freewill.contracts.simId
import android.telecom.Call as Known

/** The [calls] and the sound as they are now, in the app's own words. */
internal fun snapshot(context: Context, calls: List<Known>, audio: CallAudioState?): Calls {
    val telecom = context.getSystemService(TelecomManager::class.java)
    val sims = calls.filter { it.state == Known.STATE_SELECT_PHONE_ACCOUNT }.flatMap(::offered).map { simOf(it, telecom) }.distinct()
    // Those that were made one are heard and ended as one.
    val shown = calls.filter { it.parent == null }.map { told(it, telecom) }
    return Calls(shown, audio?.isMuted == true, Route.entries.find { it.mask == audio?.route } ?: Route.EAR, Route.entries.filter { it.mask and (audio?.supportedRouteMask ?: 0) != 0 }, sims)
}

private fun told(call: Known, telecom: TelecomManager): Call = call.details.let { about ->
    Call(
        id = nameOf(call),
        number = numberOf(about),
        stage = stageOf(call.state),
        name = about.callerDisplayName?.takeIf { about.callerDisplayNamePresentation == TelecomManager.PRESENTATION_ALLOWED }.orEmpty().ifEmpty { if (Build.VERSION.SDK_INT >= 30) about.contactDisplayName.orEmpty() else "" },
        sim = about.accountHandle?.let { simOf(it, telecom).name }.orEmpty(),
        since = about.connectTimeMillis,
        canHold = about.can(Details.CAPABILITY_HOLD),
        canText = about.can(Details.CAPABILITY_RESPOND_VIA_TEXT),
        canJoin = call.conferenceableCalls.isNotEmpty() || about.can(Details.CAPABILITY_MERGE_CONFERENCE),
        trouble = about.disconnectCause?.takeIf { it.code == DisconnectCause.ERROR || it.code == DisconnectCause.RESTRICTED }?.description?.toString().orEmpty(),
        missed = about.disconnectCause?.code == DisconnectCause.MISSED,
        together = about.hasProperty(Details.PROPERTY_CONFERENCE),
    )
}

/** A name for [call] that stays the same as long as it lasts. */
internal fun nameOf(call: Known) = System.identityHashCode(call).toString()

private fun numberOf(about: Details): String = if (about.handlePresentation == TelecomManager.PRESENTATION_ALLOWED) about.handle?.schemeSpecificPart.orEmpty() else ""

private fun stageOf(state: Int): Stage = when (state) {
    Known.STATE_RINGING, Known.STATE_SIMULATED_RINGING -> Stage.RINGING
    Known.STATE_SELECT_PHONE_ACCOUNT -> Stage.WHICH_SIM
    Known.STATE_NEW, Known.STATE_CONNECTING, Known.STATE_DIALING, Known.STATE_PULLING_CALL -> Stage.CALLING
    Known.STATE_HOLDING -> Stage.HELD
    Known.STATE_DISCONNECTING, Known.STATE_DISCONNECTED -> Stage.ENDED
    else -> Stage.TALKING
}

/** The SIMs among which the person has to choose for [call]. */
private fun offered(call: Known): List<PhoneAccountHandle> = (call.details.intentExtras?.getParcelableArrayList<PhoneAccountHandle>(Known.AVAILABLE_PHONE_ACCOUNTS) ?: call.details.extras?.getParcelableArrayList<PhoneAccountHandle>(Known.AVAILABLE_PHONE_ACCOUNTS)).orEmpty()

internal fun simOf(handle: PhoneAccountHandle, telecom: TelecomManager): Sim {
    val name = try { telecom.getPhoneAccount(handle)?.label?.toString() } catch (_: SecurityException) { null }
    return Sim(simId(handle.componentName.flattenToString(), handle.id), name.orEmpty().ifEmpty { "SIM" })
}

internal fun handleOf(sim: Sim) = PhoneAccountHandle(ComponentName.unflattenFromString(componentOf(sim))!!, idOf(sim), Process.myUserHandle())

internal val Route.mask get() = when (this) {
    Route.EAR -> CallAudioState.ROUTE_EARPIECE
    Route.SPEAKER -> CallAudioState.ROUTE_SPEAKER
    Route.HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
    Route.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
}

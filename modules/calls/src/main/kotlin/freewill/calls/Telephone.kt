package freewill.calls

import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.telecom.PhoneAccount
import android.telecom.TelecomManager
import freewill.contracts.Act
import freewill.contracts.Code
import freewill.contracts.Problem
import freewill.contracts.Sim

/** The phone's own calls: it starts them, and passes on what is done in them. Only the phone app may, which the person chooses in Android. */
class Telephone(private val context: Context) {
    private val telecom = context.getSystemService(TelecomManager::class.java)
    private val roles = context.getSystemService(RoleManager::class.java)

    val isPhoneApp get() = roles.isRoleHeld(RoleManager.ROLE_DIALER)
    val canBePhoneApp get() = roles.isRoleAvailable(RoleManager.ROLE_DIALER)

    /** Android's own question whether this should be the phone app. */
    fun question(): Intent = roles.createRequestRoleIntent(RoleManager.ROLE_DIALER)

    /** The SIMs, in Android's order. */
    @SuppressLint("MissingPermission") // The phone app has it, and a refusal is caught.
    fun sims(): List<Sim> = try {
        telecom.callCapablePhoneAccounts.filter { telecom.getPhoneAccount(it)?.supportsUriScheme(PhoneAccount.SCHEME_TEL) == true }.map { simOf(it, telecom) }
    } catch (_: SecurityException) {
        emptyList()
    }

    /** The SIM that the person set in Android for calls; null when Android asks every time. */
    @SuppressLint("MissingPermission")
    fun usualSim(): Sim? = try {
        telecom.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL)?.let { simOf(it, telecom) }
    } catch (_: SecurityException) {
        null
    }

    /** Android's page to change that. An app can't change it itself. */
    val simPage get() = Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)
    val hasSimPage get() = context.packageManager.resolveActivity(simPage, 0) != null

    val isInFlightMode get() = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    fun call(number: String, sim: Sim? = null, speaker: Boolean = false) = place(Uri.fromParts(PhoneAccount.SCHEME_TEL, number, null), sim, speaker)
    fun callVoicemail(sim: Sim?) = place(Uri.fromParts(PhoneAccount.SCHEME_VOICEMAIL, "", null), sim)

    @SuppressLint("MissingPermission")
    private fun place(whom: Uri, sim: Sim?, speaker: Boolean = false) = try {
        telecom.placeCall(whom, Bundle().apply { sim?.let { putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handleOf(it)) }; if (speaker) putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true) })
    } catch (refused: SecurityException) {
        throw Problem("Gjallarhorn Phone may not make calls yet.", Code.NO_ACCESS, refused)
    }

    fun act(act: Act) = Line.act(act)

    /** Takes Android's word about missed calls off the phone, once the person saw them here. */
    @SuppressLint("MissingPermission")
    fun seenMissed() { if (isPhoneApp) telecom.cancelMissedCallsNotification() }

    /** Android's own list of blocked numbers. */
    fun blocked(): Intent = telecom.createManageBlockedNumbersIntent()
}

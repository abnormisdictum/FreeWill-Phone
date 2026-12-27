package freewill.calls

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import freewill.contracts.Sim

/** Knows for which SIMs the phone company says that voicemail waits. Android tells it from version 12 on. */
class Voicemail(private val context: Context) {
    private val waiting = mutableSetOf<Sim>()
    private val watched = mutableMapOf<Sim, Any>()

    /** Calls [changed] with the SIMs that have voicemail, now and whenever that changes. */
    fun watch(sims: List<Sim>, changed: (Set<Sim>) -> Unit) {
        if (Build.VERSION.SDK_INT >= 31) (sims - watched.keys).forEach { sim -> listen(sim, changed) }
    }

    @SuppressLint("MissingPermission") // Only the phone app comes here, and it has it.
    @RequiresApi(31)
    private fun listen(sim: Sim, changed: (Set<Sim>) -> Unit) {
        val telephony = context.getSystemService(TelephonyManager::class.java).createForPhoneAccountHandle(handleOf(sim)) ?: return
        val listener = object : TelephonyCallback(), TelephonyCallback.MessageWaitingIndicatorListener {
            override fun onMessageWaitingIndicatorChanged(waits: Boolean) {
                if (waits) waiting += sim else waiting -= sim
                changed(waiting.toSet())
            }
        }
        telephony.registerTelephonyCallback(context.mainExecutor, listener)
        watched[sim] = listener
    }
}

package freewill.calls

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import freewill.contracts.CallListener
import freewill.contracts.Calls

/** Where Android hands over the calls. It tells the app about every change, and does nothing else. */
@Suppress("DEPRECATION", "OVERRIDE_DEPRECATION") // What replaces the audio state is only there from Android 14 on.
class CallService : InCallService() {
    private val ear by lazy { Ear(this) }

    private val changes = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = tell()
        override fun onDetailsChanged(call: Call, details: Call.Details) = tell()
        override fun onConferenceableCallsChanged(call: Call, others: List<Call>) = tell()
        override fun onParentChanged(call: Call, parent: Call?) = tell()
        override fun onChildrenChanged(call: Call, children: List<Call>) = tell()
    }

    override fun onCallAdded(call: Call) {
        call.registerCallback(changes)
        tell()
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(changes)
        tell()
    }

    override fun onCallAudioStateChanged(state: CallAudioState?) = tell()

    override fun onSilenceRinger() = (application as CallListener).onSilenced()

    private fun tell() {
        Line.service = this
        val now = snapshot(this, calls, callAudioState)
        ear.watch(now)
        (application as CallListener).onCalls(now)
    }

    override fun onDestroy() {
        Line.service = null
        ear.watch(Calls())
        (application as CallListener).onCalls(Calls())
        super.onDestroy()
    }
}

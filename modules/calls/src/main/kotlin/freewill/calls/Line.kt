package freewill.calls

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import freewill.contracts.Act
import freewill.contracts.Route

/** Does in the calls that Android handed over what the person wants. */
@SuppressLint("StaticFieldLeak") // The service is let go when Android ends it.
internal object Line {
    private val main = Handler(Looper.getMainLooper())

    @Volatile var service: InCallService? = null

    /** Calls change on the main thread, so what is done in them happens there too. */
    fun act(act: Act) { if (main.looper.isCurrentThread) now(act) else main.post { now(act) } }

    @Suppress("DEPRECATION") // What replaces the audio route is only there from Android 14 on.
    private fun now(act: Act) {
        val service = service ?: return
        fun call(id: String) = service.calls.find { nameOf(it) == id }
        when (act) {
            is Act.Answer -> call(act.call)?.let { if (act.loud) it.registerCallback(Loud); it.answer(VideoProfile.STATE_AUDIO_ONLY) }
            is Act.Decline -> call(act.call)?.reject(act.words != null, act.words)
            is Act.HangUp -> call(act.call)?.disconnect()
            is Act.Hold -> call(act.call)?.let { if (act.on) it.hold() else it.unhold() }
            is Act.Join -> call(act.call)?.let(::join)
            is Act.Tone -> call(act.call)?.run { playDtmfTone(act.key); main.postDelayed(::stopDtmfTone, TONE_MS) }
            is Act.With -> call(act.call)?.phoneAccountSelected(handleOf(act.sim), false)
            is Act.Mute -> service.setMuted(act.on)
            is Act.Through -> service.setAudioRoute(act.route.mask)
        }
    }

    /** Makes one call of [call] and the one that it can be joined with. */
    private fun join(call: Call) {
        val other = call.conferenceableCalls.firstOrNull()
        if (other != null) call.conference(other) else call.mergeConference()
    }

    /** Turns the speaker on once they can talk, as Android chooses where to sound only then. */
    @Suppress("DEPRECATION") // as above
    private object Loud : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_RINGING) return
            if (state == Call.STATE_ACTIVE) service?.setAudioRoute(Route.SPEAKER.mask)
            call.unregisterCallback(this)
        }
    }

    /** Long enough for the machine at the other end to hear it. */
    private const val TONE_MS = 150L
}

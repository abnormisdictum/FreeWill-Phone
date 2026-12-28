package freewill.ringing

import freewill.contracts.Calls
import freewill.contracts.Stage

/** What makes the phone ring. */
interface Bell {
    /** Whether a ringtone plays now. Android has then decided already that this call may be heard. */
    val sounds: Boolean

    /** Ends Android's own ringing for a call from [number]. */
    fun hush(number: String)

    /** Rings as Android did before. */
    fun ringOn()

    /** Ends what [ringOn] began. */
    fun stop()
}

/**
 * Pauses the ringing once for each call, and rings on by itself after a while, whatever else happens.
 * Android rings as always until then, so nothing here matters for a call that is never paused. [later] does something after so many milliseconds.
 */
class Ringing(private val bell: Bell, private val later: (Long, () -> Unit) -> Unit) {
    private enum class State { PAUSED, RINGS_ON, SILENCED }

    /** The calls that ring now. */
    private var rings = emptySet<String>()

    /** The call that was paused, as long as it rings. */
    private var call: String? = null
    private var state = State.SILENCED

    /** Android tells about every silencing, also about the one that was asked for here. */
    private var expected = false

    /** Pauses the ringing of the call [id] from [number]. False when nothing is heard that could be paused. */
    @Synchronized fun pause(id: String, number: String): Boolean {
        if (call == id) return true
        if (id !in rings || !bell.sounds) return false
        bell.hush(number)
        expected = true
        call = id
        state = State.PAUSED
        later(PAUSE_MS) { ringOn(id) }
        return true
    }

    @Synchronized private fun ringOn(id: String) {
        if (call != id || state != State.PAUSED) return
        state = State.RINGS_ON
        expected = false
        bell.ringOn()
    }

    /** The person silenced the phone, such as with a volume key. That holds until the call is over. */
    @Synchronized fun silenced() {
        if (expected) { expected = false; return }
        state = State.SILENCED
        bell.stop()
    }

    /** These are the [calls] now. Once the paused one no longer rings, nothing is left to do for it. */
    @Synchronized fun follow(calls: Calls) {
        rings = calls.all.filter { it.stage == Stage.RINGING }.map { it.id }.toSet()
        if (call == null || call in rings) return
        call = null
        expected = false
        bell.stop()
    }

    companion object {
        const val PAUSE_MS = 12_000L
    }
}

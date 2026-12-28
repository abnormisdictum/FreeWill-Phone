package freewill.ringing

import freewill.contracts.Calls
import freewill.contracts.Stage

/** What makes the phone ring. */
interface Bell {
    /** Whether a ringtone plays now. Android has then decided already that this call may be heard. */
    val sounds: Boolean

    /** Ends Android's own ringing for a call from [number]. */
    fun hush(number: String)

    /** Ends what [ringOn] began, and gets ready to do it once more for a call from [number]. */
    fun rest(number: String)

    /** Rings as Android did before. */
    fun ringOn()

    /** Ends what [ringOn] began. */
    fun stop()
}

/**
 * Pauses the ringing and rings on by itself after a while, whatever else happens. Each further pause of a call
 * starts that while again, but [MOST_MS] after the first one the call rings and can't be paused any more.
 * Android rings as always until then, so nothing here matters for a call that is never paused. [later] does something after so many milliseconds.
 */
class Ringing(private val bell: Bell, private val later: (Long, () -> Unit) -> Unit) {
    private enum class State { PAUSED, RINGS_ON, SILENCED, PAUSED_ENOUGH }

    /** The calls that ring now. */
    private var rings = emptySet<String>()

    /** The call that was paused, as long as it rings. */
    private var call: String? = null
    private var state = State.SILENCED

    /** Counts the pauses, so that only the end of the newest one matters. */
    private var turn = 0

    /** Android tells about every silencing, also about the one that was asked for here. */
    private var expected = false

    /** Pauses the ringing of the call [id] from [number]. False when nothing is heard that could be paused, or when it was paused long enough. */
    @Synchronized fun pause(id: String, number: String): Boolean {
        if (call == id) return again(id, number)
        if (id !in rings || !bell.sounds) return false
        bell.hush(number)
        expected = true
        call = id
        rest(id)
        later(MOST_MS) { enough(id) }
        return true
    }

    /** The call [id] was paused before. */
    private fun again(id: String, number: String): Boolean {
        if (state == State.SILENCED || state == State.PAUSED_ENOUGH) return false
        if (state == State.RINGS_ON) bell.rest(number)
        rest(id)
        return true
    }

    private fun rest(id: String) {
        state = State.PAUSED
        val now = ++turn
        later(PAUSE_MS) { ringOn(id, now) }
    }

    @Synchronized private fun ringOn(id: String, begun: Int) {
        if (call == id && turn == begun && state == State.PAUSED) ringOn(State.RINGS_ON)
    }

    /** The call [id] can't be paused any more from now on. */
    @Synchronized private fun enough(id: String) {
        if (call != id) return
        if (state == State.PAUSED) ringOn(State.PAUSED_ENOUGH) else if (state == State.RINGS_ON) state = State.PAUSED_ENOUGH
    }

    private fun ringOn(next: State) {
        state = next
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
        const val MOST_MS = 45_000L
    }
}

package freewill.calls

import android.content.Context
import android.os.PowerManager
import freewill.contracts.Calls
import freewill.contracts.Route
import freewill.contracts.Stage

/** Switches the screen off while the phone is at the ear, so that a cheek taps nothing. */
internal class Ear(context: Context) {
    private val lock = context.getSystemService(PowerManager::class.java).run {
        if (isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "GjallarhornPhone:ear") else null
    }

    fun watch(calls: Calls) {
        val lock = lock ?: return
        val needed = calls.route == Route.EAR && calls.all.any { it.stage == Stage.CALLING || it.stage == Stage.TALKING }
        if (needed && !lock.isHeld) lock.acquire(LONGEST_CALL_MS)
        if (!needed && lock.isHeld) lock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
    }

    private companion object {
        const val LONGEST_CALL_MS = 12 * 60 * 60 * 1000L
    }
}

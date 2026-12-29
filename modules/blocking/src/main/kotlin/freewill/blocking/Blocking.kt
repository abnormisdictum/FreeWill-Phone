package freewill.blocking

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers
import android.telephony.TelephonyManager
import freewill.contracts.Code
import freewill.contracts.Problem

/** Android's own list of blocked numbers, which holds for calls and texts alike. Only the app for calls or texts may use it. */
class Blocking(private val context: Context) {
    fun isBlocked(number: String): Boolean = guarded { BlockedNumberContract.isBlocked(context, number) }

    fun block(number: String) {
        if (isEmergency(number)) throw Problem("An emergency number can't be blocked.", Code.BAD_REQUEST)
        guarded { context.contentResolver.insert(BlockedNumbers.CONTENT_URI, ContentValues().apply { put(BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) }) }
    }

    fun unblock(number: String) { guarded { BlockedNumberContract.unblock(context, number) } }

    /** Without a phone in the device Android can't tell. */
    private fun isEmergency(number: String) = try {
        context.getSystemService(TelephonyManager::class.java).isEmergencyNumber(number)
    } catch (_: IllegalStateException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    }

    private fun <T> guarded(job: () -> T): T = try {
        job()
    } catch (refused: SecurityException) {
        throw Problem("Gjallarhorn Phone may not block numbers yet.", Code.NO_ACCESS, refused)
    }
}

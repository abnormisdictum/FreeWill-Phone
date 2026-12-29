package freewill.log

import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.CallLog.Calls
import freewill.contracts.Code
import freewill.contracts.How
import freewill.contracts.Past
import freewill.contracts.Problem
import freewill.contracts.simId

/** The phone's own list of calls. Android writes it; here it is read, and lines are taken out. */
class CallLogBook(context: Context) {
    private val store = context.contentResolver

    /** The latest [MOST] calls, the last one first. */
    fun read(): List<Past> = guarded {
        val how = Bundle().apply {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${Calls.DATE} DESC")
            putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, MOST)
        }
        store.query(Calls.CONTENT_URI, COLUMNS, how, null)?.use { row -> buildList { while (row.moveToNext()) kind(row.getInt(4))?.let { add(past(row, it)) } } }.orEmpty()
    }

    private fun past(row: Cursor, how: How): Past {
        val number = if (row.getInt(5) == Calls.PRESENTATION_ALLOWED) row.getString(1).orEmpty() else ""
        return Past(row.getLong(0), number, row.getLong(2), row.getLong(3), how, how == How.MISSED && row.getInt(6) == 1, simId(row.getString(7).orEmpty(), row.getString(8).orEmpty()))
    }

    /** Null for what isn't a call here, such as voicemail. */
    private fun kind(type: Int): How? = when (type) {
        Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE -> How.CAME
        Calls.OUTGOING_TYPE -> How.WENT
        Calls.MISSED_TYPE -> How.MISSED
        Calls.REJECTED_TYPE, Calls.BLOCKED_TYPE -> How.DECLINED
        else -> null
    }

    /** The person saw the missed calls. */
    fun seen() = guarded {
        store.update(Calls.CONTENT_URI, ContentValues().apply { put(Calls.NEW, 0); put(Calls.IS_READ, 1) }, "${Calls.NEW}=1 AND ${Calls.TYPE}=${Calls.MISSED_TYPE}", null)
        Unit
    }

    fun forget(calls: List<Past>) = guarded {
        store.delete(Calls.CONTENT_URI, "${Calls._ID} IN (${calls.joinToString { "${it.id}" }})", null)
        Unit
    }

    fun forgetAll() = guarded {
        store.delete(Calls.CONTENT_URI, null, null)
        Unit
    }

    /** Calls [changed] whenever a call was added or taken out. */
    fun watch(changed: () -> Unit) = guarded {
        store.registerContentObserver(CallLog.CONTENT_URI, true, object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = changed()
        })
    }

    private fun <T> guarded(job: () -> T): T = try {
        job()
    } catch (refused: SecurityException) {
        throw Problem("Gjallarhorn Phone may not see your calls yet.", Code.NO_ACCESS, refused)
    }

    private companion object {
        const val MOST = 500
        val COLUMNS = arrayOf(Calls._ID, Calls.NUMBER, Calls.DATE, Calls.DURATION, Calls.TYPE, Calls.NUMBER_PRESENTATION, Calls.NEW, Calls.PHONE_ACCOUNT_COMPONENT_NAME, Calls.PHONE_ACCOUNT_ID)
    }
}

package freewill.announcing

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import freewill.contracts.Listening
import freewill.contracts.News

/** Remembers that the launcher listens, also after a restart, and hands messages in at its door. */
class LauncherLine(private val context: Context) {
    private val store: SharedPreferences = context.getSharedPreferences("listening", Context.MODE_PRIVATE)

    var listening: Listening?
        get() = store.getString("id", null)?.let { id -> Listening(id, store.getStringSet("of", null).orEmpty().mapNotNull { name -> News.entries.find { it.name == name } }.toSet(), store.getBoolean("ofChoice", false), store.getBoolean("ofTools", false)) }
        set(value) = store.edit().run {
            clear()
            if (value != null) putString("id", value.id).putStringSet("of", value.of.map { it.name }.toSet()).putBoolean("ofChoice", value.ofChoice).putBoolean("ofTools", value.ofTools)
            apply()
        }

    /** What the launcher could have here when that was last looked at, also before a restart. */
    private val offers: SharedPreferences = context.getSharedPreferences("offers", Context.MODE_PRIVATE)

    /** Whether the [offer] of a [kind] is another one than the last time. The first one of all is nothing new. */
    @Synchronized fun isOther(kind: String, offer: String): Boolean {
        val before = offers.getString(kind, null)
        if (before != offer) offers.edit().putString(kind, offer).apply()
        return before != null && before != offer
    }

    /** The launcher takes the [message] and answers nothing. Whether that door is really the launcher's was checked before. */
    fun send(message: String) { context.contentResolver.call(Uri.parse("content://$DOOR"), "mcp", null, Bundle().apply { putString("message", message) }) }

    companion object {
        const val DOOR = "app.locallauncher.events"
    }
}

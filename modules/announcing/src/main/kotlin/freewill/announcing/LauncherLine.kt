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
        get() = store.getString("id", null)?.let { id -> Listening(id, store.getStringSet("of", null).orEmpty().mapNotNull { name -> News.entries.find { it.name == name } }.toSet(), store.getBoolean("ofChoice", false)) }
        set(value) = store.edit().run {
            clear()
            if (value != null) putString("id", value.id).putStringSet("of", value.of.map { it.name }.toSet()).putBoolean("ofChoice", value.ofChoice)
            apply()
        }

    /** The launcher takes the [message] and answers nothing. Whether that door is really the launcher's was checked before. */
    fun send(message: String) { context.contentResolver.call(Uri.parse("content://$DOOR"), "mcp", null, Bundle().apply { putString("message", message) }) }

    companion object {
        const val DOOR = "app.locallauncher.events"
    }
}

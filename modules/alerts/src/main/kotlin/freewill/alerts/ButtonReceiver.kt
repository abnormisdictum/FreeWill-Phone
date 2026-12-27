package freewill.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import freewill.contracts.Act
import freewill.contracts.CallListener

/** Passes on what is tapped on the notification. Only Android, for this app, can reach it. */
class ButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val call = intent.getStringExtra(CALL) ?: return
        (context.applicationContext as CallListener).act(if (intent.action == DECLINE) Act.Decline(call) else Act.HangUp(call))
    }

    internal companion object {
        const val DECLINE = "decline"
        const val HANG_UP = "hang up"
        const val CALL = "call"
    }
}

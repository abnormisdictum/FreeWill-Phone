package freewill.app

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import freewill.alerts.CallAlert
import freewill.contracts.Act
import freewill.contracts.Event
import freewill.drawing.CallScreen

/** The screen of a call. It is there as long as there is one, and shows nothing else, as it can lie over a locked screen. */
class CallActivity : ComponentActivity() {
    private val app get() = application as PhoneApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val view by app.view.collectAsState()
            LaunchedEffect(view.calls.all.isEmpty()) { if (view.calls.all.isEmpty()) finishAndRemoveTask() }
            CallScreen(view, app::photo, app::act, ::leaveFor, ::addCall)
        }
        if (savedInstanceState == null) receive(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    /** The notification's button to answer leads here. */
    private fun receive(intent: Intent) { intent.getStringExtra(CallAlert.ANSWER)?.let { app.act(Act.Answer(it)) } }

    /** What needs the rest of the phone also needs it unlocked. */
    private fun leaveFor(event: Event) {
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
        app.orchestrator.on(event)
    }

    private fun addCall() {
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
        startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

package freewill.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import freewill.contracts.Event
import freewill.drawing.FreeWillScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The one screen. It draws what there is to see and passes on what the person does. */
class MainActivity : ComponentActivity() {
    private val app get() = application as PhoneApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.screens.open = this
        setContent {
            val view by app.view.collectAsState()
            BackHandler(view.trail.size > 1) { app.orchestrator.on(Event.Back) }
            FreeWillScreen(view, app::photo, app.orchestrator::on)
        }
        // As long as this is in front, it is time to look every now and then.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { app.orchestrator.lookForUpdate(); delay(60_000) } } }
        if (savedInstanceState == null) receive(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    override fun onResume() {
        super.onResume()
        app.screens.open = this
        app.orchestrator.shown()
    }

    override fun onDestroy() {
        if (app.screens.open === this) app.screens.open = null
        super.onDestroy()
    }

    private fun receive(intent: Intent) { Wish.from(intent)?.let(app.orchestrator::receive) }
}

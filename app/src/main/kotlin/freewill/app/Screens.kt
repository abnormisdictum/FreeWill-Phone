package freewill.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** What only an open screen can ask Android for. */
class Screens(private val context: Context) {
    /** The screen that is open now, if any. */
    @Volatile var open: ComponentActivity? = null

    val mayUseContacts get() = NEEDED.all { context.checkSelfPermission(it) == PERMISSION_GRANTED }

    /** Asks for the contacts. When Android doesn't ask any more, it shows its own page with the switch. */
    suspend fun allowContacts() {
        ask(RequestMultiplePermissions(), NEEDED) ?: return
        val screen = open ?: return
        if (!mayUseContacts && NEEDED.none(screen::shouldShowRequestPermissionRationale)) screen.startActivity(appInfo())
    }

    /** Android's own page about this app. */
    fun appInfo() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    /** The screen of the call that is going on. */
    fun call() = Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Has Android ask whether this should be the phone app, and then for what goes with it. */
    suspend fun becomePhoneApp(question: Intent) {
        ask(StartActivityForResult(), question)
        if (Build.VERSION.SDK_INT >= 33) ask(RequestMultiplePermissions(), arrayOf(Manifest.permission.POST_NOTIFICATIONS))
    }

    /** The picture that the person picks, or takes with the camera into [place]; null when they don't. */
    suspend fun picture(place: Uri?): Uri? =
        if (place == null) ask(PickVisualMedia(), PickVisualMediaRequest(PickVisualMedia.ImageOnly)) else if (ask(TakePicture(), place) == true) place else null

    /** Opens one of Android's own questions and waits until it is closed. Without a screen there is nobody to ask. */
    private suspend fun <I, O> ask(contract: ActivityResultContract<I, O>, input: I): O? = withContext(Dispatchers.Main) {
        val registry = open?.activityResultRegistry ?: return@withContext null
        suspendCancellableCoroutine<O?> { waiting ->
            var close = {}
            val question = registry.register(UUID.randomUUID().toString(), contract) { answer -> close(); waiting.resume(answer) { _, _, _ -> } }
            close = question::unregister
            waiting.invokeOnCancellation { question.unregister() }
            question.launch(input)
        }
    }

    private companion object {
        val NEEDED = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
    }
}

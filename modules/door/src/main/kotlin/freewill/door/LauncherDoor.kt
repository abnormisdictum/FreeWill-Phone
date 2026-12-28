package freewill.door

import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import freewill.contracts.Answerer

/**
 * The only way in for LocalAI Launcher. It hands each message to the main app, with who sent it, and gives
 * back the answer. It keeps nothing, and answers no other question.
 */
class LauncherDoor : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val message = extras?.getString(MESSAGE)
        if (method != METHOD || message == null) throw SecurityException("This door is only for LocalAI Launcher.")
        val (caller, uid) = callingPackage to Binder.getCallingUid()
        // From here on it is this app that reads the contacts, with its own permission.
        val before = Binder.clearCallingIdentity()
        val answer = try {
            (context?.applicationContext as Answerer).answer(caller, uid, message)
        } finally {
            Binder.restoreCallingIdentity(before)
        }
        return Bundle().apply { if (answer != null) putString(MESSAGE, answer) }
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?) = null
    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0

    companion object {
        private const val METHOD = "mcp"
        private const val MESSAGE = "message"

        /** Opens the door, or shuts it so that Android offers it to no app at all. */
        fun open(context: Context, open: Boolean) = context.packageManager.setComponentEnabledSetting(
            ComponentName(context, LauncherDoor::class.java),
            if (open) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

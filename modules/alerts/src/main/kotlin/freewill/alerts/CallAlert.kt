package freewill.alerts

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat
import freewill.contracts.Call
import freewill.contracts.Stage

/** Android's notification about the call that there is now. Tapping it opens [screen]; when the phone rings unused, Android opens that itself. */
class CallAlert(private val context: Context, private val screen: Intent) {
    private val manager = context.getSystemService(NotificationManager::class.java).apply {
        // Android itself rings and vibrates, so these make no sound of their own.
        createNotificationChannel(NotificationChannel(RINGING, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(false) })
        createNotificationChannel(NotificationChannel(TALKING, "Calls going on", NotificationManager.IMPORTANCE_LOW))
    }

    /** Shows [call] with [name], or takes the notification away when there is none. */
    fun show(call: Call?, name: String, photo: Bitmap?) {
        if (call == null || call.stage == Stage.ENDED) return manager.cancel(ID)
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED) return
        NotificationManagerCompat.from(context).notify(ID, notification(call, Person.Builder().setName(name).setImportant(true).setIcon(photo?.let(IconCompat::createWithBitmap)).build()))
    }

    private fun notification(call: Call, person: Person) = NotificationCompat.Builder(context, if (call.stage == Stage.RINGING) RINGING else TALKING).run {
        val open = PendingIntent.getActivity(context, 0, screen, PendingIntent.FLAG_IMMUTABLE)
        setSmallIcon(R.drawable.call)
        setContentIntent(open)
        setFullScreenIntent(open, true) // Android only opens it for the channel that rings.
        setCategory(NotificationCompat.CATEGORY_CALL)
        setOngoing(true)
        setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        setContentText(if (call.stage == Stage.RINGING) "Calls you" else if (call.stage == Stage.TALKING) "In a call" else if (call.stage == Stage.HELD) "On hold" else "Calling")
        if (call.stage == Stage.TALKING && call.since > 0) setWhen(call.since).setUsesChronometer(true).setShowWhen(true)
        setStyle(
            if (call.stage == Stage.RINGING) NotificationCompat.CallStyle.forIncomingCall(person, button(call, ButtonReceiver.DECLINE), answer(call))
            else NotificationCompat.CallStyle.forOngoingCall(person, button(call, ButtonReceiver.HANG_UP)),
        )
        build()
    }

    /** Answering opens the screen, which then answers. */
    private fun answer(call: Call) = PendingIntent.getActivity(context, 1, Intent(screen).putExtra(ANSWER, call.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun button(call: Call, what: String) = PendingIntent.getBroadcast(context, 2, Intent(context, ButtonReceiver::class.java).setAction(what).putExtra(ButtonReceiver.CALL, call.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    companion object {
        /** Under this name the screen gets the call that it should answer. */
        const val ANSWER = "answer"
        private const val RINGING = "ringing"
        private const val TALKING = "talking"
        private const val ID = 1
    }
}

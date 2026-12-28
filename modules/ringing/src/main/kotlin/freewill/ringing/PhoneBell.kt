package freewill.ringing

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.ContactsContract.PhoneLookup
import android.provider.Settings
import android.telecom.TelecomManager

/** The ringing of this phone. All that sounds here counts as a ringtone, so its volume and silent mode hold for it. */
class PhoneBell(private val context: Context) : Bell {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val telecom = context.getSystemService(TelecomManager::class.java)

    @Suppress("DEPRECATION") // What replaces it is only there from Android 12 on.
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val asRingtone = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private var tone: Ringtone? = null

    override val sounds get() = audio.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_NOTIFICATION_RINGTONE }

    /** The ringtone is made ready first: if that fails, Android just rings on. */
    @SuppressLint("MissingPermission") // The phone app may do this without one.
    override fun hush(number: String) {
        tone = readyTone(number)
        telecom.silenceRinger()
    }

    /** A ringtone that was stopped can't be counted on to play again, so a new one is made ready, before the old one stops. */
    override fun rest(number: String) {
        val next = readyTone(number)
        stop()
        tone = next
    }

    private fun readyTone(number: String) = checkNotNull(toneFor(number)) { "There is no ringtone." }.apply { audioAttributes = asRingtone; isLooping = true }

    override fun ringOn() {
        tone?.play()
        if (mayVibrate()) vibrate()
    }

    override fun stop() {
        tone?.stop()
        tone = null
        vibrator.cancel()
    }

    /** The ringtone of whoever has [number], or else the usual one. */
    private fun toneFor(number: String): Ringtone? = ownTone(number)?.let { RingtoneManager.getRingtone(context, it) } ?: RingtoneManager.getRingtone(context, Settings.System.DEFAULT_RINGTONE_URI)

    private fun ownTone(number: String): Uri? {
        if (number.isEmpty()) return null
        return try {
            context.contentResolver.query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), arrayOf(PhoneLookup.CUSTOM_RINGTONE), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }?.takeIf(String::isNotEmpty)?.let(Uri::parse)
        } catch (_: SecurityException) {
            null
        }
    }

    /** From Android 13 on, Android itself leaves out the vibration of a ringtone when it is switched off. */
    @Suppress("DEPRECATION") // as above
    private fun mayVibrate() = Build.VERSION.SDK_INT >= 33 || Settings.System.getInt(context.contentResolver, Settings.System.VIBRATE_WHEN_RINGING, 0) == 1

    @Suppress("DEPRECATION") // as above
    private fun vibrate() {
        val pattern = VibrationEffect.createWaveform(longArrayOf(0, 1000, 1000), 0)
        if (Build.VERSION.SDK_INT >= 33) vibrator.vibrate(pattern, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_RINGTONE)) else vibrator.vibrate(pattern, asRingtone)
    }
}

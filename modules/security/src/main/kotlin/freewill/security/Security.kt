package freewill.security

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import freewill.contracts.Choices
import freewill.contracts.Contacts
import freewill.contracts.Person

/** Decides who may ask this app for something, and what they may see. */
class Security(private val context: Context) {

    /** Whether the app that calls itself [caller] and runs as [uid] is LocalAI Launcher, signed with its one key. */
    fun isLauncher(caller: String?, uid: Int): Boolean = caller == LAUNCHER && context.packageManager.getPackagesForUid(uid)?.contains(LAUNCHER) == true && context.packageManager.hasSigningCertificate(uid, KEY, PackageManager.CERT_INPUT_SHA256)

    /** Whether the [door] of another app, by its authority, belongs to LocalAI Launcher, signed with its one key. */
    fun isLaunchers(door: String): Boolean = context.packageManager.resolveContentProvider(door, 0)?.packageName == LAUNCHER && context.packageManager.hasSigningCertificate(LAUNCHER, KEY, PackageManager.CERT_INPUT_SHA256)

    val isLocked: Boolean get() = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    companion object {
        const val LAUNCHER = "app.locallauncher"

        /** The fingerprint of the launcher's certificate. */
        private val KEY = "91296253c8e1e4d199cb0b6599f374c5808684ca105f7a962e457dcb05bc2057".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        /**
         * The people as the launcher may see them: only from the accounts that are open to it, without the
         * details that other accounts have, and without those whom the person keeps from it.
         */
        fun forLauncher(contacts: Contacts, choices: Choices): Contacts = contacts.copy(people = contacts.people.filterNot(choices::isSecret).mapNotNull { partly(it, contacts, choices) })

        private fun partly(person: Person, contacts: Contacts, choices: Choices): Person? {
            val open = person.entries.filter { it.place in choices.launcherIn && contacts.account(it.place)?.own == true }
            val numbers = open.map { it.id }.toSet()
            if (open.isEmpty()) return null
            // The card's name may come from an account that is closed to the launcher.
            val name = if (open.size == person.entries.size) person.name else open.firstOrNull { it.name.isNotBlank() }?.name ?: "No name"
            return person.copy(name = name, listed = name, photo = "", entries = open, reaches = emptyList(), details = person.details.map { it.copy(entries = it.entries.filter(numbers::contains)) }.filter { it.entries.isNotEmpty() })
        }
    }
}

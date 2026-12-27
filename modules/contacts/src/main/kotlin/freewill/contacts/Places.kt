package freewill.contacts

import android.accounts.AccountManager
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import freewill.contracts.Account
import freewill.contracts.Origin
import freewill.contracts.Place

/** Says what the places are in which the phone keeps contacts. */
internal class Places(private val context: Context) {
    /** The name of the app behind each type of account. */
    private val apps: Map<String, String> = AccountManager.get(context).authenticatorTypes.associate { it.type to nameOf(it.packageName, it.labelId) }

    /** The types of account whose contacts only their app may change. */
    private val readOnly: Set<String> = ContentResolver.getSyncAdapterTypes().filter { it.authority == ContactsContract.AUTHORITY && !it.supportsUploading() }.map { it.accountType }.toSet() + MESSENGERS.map { it.type }

    fun describe(place: Place): Account = when {
        place.type in readOnly -> appName(place).let { Account(place, it, it, Origin.APP) }
        place.type in apps -> Account(place, shortName(place.name), appName(place), Origin.SYNCED)
        // Some makers give the phone's own contacts a type, but there is no app behind it.
        else -> Account(place, ON_THIS_PHONE, "Not synced", Origin.PHONE)
    }

    private fun appName(place: Place) = MESSENGERS.find { it.type == place.type }?.name ?: apps[place.type] ?: place.name

    /** "DAVx5" from "DAVx5 Address book", which is what it calls the type of account that has contacts. */
    private fun nameOf(app: String, label: Int): String = try {
        context.packageManager.getResourcesForApplication(app).getString(label).replace(Regex(" address ?books?$", RegexOption.IGNORE_CASE), "")
    } catch (_: PackageManager.NameNotFoundException) {
        app
    } catch (_: android.content.res.Resources.NotFoundException) {
        app
    }
}

internal const val ON_THIS_PHONE = "On this phone"

/** "Family" from "Family (sam@home.example) #3", as DAVx5 names an address book. */
internal fun shortName(name: String) = name.replace(Regex("""\s*\(.*\)(\s*#\w+)?$"""), "").ifBlank { name }

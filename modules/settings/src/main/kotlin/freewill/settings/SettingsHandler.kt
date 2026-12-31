package freewill.settings

import android.content.Context
import android.content.SharedPreferences
import freewill.contracts.Ability
import freewill.contracts.Choices
import freewill.contracts.News
import freewill.contracts.Place
import freewill.contracts.Shape

/** Keeps the person's choices on the phone. */
class SettingsHandler(context: Context) {
    private val store: SharedPreferences = context.getSharedPreferences("choices", Context.MODE_PRIVATE)

    fun read(): Choices = Choices(
        theme = one("theme", Choices().theme),
        accent = one("accent", Choices().accent),
        grid = store.getBoolean("grid", false),
        byLast = store.getBoolean("byLast", false),
        photos = store.getBoolean("photos", true),
        shape = one("shape", Choices().shape),
        shapes = lines("shapes").mapNotNull(::shapeOfOne).toMap(),
        sources = store.getBoolean("sources", true),
        hidden = lines("hidden").map(::place).toSet(),
        onlyInApps = store.getBoolean("onlyInApps", false),
        newIn = store.getString("newIn", null)?.let(::place),
        forLauncher = store.getBoolean("forLauncher", true),
        askToRead = one("askToRead", Choices().askToRead),
        abilities = lines("abilities").mapNotNull { name -> Ability.entries.find { it.name == name } }.toSet(),
        news = lines("news").mapNotNull { name -> News.entries.find { it.name == name } }.toSet(),
        callDays = store.getInt("callDays", Choices().callDays),
        launcherIn = lines("launcherIn").map(::place).toSet(),
        secret = lines("secret").mapNotNull(String::toLongOrNull).toSet(),
        order = store.getString("order", null).orEmpty().split(' ').mapNotNull(String::toLongOrNull),
        away = lines("away").mapNotNull(String::toLongOrNull).toSet(),
        lookEvery = store.getInt("lookEvery", 0),
        nextLook = store.getLong("nextLook", 0),
        verbose = store.getBoolean("verbose", false),
    )

    fun write(choices: Choices) = store.edit().run {
        putString("theme", choices.theme.name)
        putString("accent", choices.accent.name)
        putBoolean("grid", choices.grid)
        putBoolean("byLast", choices.byLast)
        putBoolean("photos", choices.photos)
        putString("shape", choices.shape.name)
        putStringSet("shapes", choices.shapes.map { (entry, shape) -> "$entry $shape" }.toSet())
        putBoolean("sources", choices.sources)
        putStringSet("hidden", choices.hidden.map(::text).toSet())
        putBoolean("onlyInApps", choices.onlyInApps)
        putString("newIn", choices.newIn?.let(::text))
        putBoolean("forLauncher", choices.forLauncher)
        putString("askToRead", choices.askToRead.name)
        putStringSet("abilities", choices.abilities.map { it.name }.toSet())
        putStringSet("news", choices.news.map { it.name }.toSet())
        putInt("callDays", choices.callDays)
        putStringSet("launcherIn", choices.launcherIn.map(::text).toSet())
        putStringSet("secret", choices.secret.map(Long::toString).toSet())
        putString("order", choices.order.joinToString(" "))
        putStringSet("away", choices.away.map(Long::toString).toSet())
        putInt("lookEvery", choices.lookEvery)
        putLong("nextLook", choices.nextLook)
        putBoolean("verbose", choices.verbose)
        apply()
    }

    private fun lines(name: String): Set<String> = store.getStringSet(name, null).orEmpty()

    private inline fun <reified T : Enum<T>> one(name: String, usual: T): T = enumValues<T>().find { it.name == store.getString(name, null) } ?: usual

    private fun shapeOfOne(line: String): Pair<Long, Shape>? = Shape.entries.find { it.name == line.substringAfter(' ') }?.let { shape -> line.substringBefore(' ').toLongOrNull()?.to(shape) }

    /** A place as one text: its three parts, with a sign between them that is in no name. */
    private fun text(place: Place) = listOf(place.type, place.name, place.set).joinToString(BETWEEN)
    private fun place(text: String) = text.split(BETWEEN).let { Place(it[0], it.getOrElse(1) { "" }, it.getOrElse(2) { "" }) }

    private companion object {
        const val BETWEEN = "\u001f"
    }
}

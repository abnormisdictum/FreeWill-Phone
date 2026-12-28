package freewill.app

import freewill.contracts.Choices
import freewill.contracts.Problem
import freewill.contracts.Update
import freewill.contracts.View
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Keeps this app new: the GitHub module asks and downloads, the releases module reads the answer, the installer hands the file to Android. [choose] keeps the person's choices. */
class UpdateKeeper(private val modules: Modules, private val view: MutableStateFlow<View>, private val choose: (Choices) -> Unit) {

    /** Looks when it is time to, as often as the person chose. Without a connection it is tried again within the hour, and nothing is said. */
    suspend fun lookWhenDue() {
        val choices = modules.choices()
        val wait = choices.lookEvery * MINUTE_MS
        if (wait == 0L || view.value.update != null || choices.nextLook - System.currentTimeMillis() in 1..maxOf(wait, DAY_MS)) return
        rest(minOf(wait, HOUR_MS))
        try { if (!look()) rest(wait) } catch (problem: Problem) { modules.note("Looking for a new version", problem) }
    }

    /** Asks GitHub for a newer version, and shows it if there is one. */
    suspend fun look(): Boolean {
        val file = modules.installer.use { it.fileFor("newest.json") }
        val link = modules.releases.use { it.link }
        modules.github.use { it.fetch(link, file) }
        val release = modules.releases.use { it.newer(file.readText()) }
        if (release != null) show(Update(release))
        return release != null
    }

    /** Downloads the version that is shown and installs it. What goes wrong is shown in the same place. */
    suspend fun install() {
        val release = view.value.update?.release ?: return
        show(Update(release, percent = 0))
        try {
            val apk = modules.installer.use { it.fileFor("${release.version}.apk") }
            modules.github.use { it.fetch(release.link, apk) { bytes -> show(Update(release, percent = (100 * bytes / release.bytes).toInt().coerceAtMost(100))) } }
            modules.installer.use { it.install(apk, release) }
        } catch (problem: Problem) {
            modules.note("Installing ${release.version}", problem)
            show(Update(release, problem = problem.message))
        }
    }

    /** Takes the question off the screen. It comes back in a day. */
    fun later() {
        view.update { it.copy(update = null) }
        rest(DAY_MS)
    }

    private fun show(update: Update) = view.update { it.copy(update = update) }

    private fun rest(time: Long) = choose(modules.choices().copy(nextLook = System.currentTimeMillis() + time))

    private companion object {
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
        const val DAY_MS = 24 * HOUR_MS
    }
}

package freewill.drawing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import freewill.contracts.Ability
import freewill.contracts.AskToRead
import freewill.contracts.Event
import freewill.contracts.News
import freewill.contracts.Page
import freewill.contracts.Theme
import freewill.contracts.Undo
import freewill.contracts.View
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What Alfodr Launcher may do here. Everything is off until it is switched on. */
@Composable
internal fun LauncherPage(view: View, on: (Event) -> Unit) {
    val choices = view.choices
    val ability = @Composable { which: Ability, title: String, about: String, yes: Boolean ->
        SwitchRow(title, about, which in choices.abilities, forLauncher = true, note = if (yes) "After your yes" else "") { on(Event.Choose(choices.copy(abilities = if (it) choices.abilities + which else choices.abilities - which))) }
    }
    val tell = @Composable { news: News, title: String, about: String ->
        SwitchRow(title, about, news in choices.news, forLauncher = true) { on(Event.Choose(choices.copy(news = if (it) choices.news + news else choices.news - news))) }
    }
    SubPage("What the launcher may do", "Back", { on(Event.Back) }, {
        Small("What is off here is never named to your agent, so it can’t ask for it. What it may read goes to the AI that you chose in the launcher.")
        SwitchRow("Let AI use this app", "One switch for everything here", choices.forLauncher, forLauncher = true) { on(Event.Choose(choices.copy(forLauncher = it))) }
        if (!choices.forLauncher) {
            Text("The launcher can’t do, see or hear anything here. Your choices are kept for when you switch it on again.", style = Type.strong, color = LocalPalette.current.launcher)
            return@SubPage
        }
        if (view.canBePhoneApp && !view.isPhoneApp) Small("What has to do with calls works once Gjallarhorn Phone is your phone app.")
        if (view.canBePhoneApp) Part("Tell the launcher at once") {
            tell(News.RINGING, "Someone calls", "The name, so that it can ask you what to do")
            tell(News.MISSED, "I missed a call", "The name and the time")
            Small("If the first is off, the launcher never learns that someone calls.")
        }
        if (view.canBePhoneApp) Part("Calls") {
            ability(Ability.MISSED, "See missed calls", "Who, when and on which SIM card", false)
            ability(Ability.HISTORY, "See call history", "Every call, as far back as you choose below", false)
            ability(Ability.SIMS, "See SIM cards", "Their names, so that it calls from the right one", false)
            ability(Ability.CALL, "Make calls", "Call a person or number, or your voicemail", true)
            ability(Ability.ANSWER, "Answer calls", "Pick up when you say so", true)
            ability(Ability.HANG_UP, "Hang up and decline", "Also with a text such as “Can’t talk now”", true)
            ability(Ability.BLOCK, "Block numbers", "Block and unblock", true)
            DropDown("How far back it may look", DAYS[choices.callDays] ?: "Last ${choices.callDays} days", DAYS.values.toList()) { on(Event.Choose(choices.copy(callDays = DAYS.keys.elementAt(it)))) }
        }
        Part("People") {
            ability(Ability.FIND, "Find people", "Names, relations, numbers and email", false)
            ability(Ability.ADDRESSES, "See addresses and birthdays", "For directions and reminders", false)
            ability(Ability.NOTES, "See notes", "What you wrote about someone", false)
            ability(Ability.CHANGE, "Add and change people", "Says what was there before", true)
            ability(Ability.JOIN, "Join and delete people", "You can undo it for 30 days", true)
        }
        Part("Before it reads") {
            DropDown("Ask me before the assistant reads", ASKING.getValue(choices.askToRead), ASKING.values.toList()) { on(Event.Choose(choices.copy(askToRead = ASKING.keys.elementAt(it)))) }
            Small("Before it changes something, calls or sends, you are always asked.")
        }
        Part("Theme") { ability(Ability.THEME, "Change the theme", "So that all your apps can match the launcher", false) }
    }, {
        Part("Accounts it may look in") {
            view.contacts?.accounts.orEmpty().filter { it.own }.forEach { account -> SwitchRow(account.label, account.by, account.place in choices.launcherIn, forLauncher = true) { on(Event.Choose(choices.copy(launcherIn = if (it) choices.launcherIn + account.place else choices.launcherIn - account.place))) } }
        }
        if (choices.forLauncher && choices.launcherIn.isEmpty() && (choices.news.isNotEmpty() || choices.abilities.any { it in OF_PEOPLE })) Text("Switch on an account too. Until then the launcher knows nobody’s name.", style = Type.strong, color = LocalPalette.current.launcher)
        Small("Only while your phone is unlocked, except to hear who calls and to answer or decline that call. And only Alfodr Launcher. To keep one person from it, use the switch on their card. The launcher’s own “Read contacts” sees everyone, so switch that off too.")
        WordButton("What it did", Modifier.fillMaxWidth(), Weight.LINE) { on(Event.Go(Page.DEEDS)) }
    }, { Icon(Icons.wave, null, Modifier.size(40.dp), tint = LocalPalette.current.launcher) })
}

/** How far back the launcher may look in the calls. */
private val DAYS = mapOf(1 to "Last 24 hours", 7 to "Last 7 days", 30 to "Last 30 days", 90 to "Last 90 days", 365 to "Last year")

private val ASKING = mapOf(AskToRead.EACH_TIME to "Every time", AskToRead.ONCE_PER_CHAT to "Once per chat", AskToRead.NEVER to "Never")

/** What needs an account to look for people in. */
private val OF_PEOPLE = Ability.entries.filter { !it.ofCalls && it != Ability.THEME } + Ability.CALL

/** What the launcher did here lately, day by day. */
@Composable
internal fun DeedsPage(view: View, on: (Event) -> Unit) = SubPage("What it did", "What the launcher may do", { on(Event.Back) }, {
    if (view.deeds.isEmpty()) Small("Nothing yet.")
    view.deeds.reversed().groupBy { dayOf(it.at) }.forEach { (day, deeds) ->
        Part(day) {
            deeds.forEach { deed ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(16.dp)) {
                    Small(timeOf(deed.at))
                    Column { Text(deed.what, style = Type.strong, color = LocalPalette.current.ink); Small(deed.result) }
                }
                Line()
            }
        }
    }
    Small("Kept on this phone for 30 days. No other app can read it.")
    if (view.deeds.isNotEmpty()) WordButton("Clear this list", Modifier.fillMaxWidth(), Weight.LINE) { on(Event.ClearDeeds) }
}, mark = { Icon(Icons.wave, null, Modifier.size(40.dp), tint = LocalPalette.current.launcher) })

/** The changes of the last days that can still be taken back, whoever made them. */
@Composable
internal fun UndoPage(view: View, on: (Event) -> Unit) = SubPage("Undo a change", "Settings", { on(Event.Back) }, {
    Small(if (view.undos.isEmpty()) "There is nothing to undo." else "Changes of the last 30 days, yours and the launcher’s.")
    Column { view.undos.forEach { undo -> TellRow(undo.what, "${dayOf(undo.at)}, ${timeOf(undo.at)}") { WordButton("Undo", weight = Weight.LINE, tall = 48.dp) { on(Event.TakeBack(undo.id)) } } } }
})

private fun dayOf(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate().let { day ->
    when (day) {
        LocalDate.now() -> "Today"
        LocalDate.now().minusDays(1) -> "Yesterday"
        else -> day.format(DateTimeFormatter.ofPattern("d MMMM"))
    }
}

private fun timeOf(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

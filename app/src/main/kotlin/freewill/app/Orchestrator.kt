package freewill.app

import android.content.Context
import freewill.contracts.Choices
import freewill.contracts.Contacts
import freewill.contracts.Event
import freewill.contracts.Filter
import freewill.contracts.Form
import freewill.contracts.Match
import freewill.contracts.Notice
import freewill.contracts.Page
import freewill.contracts.Given
import freewill.contracts.Person
import freewill.contracts.PhoneEvent
import freewill.contracts.Place
import freewill.contracts.Problem
import freewill.contracts.View
import freewill.contracts.WhichNumber
import freewill.door.LauncherDoor
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The main app: it starts the modules, passes what the person does to the one that handles it, and shows
 * what goes wrong. It does nothing itself. Everything here runs one after the other, off the screen's thread.
 */
class Orchestrator(private val context: Context, private val modules: Modules, private val changer: Changer, private val view: MutableStateFlow<View>, private val screens: Screens, private val news: NewsDesk) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val pictures = PictureKeeper(modules, view, screens)
    private val phone = PhoneDesk(modules, view, screens, ::callsChanged)

    private val updates = UpdateKeeper(modules, view, ::choose)

    /** Bringing a newer version of the app. */
    private var updating: Job? = null

    private var watching = false
    private var reading: Job? = null

    /** What is typed is looked up on its own, so that it never waits for the rest. Only the last letters typed count. */
    private val searching = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private var search: Job? = null

    /** Starts what has work to do from the beginning. Each on its own: one that fails doesn't stop the others. */
    fun start() {
        // Before anything is drawn, so that nothing the person chooses meanwhile is lost.
        guarded { view.update { it.copy(choices = modules.choices()) } }
        run { openDoor(view.value.choices) }
        run { modules.links.use { links -> view.update { it.copy(canText = links.canText, davx5 = links.hasDavx5) } } }
        run { modules.photos.use { it.tidy() } }
    }

    /** The app came to the front. Android may have been told something else about it meanwhile. */
    fun shown() {
        run { phone.look() }
        run(::seeContacts)
        run { view.value.run { modules.detail("Opened. Phone app: $isPhoneApp, contacts allowed: $allowed, SIMs: ${sims.size}, launcher may: ${choices.abilities.joinToString()}") } }
    }

    /** Looks for a newer version of this app, if it is time to. */
    fun lookForUpdate() { run { updates.lookWhenDue() } }

    /** Shows the contacts as soon as they may be read, or the way to allow that. */
    private fun seeContacts() {
        val allowed = screens.mayUseContacts
        view.update { it.copy(allowed = allowed, trail = if (allowed) it.trail - Page.WELCOME else listOf(Page.WELCOME)).let { now -> if (now.trail.isEmpty()) now.copy(trail = listOf(Page.PEOPLE)) else now } }
        if (allowed) begin()
    }

    /** Someone calls, perhaps while the app has no screen: now it has to know who that is. */
    fun called() = run { if (screens.mayUseContacts) begin() }

    private fun begin() {
        if (watching) return
        read()
        modules.contacts.use { it.watch(::readSoon) }
        watching = true
    }

    /** What another app wants to have shown or written down here. */
    fun receive(wish: Wish) = run {
        if (view.value.contacts == null) { if (!screens.mayUseContacts) return@run; read() }
        when (wish) {
            is Wish.Show -> openEntry(modules.contacts.use { it.entryAt(wish.where) })
            is Wish.Change -> { openEntry(modules.contacts.use { it.entryAt(wish.where) }); view.value.current?.let { change(it, wish.extra) } }
            is Wish.Add -> new(wish.form)
            is Wish.AddTo -> view.update { it.copy(extra = wish.form, trail = listOf(Page.PEOPLE, Page.ADD_TO)) }
            is Wish.Dial -> { go(Page.KEYPAD); view.update { it.copy(given = Given(wish.number)) }; phone.type(wish.number) }
            Wish.Recent -> go(Page.RECENT)
            is Wish.Photo -> pictures.receive(wish.where.toString())
        }
    }

    private fun callsChanged() { run { phone.read() } }

    /** Does what the person wants. What they type and choose shows at once; the rest is done in turn. */
    fun on(event: Event) {
        when (event) {
            is Event.Search -> search { arrange(event.query) }
            is PhoneEvent.Type -> search { phone.type(event.typed) }
            is Event.Choose -> { view.update { it.copy(choices = event.choices) }; inTurn(event) }
            else -> inTurn(event)
        }
    }

    private fun search(job: () -> Unit) {
        search?.cancel()
        search = searching.launch { guarded(job) }
    }

    private fun inTurn(event: Event) = run {
        modules.detail(if (event is Event.Go) "Go to ${event.page}" else "Do ${event.javaClass.simpleName}")
        when (event) {
            is PhoneEvent -> { phone.on(event); if (event == PhoneEvent.BecomePhoneApp) { seeContacts(); look() } }
            is Event.Go -> go(event.page)
            Event.Back -> back()
            Event.Allow -> { screens.allowContacts(); seeContacts() }
            is Event.Show -> { view.update { it.copy(filter = event.filter) }; arrange() }
            is Event.Search -> arrange(event.query)
            is Event.Open -> open(event.person)
            is Event.Call -> reach(event.person, event.number, text = false)
            is Event.Text -> reach(event.person, event.number, text = true)
            is Event.Use -> use(event)
            Event.CloseWhich -> view.update { it.copy(which = null) }
            is Event.MakeMain -> { modules.contacts.use { it.main(event.number) }; read(); say("${event.number.value} is the main number now.") }
            is Event.Follow -> modules.links.use { it.follow(event.detail) }
            is Event.Into -> modules.links.use { it.into(event.reach) }
            is Event.Favourite -> { modules.contacts.use { it.favourite(event.person, event.on) }; read() }
            is Event.New -> new(event.form)
            is Event.Change -> change(event.person)
            is Event.Save -> save(event.form)
            is Event.Delete -> { val undo = changer.delete(event.person, contacts()); read(); home(); say("${event.person.name} is deleted.", undo) }
            is Event.Picture -> pictures.start(event.form)
            is Event.PickPicture -> pictures.pick(event.camera)
            is Event.SavePicture -> { pictures.save(event)?.let(::choose); read(); back() }
            is Event.PictureOf -> pictures.take(event.entry)
            is Event.RemovePicture -> { modules.contacts.use { it.noPicture(event.person.entries.filter(contacts()::own).map { entry -> entry.id }) }; read() }
            is Event.Move -> { val undo = changer.move(event.person, event.entry, event.to, contacts()); read(); view.update { if (it.current == null && it.person != null) home(it) else it }; say("${event.person.name} is moved.", undo) }
            is Event.Hide -> hide(event.person, event.on)
            is Event.Share -> modules.links.use { it.share(event.person) }
            is Event.JoinWith -> { openEntry(event.person.entries.first().id); go(Page.JOIN) }
            is Event.SplitOff -> { val person = view.value.current ?: return@run; val undo = changer.splitOff(event.entry, person); read(); back(); say("They are two cards now.", undo) }
            is Event.Compare -> view.update { it.copy(match = event.match, trail = it.trail + Page.SAME) }
            is Event.Join -> join(event.match)
            is Event.KeepApart -> { val (one, other) = both(event.match); val undo = changer.keepApart(one, other); read(); back(); say("They stay two cards.", undo) }
            is Event.NewGroup -> { modules.contacts.use { it.newGroup(placeForNew(), event.name.trim()) }; read() }
            is Event.Choose -> { choose(view.value.choices); arrange() } // something newer may have been chosen since
            is Event.TakeBack -> { val what = changer.takeBack(event.id); read(); look(); say("Undone: $what.") }
            Event.ReadNotice -> view.update { it.copy(notice = null) }
            Event.ClearDeeds -> { modules.diary.use { it.clear() }; look() }
            Event.OpenDavx5 -> modules.links.use { it.openDavx5() }
            Event.LookForUpdate -> { say("Asking GitHub."); if (updates.look()) view.update { it.copy(notice = null) } else say("You have the newest version.") }
            Event.TakeUpdate -> updating = run { updates.install() }
            Event.LeaveUpdate -> { updating?.cancelAndJoin(); updates.later() }
            Event.ShareLog -> modules.logbook.use { it.share() }
            Event.ClearLog -> { modules.logbook.use { it.clear() }; look(); say("The log is cleared.") }
            is Event.TryAgain -> { modules.tryAgain(event.module); read() }
        }
    }

    // Where the person is.

    private fun go(page: Page) {
        if (view.value.page == Page.RECENT && page != Page.RECENT) phone.seen()
        view.update { it.at(if (page in TOP) listOf(page) else it.trail - page + page) }
        look()
    }

    private fun back() = view.update { if (it.trail.size > 1) it.at(it.trail.dropLast(1)) else it }

    /** Back to the list that everything began from. */
    private fun home() = view.update { home(it) }
    private fun home(now: View) = now.at(now.trail.take(1)).copy(person = null)

    /** The view with this [trail]. What was written or cut out on a page that is no longer in it is let go. */
    private fun View.at(trail: List<Page>) = copy(trail = trail, form = form.takeIf { Page.FORM in trail }, picture = if (Page.PHOTO in trail) picture else "")

    /** Fetches what the page on the screen shows besides the contacts. */
    private fun look() = when (view.value.page) {
        Page.DEEDS -> modules.diary.use { diary -> view.update { it.copy(deeds = diary.read()) } }
        Page.RECENT -> phone.read()
        Page.KEYPAD -> { phone.look(); phone.read() }
        Page.LOG -> modules.logbook.use { log -> view.update { it.copy(log = log.latest(MOST_LETTERS)) } }
        Page.UNDO -> modules.undo.use { undo -> view.update { it.copy(undos = undo.all()) } }
        Page.DOUBLES -> modules.finding.use { finding -> view.update { it.copy(doubles = finding.doubles(contacts(), it.contacts!!.people.filterNot(it.contacts!!::onlyInApps))) } }
        else -> Unit
    }

    private fun open(person: Person) = when (view.value.page) {
        Page.JOIN -> view.update { it.copy(match = Match(it.person!!, person.entries.first().id), trail = it.trail + Page.SAME) }
        Page.ADD_TO -> { val extra = view.value.extra; openEntry(person.entries.first().id); change(person, extra) }
        Page.PHOTO_FOR -> { val sent = view.value.sent; openEntry(person.entries.first().id); pictures.start(null); view.update { it.copy(picture = sent, sent = "") } }
        else -> openEntry(person.entries.first().id)
    }

    private fun openEntry(entry: Long?) {
        if (entry == null || contacts().find(entry) == null) throw Problem("That person is no longer in your contacts.")
        view.update { it.at(it.trail.take(1).filter(TOP::contains).ifEmpty { listOf(Page.PEOPLE) } + Page.PERSON).copy(person = entry, extra = null) }
    }

    // What there is to see.

    private fun contacts(): Contacts = view.value.contacts ?: throw Problem("Your contacts are still being read.")

    private fun read() {
        val contacts = modules.contacts.use { it.read() }
        modules.photos.use { it.forget() }
        view.update { it.copy(contacts = contacts, filter = still(it.filter, contacts)) }
        arrange()
        if (view.value.page == Page.DOUBLES) look()
    }

    /** One change makes Android call many times, so this waits for the last. */
    private fun readSoon() {
        reading?.cancel()
        reading = scope.launch { delay(CALM_MS); guarded { read() } }
    }

    /** [filter] without what is no longer there. */
    private fun still(filter: Filter, contacts: Contacts) = Filter(filter.place?.takeIf { contacts.account(it) != null }, filter.group?.takeIf(contacts.groups::contains))

    /** Has the people put in order for the lists, those alone who fit [query] if there is one. */
    private fun arrange(query: String? = null) = modules.finding.use { finding ->
        view.update { now ->
            val wanted = query ?: now.query
            val contacts = now.contacts ?: return@update now.copy(query = wanted)
            val all = finding.shown(contacts, now.choices, wanted)
            val shown = finding.filtered(all, now.filter)
            // The people found stand by how well they fit, so no letters stand above them.
            val letters = if (wanted.isBlank()) finding.letters(shown, now.choices.byLast) else shown.map { "" }
            now.copy(query = wanted, shown = shown, letters = letters, counts = finding.counts(all, now.filter), favourites = if (query == null) finding.favourites(contacts, now.choices) else now.favourites)
        }
    }

    private fun choose(choices: Choices) {
        val before = modules.choices()
        modules.settings.use { it.write(choices) }
        view.update { it.copy(choices = choices) }
        openDoor(choices)
        news.chosen(before, choices)
    }

    /** The door for the launcher is open while it may do or hear anything at all. */
    private fun openDoor(choices: Choices) = LauncherDoor.open(context, choices.abilities.isNotEmpty() || choices.news.isNotEmpty())

    // Calling and texting.

    private fun reach(person: Person, number: String?, text: Boolean) {
        val chosen = number ?: person.numbers.let { all -> all.find { it.main } ?: all.singleOrNull() }?.value
        when {
            chosen != null && !text -> phone.call(chosen)
            chosen != null -> modules.links.use { it.text(person.name, chosen) }
            person.numbers.isEmpty() -> throw Problem("There is no number for ${person.name}.")
            else -> view.update { it.copy(which = WhichNumber(person, text)) }
        }
    }

    private fun use(event: Event.Use) {
        val which = view.value.which ?: return
        view.update { it.copy(which = null) }
        if (event.always) { modules.contacts.use { it.main(event.number) }; readSoon() }
        reach(which.person, event.number.value, which.text)
    }

    // Writing.

    private fun new(form: Form) = view.update { it.copy(form = form.copy(place = placeForNew()), trail = it.trail.filter(TOP::contains).ifEmpty { listOf(Page.PEOPLE) } + Page.FORM) }

    /** Where the person keeps new people: where they chose, or else an account that syncs, or else on this phone. */
    private fun placeForNew(): Place {
        val own = view.value.contacts?.accounts.orEmpty().filter { it.own }
        return own.find { it.place == view.value.choices.newIn }?.place ?: own.minByOrNull { it.origin == freewill.contracts.Origin.PHONE }?.place ?: Place()
    }

    /** Opens the form of [person], with what is in [extra] added. */
    private fun change(person: Person, extra: Form? = null) {
        val form = modules.editing.use { it.form(person, contacts()) }
        view.update { it.copy(form = form.copy(details = form.details + extra?.details.orEmpty(), place = form.place ?: placeForNew()), trail = it.trail - Page.FORM + Page.FORM) }
    }

    private fun save(form: Form) {
        val person = form.entry?.let { contacts().find(it) ?: throw Problem("That person is no longer in your contacts.") }
        val place = form.place ?: placeForNew()
        val undo = when {
            person == null -> add(form, place)
            person.entries.none(contacts()::own) -> changer.addTo(person, modules.editing.use { it.details(form) }, place)
            else -> changer.change(person, contacts(), form)
        }
        read()
        if (person != null) back()
        if (undo != null) say("${form.name.trim()} is saved.", undo)
    }

    private fun add(form: Form, place: Place): String {
        val added = changer.add(form, place)
        if (form.photo.isNotEmpty()) pictures.give(added.entry, form)?.let(::choose)
        if (place != view.value.choices.newIn) choose(view.value.choices.copy(newIn = place))
        read()
        openEntry(added.entry)
        return added.undo
    }

    /** Hides someone from the lists, or shows them again. Nothing about them changes in the contacts. */
    private fun hide(person: Person, on: Boolean) {
        val (entries, choices) = person.entries.map { it.id }.toSet() to view.value.choices
        choose(choices.copy(away = if (on) choices.away + entries else choices.away - entries))
        arrange()
        if (on) say("${person.name} is hidden. You find them again under Accounts and groups.")
    }

    private fun both(match: Match): Pair<Person, Person> = (contacts().find(match.one) ?: throw Problem("That person is no longer in your contacts.")) to (contacts().find(match.other) ?: throw Problem("That person is no longer in your contacts."))

    private fun join(match: Match) {
        val (one, other) = both(match)
        val undo = changer.join(one, other)
        read()
        if (Page.DOUBLES in view.value.trail) { back(); look() } else openEntry(match.one)
        say("${one.name} is one card now.", undo)
    }

    private fun say(text: String, undo: String? = null) = view.update { it.copy(notice = Notice(text, undo)) }

    private fun run(job: suspend () -> Unit): Job = scope.launch { guarded { job() } }

    /** Shows what goes wrong instead of stopping the app. */
    private inline fun guarded(job: () -> Unit) = try {
        job()
    } catch (stopped: CancellationException) {
        throw stopped
    } catch (problem: Problem) {
        modules.note("Not done", problem)
        say(problem.message)
    } catch (fault: Exception) {
        modules.note("Unexpected", fault)
        say("Something went wrong. Please try again.")
    }

    private companion object {
        val TOP = setOf(Page.FAVOURITES, Page.RECENT, Page.PEOPLE, Page.KEYPAD)
        const val CALM_MS = 400L

        /** As much of the debug log as its page shows. */
        const val MOST_LETTERS = 6_000
    }
}

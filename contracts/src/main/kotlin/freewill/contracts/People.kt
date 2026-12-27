package freewill.contracts

/** Where Android keeps an entry: an account that syncs, an app such as WhatsApp, or the phone itself, which has no name. */
data class Place(val type: String = "", val name: String = "", val set: String = "")

/** Who fills a place: nobody but this phone, the person's own account, or an app, whose entries are only read. */
enum class Origin { PHONE, SYNCED, APP }

/** A [place] as people know it: "Family", kept [by] DAVx5. */
data class Account(val place: Place, val label: String, val by: String, val origin: Origin) {
    /** Whether the person's own details are kept here, and can be changed. */
    val own get() = origin != Origin.APP
}

/** The kinds of detail that a card can have. */
enum class Kind { NAME, NUMBER, EMAIL, ADDRESS, BIRTHDAY, RELATION, COMPANY, WEBSITE, NOTE, DATE, GROUP }

/**
 * One detail of a card. The same number in several places is one detail, in all these [entries].
 * [label] is what sort it is, such as Mobile; [main] marks the number to use without asking.
 */
data class Detail(val kind: Kind, val value: String, val label: String = "", val main: Boolean = false, val entries: List<Long> = emptyList(), val id: Long = 0)

/** What can be done with someone in another app. */
enum class Way { CHAT, CALL, VIDEO }

/** A way to reach someone in another [app]: Android opens the app itself at row [id] of the contacts. */
data class Reach(val way: Way, val app: String, val mark: String, val id: Long)

/** What one place knows of a person. Several entries that Android has joined are one [Person]. */
data class Entry(val id: Long, val place: Place, val name: String)

/** One card. [name] is written as it is said, [listed] with the last name first. [photo] is where Android keeps the picture. */
data class Person(
    val id: Long,
    val key: String,
    val name: String,
    val listed: String = name,
    val photo: String = "",
    val favourite: Boolean = false,
    val entries: List<Entry> = emptyList(),
    val details: List<Detail> = emptyList(),
    val reaches: List<Reach> = emptyList(),
) {
    /** What to call them where there is little room: "Sam", but "Tooth & Tide" for whom Android knows no last name. */
    val short get() = if (", " in listed) name.substringBefore(' ') else name

    fun all(kind: Kind) = details.filter { it.kind == kind }
    val numbers get() = all(Kind.NUMBER)
    val groups get() = all(Kind.GROUP).map(Detail::value)

    /** "Brother", if the card says what they are to the phone's owner. */
    val relation get() = all(Kind.RELATION).firstOrNull()?.value.orEmpty()

    fun has(entry: Long) = entries.any { it.id == entry }
}

/** Everything read from the phone's contacts. [apart] are the pairs of entries that someone said are different people. */
data class Contacts(
    val people: List<Person> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val groups: List<String> = emptyList(),
    val apart: Set<Pair<Long, Long>> = emptySet(),
    /** The usual sorts of numbers, addresses and so on, such as Mobile and Work, in the phone's language. */
    val labels: Map<Kind, List<String>> = emptyMap(),
) {
    fun account(place: Place) = accounts.find { it.place == place }
    fun own(entry: Entry) = account(entry.place)?.own == true
    fun find(entry: Long) = people.find { it.has(entry) }

    private val byNumber by lazy { people.flatMap { person -> person.numbers.map { endOf(it.value) to person } }.filter { it.first.isNotEmpty() }.reversed().toMap() }

    /** Whose [number] it is, as when they call. */
    fun who(number: String): Person? = byNumber[endOf(number)]?.takeIf { person -> person.numbers.any { same(Kind.NUMBER, it.value, number) } }

    /** Whether only an app such as WhatsApp has [person], and none of the own accounts. */
    fun onlyInApps(person: Person) = person.entries.none { account(it.place)?.own == true }

    /** The names of the places that [detail] came from. */
    fun sources(person: Person, detail: Detail) = person.entries.filter { it.id in detail.entries }.mapNotNull { account(it.place)?.label }.distinct()
}

/** Whether two values of a [kind] are the same: a number may have its country code or not, an address capitals or not. */
fun same(kind: Kind, one: String, other: String): Boolean = when (kind) {
    Kind.NUMBER -> endOf(one).let { if (it.length < COMPARED) one.filter(Char::isLetterOrDigit) == other.filter(Char::isLetterOrDigit) else it == endOf(other) }
    Kind.EMAIL, Kind.WEBSITE -> one.trim().equals(other.trim(), ignoreCase = true)
    else -> one.trim() == other.trim()
}

/** The end of [number]: the same one may be written with or without its country code. */
fun endOf(number: String): String = number.filter(Char::isDigit).takeLast(COMPARED)

private const val COMPARED = 9

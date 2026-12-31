package freewill.contracts

enum class Theme { PHONE, LIGHT, DARK, BLACK, CONTRAST, WALLPAPER }

/** No orange: that marks the launcher. */
enum class Accent { GREEN, TEAL, BLUE, VIOLET, BERRY, RED, GOLD, SLATE }

/** How a photo is cut out on the screen. The photo itself stays square. */
enum class Shape { CIRCLE, ROUNDED, SQUARE, ARCH, LEAF }

/** Something the person switches on for the launcher. What is [ofCalls] works only while this is the phone app. */
interface Switch { val ofCalls: Boolean }

/** What the launcher may do here, each with a switch of its own. */
enum class Ability(override val ofCalls: Boolean = false) : Switch { MISSED(true), HISTORY(true), SIMS(true), CALL(true), ANSWER(true), HANG_UP(true), BLOCK(true), FIND, ADDRESSES, NOTES, CHANGE, JOIN, THEME }

/** Whether the person is asked before the launcher's assistant reads something here. */
enum class AskToRead { EACH_TIME, ONCE_PER_CHAT, NEVER }

/** Everything the person chose in settings. */
data class Choices(
    val theme: Theme = Theme.PHONE,
    val accent: Accent = Accent.GREEN,
    val grid: Boolean = false,
    val byLast: Boolean = false,
    val photos: Boolean = true,
    val shape: Shape = Shape.ROUNDED,
    /** The shapes of single people, by one of their entries. */
    val shapes: Map<Long, Shape> = emptyMap(),
    /** Whether small print says where each detail came from. */
    val sources: Boolean = true,
    val hidden: Set<Place> = emptySet(),
    /** Whether people whom only an app such as WhatsApp added are shown. */
    val onlyInApps: Boolean = false,
    /** Where new people are kept; null until the person chose. */
    val newIn: Place? = null,
    /** Whether the launcher may do anything here at all. While it may not, its switches keep their places. */
    val forLauncher: Boolean = true,
    val askToRead: AskToRead = AskToRead.ONCE_PER_CHAT,
    /** What the launcher may do. Nothing until the person says so. */
    val abilities: Set<Ability> = emptySet(),
    /** What the launcher is told as soon as it happens. */
    val news: Set<News> = emptySet(),
    /** How many days back the launcher may look in the calls. */
    val callDays: Int = 30,
    /** Where the launcher may look. */
    val launcherIn: Set<Place> = emptySet(),
    /** The entries of the people that the launcher never hears of. */
    val secret: Set<Long> = emptySet(),
    /** The favourites in the person's own order, by one of their entries. The others come after them. */
    val order: List<Long> = emptyList(),
    /** The entries of the people who were hidden one by one. */
    val away: Set<Long> = emptySet(),
    /** After how many minutes it looks on GitHub for a newer version of itself again; 0 is never. And when it does so next. */
    val lookEvery: Int = 0,
    val nextLook: Long = 0,
    /** Whether the debug log also has every small step. */
    val verbose: Boolean = false,
) {
    /** All that is switched on for the launcher now. */
    val switches: Set<Switch> get() = if (forLauncher) abilities + news else emptySet()

    fun shapeOf(person: Person) = person.entries.firstNotNullOfOrNull { shapes[it.id] } ?: shape
    fun isSecret(person: Person) = person.entries.any { it.id in secret }
    fun isAway(person: Person) = person.entries.any { it.id in away }

    /** The same choices once entries have new numbers, as Android gives them when they are moved or put back. */
    fun followed(numbers: Map<Long, Long>) = copy(
        shapes = shapes + shapes.mapNotNull { (entry, shape) -> numbers[entry]?.let { it to shape } },
        secret = secret + secret.mapNotNull(numbers::get),
        order = order.map { numbers[it] ?: it },
        away = away + away.mapNotNull(numbers::get),
    )
}

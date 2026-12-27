package freewill.contracts

enum class Theme { PHONE, LIGHT, DARK, BLACK, CONTRAST, WALLPAPER }

/** No orange: that marks the launcher. */
enum class Accent { GREEN, TEAL, BLUE, VIOLET, BERRY, RED, GOLD, SLATE }

/** How a photo is cut out on the screen. The photo itself stays square. */
enum class Shape { CIRCLE, ROUNDED, SQUARE, ARCH, LEAF }

/** What the launcher may do here, each with a switch of its own. */
enum class Ability { FIND, ADDRESSES, NOTES, CHANGE, JOIN, THEME }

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
    /** What the launcher may do. Nothing until the person says so. */
    val abilities: Set<Ability> = emptySet(),
    /** Where the launcher may look. */
    val launcherIn: Set<Place> = emptySet(),
    /** The entries of the people that the launcher never hears of. */
    val secret: Set<Long> = emptySet(),
    /** After how many minutes it looks on GitHub for a newer version of itself again; 0 is never. And when it does so next. */
    val lookEvery: Int = 0,
    val nextLook: Long = 0,
) {
    fun shapeOf(person: Person) = person.entries.firstNotNullOfOrNull { shapes[it.id] } ?: shape
    fun isSecret(person: Person) = person.entries.any { it.id in secret }
}

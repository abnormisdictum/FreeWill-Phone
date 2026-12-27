package freewill.contracts

/** One change to an [entry]: the [old] detail becomes the [new] one. Without an old one it is added, without a new one it goes. */
data class Edit(val entry: Long, val old: Detail?, val new: Detail?) {
    val reversed get() = Edit(entry, new, old)
}

/** The [entry] as it was, with everything Android kept in it, so that it can be put back. [content] is for the contacts module alone. */
data class Kept(val name: String, val content: String, val entry: Long = 0)

/** How to take something back. */
sealed interface Undoing {
    /** Take out what was added. */
    data class Remove(val entries: List<Long>) : Undoing

    /** Put back what was deleted. */
    data class PutBack(val entries: List<Kept>) : Undoing

    /** Take [added] out and put [kept] back where it was, on one card with the entries [beside] it. */
    data class Return(val added: Long, val kept: Kept, val beside: List<Long>) : Undoing

    /** Make these edits, which reverse others. */
    data class Change(val edits: List<Edit>) : Undoing

    /** Join these pairs of entries again, or take them apart again. */
    data class Bind(val pairs: List<Pair<Long, Long>>, val together: Boolean) : Undoing
}

/** Something that can still be taken back: what was done, in words, and when. */
data class Undo(val id: String, val at: Long, val what: String, val how: Undoing)

/** A line in the list of what the launcher did here. */
data class Deed(val at: Long, val what: String, val result: String)

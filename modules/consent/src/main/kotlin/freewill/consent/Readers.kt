package freewill.consent

/** Remembers which chat may read which part, until the app stops. */
class Readers {
    private val allowed = LinkedHashSet<Pair<String, String>>()

    @Synchronized fun may(chat: String, part: String) = chat to part in allowed

    @Synchronized fun allow(chat: String, part: String) {
        allowed += chat to part
        if (allowed.size > MOST) allowed.remove(allowed.first())
    }

    private companion object {
        const val MOST = 200
    }
}

package freewill.contracts

private const val MOST_LETTERS = 500
private const val MOST_IN_A_NOTE = 5_000

/** What is wrong with [value] for a [kind], in words for the person; null when it is fine. */
fun fault(kind: Kind, value: String): String? = when {
    value.length > if (kind == Kind.NOTE) MOST_IN_A_NOTE else MOST_LETTERS -> "That is too long."
    kind != Kind.NOTE && kind != Kind.ADDRESS && value.any(Char::isISOControl) -> "That has a sign in it that doesn't belong there."
    kind == Kind.NUMBER && value.none(Char::isDigit) -> "“$value” isn't a number."
    kind == Kind.EMAIL && !Regex("[^@\\s]+@[^@\\s]+").matches(value) -> "“$value” isn't an email address."
    (kind == Kind.BIRTHDAY || kind == Kind.DATE) && Days.kept(value) == null -> "Write the day like 3 May 1990, or 3 May."
    else -> null
}

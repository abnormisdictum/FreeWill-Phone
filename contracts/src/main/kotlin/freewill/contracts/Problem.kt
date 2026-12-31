package freewill.contracts

/**
 * Something that can go wrong in normal use, such as a permission that is missing. [message] is a sentence
 * for the person, [code] says the same to the launcher. Any other exception out of a module is a fault in
 * that module, and its slot makes the module afresh.
 */
class Problem(override val message: String, val code: Code = Code.FAILED, cause: Throwable? = null) : Exception(message, cause)

/** Why something wasn't done, in the words of the link with the launcher. */
enum class Code { OFF, DECLINED, NO_ANSWER, EXPIRED, LOCKED, NO_ACCESS, BAD_REQUEST, NOT_FOUND, CHANGED, FAILED }

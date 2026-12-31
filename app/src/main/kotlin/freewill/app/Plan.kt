package freewill.app

import freewill.contracts.Outcome

/**
 * What a tool will do, looked up and checked, but not done before [act]. [question] asks the person for it, made of what was
 * found. It is null when the tool only reads, or when there is nothing left to change.
 */
class Plan(val question: String? = null, val act: () -> Outcome)

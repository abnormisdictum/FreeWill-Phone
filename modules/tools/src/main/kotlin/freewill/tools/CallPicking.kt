package freewill.tools

import freewill.contracts.How
import freewill.contracts.Past
import freewill.contracts.Span

/** Picks the calls that the launcher asked for and may see. */
class CallPicking {
    /** Those of a [kind] in [span], but never more than [days] back from [now], nor with someone who [isSecret]. */
    fun pick(calls: List<Past>, kind: String, span: Span, days: Int, now: Long, isSecret: (Past) -> Boolean): List<Past> =
        calls.filter { it.at in span && it.at >= now - days * DAY && isOf(kind, it.how) && !isSecret(it) }

    private fun isOf(kind: String, how: How) = when (kind) {
        "missed" -> how == How.MISSED
        "received" -> how == How.CAME || how == How.DECLINED
        "made" -> how == How.WENT
        else -> true
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}

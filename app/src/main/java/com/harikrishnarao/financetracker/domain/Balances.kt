package com.harikrishnarao.financetracker.domain

/** One counted transaction of one account, reduced to what balance tracking needs. */
data class BalTxn(
    val id: Long,
    val type: TxnType,
    val amount: Paise,
    val timestamp: Long,
    /** Balance printed in the SMS ("Avl Bal Rs 1,234"), already including this transaction. */
    val smsBalance: Paise? = null,
)

/** A balance the user typed in ("my ICICI balance right now is ₹12,000"). */
data class ManualAnchor(val amount: Paise, val at: Long)

data class AccountBalance(
    /** Bank account: money in it. Credit card: amount you owe (outstanding). */
    val amount: Paise,
    /** Time of the latest information used (anchor or a later transaction). */
    val asOf: Long,
    /** True when the bank's own SMS gave the starting point, false when you typed it in. */
    val fromSms: Boolean,
    /** Transactions added on top of the starting point (0 = exactly what the bank said). */
    val txnsAfterAnchor: Int,
)

/**
 * Real account balances from SMS, kept running like a passbook:
 *  - start from the newest known balance: one printed in a bank SMS, or one you typed in;
 *  - add every later credit and subtract every later debit (cards: the other way round, as
 *    outstanding grows with spends and shrinks with bill payments);
 *  - a balance at any earlier moment (e.g. salary day) is the current balance minus what
 *    happened since, so each pay cycle starts from the real "previous balance".
 * Every counted transaction moves money, own transfers included.
 */
object Balances {
    private fun effect(t: BalTxn, isCard: Boolean): Paise = when {
        isCard -> if (t.type == TxnType.DEBIT) t.amount else -t.amount
        else -> if (t.type == TxnType.CREDIT) t.amount else -t.amount
    }

    private val order = compareBy<BalTxn>({ it.timestamp }, { it.id })

    /** Current balance, or null when nothing tells us where the account started. */
    fun current(txns: List<BalTxn>, isCard: Boolean, manual: ManualAnchor?, creditLimit: Paise? = null): AccountBalance? {
        // A card SMS shows the available limit, not what you owe. Once the card's total limit is
        // known, owed = total limit - available limit; without it card SMS balances are not used.
        val smsAnchor = if (isCard && creditLimit == null) null else txns.filter { it.smsBalance != null }.maxWithOrNull(order)
        fun smsStart(t: BalTxn): Paise = if (isCard) creditLimit!! - t.smsBalance!! else t.smsBalance!!
        val useManual = manual != null && (smsAnchor == null || manual.at >= smsAnchor.timestamp)

        val start: Paise
        val after: List<BalTxn>
        val anchorAt: Long
        when {
            useManual -> {
                start = manual!!.amount
                anchorAt = manual.at
                after = txns.filter { it.timestamp > manual.at }
            }
            smsAnchor != null -> {
                start = smsStart(smsAnchor)
                anchorAt = smsAnchor.timestamp
                after = txns.filter { order.compare(it, smsAnchor) > 0 }
            }
            else -> return null
        }
        return AccountBalance(
            amount = start + after.sumOf { effect(it, isCard) },
            asOf = maxOf(anchorAt, after.maxOfOrNull { it.timestamp } ?: anchorAt),
            fromSms = !useManual,
            txnsAfterAnchor = after.size,
        )
    }

    /** Balance at [time] (just before anything on or after it), worked back from [current]. */
    fun at(time: Long, current: Paise, txns: List<BalTxn>, isCard: Boolean): Paise =
        current - txns.filter { it.timestamp >= time }.sumOf { effect(it, isCard) }
}

/**
 * Money sent to (or received from) a payee with your own name is money moving between your
 * own accounts, e.g. "ALLUR HARIKRISH" when the name on your accounts is "Allur Harikrishna Rao".
 * Banks cut names short, so a payee word may be the start of a word in your name.
 */
object OwnName {
    private fun words(s: String) = s.lowercase().substringBefore('@')
        .replace(Regex("[^a-z ]"), " ").split(' ').filter { it.length >= 3 }

    fun matches(payee: String?, ownName: String): Boolean {
        if (payee.isNullOrBlank() || ownName.isBlank()) return false
        val p = words(payee)
        val o = words(ownName)
        if (p.size < 2 || o.size < 2) return false
        val hits = p.count { pw -> o.any { ow -> ow.startsWith(pw) || pw.startsWith(ow) } }
        return hits == p.size // every word of the payee belongs to your name
    }
}

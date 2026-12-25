package com.harikrishnarao.financetracker.domain

/** How a shared bill is divided between family members. */
enum class SplitRule(val label: String) {
    EQUAL("Equal"),
    /** Each member pays a set amount (value = paise); the amounts must add up to the bill. */
    FIXED("Fixed amounts"),
    /** Each member pays a percentage (value = basis points, 100% = 10000); they must add up to 100%. */
    PERCENT("Percentages"),
    /** One member pays the whole bill. */
    ONE_PAYS("One person pays"),
}

/** One member's part of a bill: who, and their amount or percentage (see [SplitRule]). */
data class SplitPart(val memberId: Long, val value: Long = 0)

/** Pending, Partial or Paid for one member's share in one month. */
enum class ShareStatus(val label: String) { PENDING("Pending"), PARTIAL("Partial"), PAID("Paid") }

/** One member's share of one bill this month and what they have paid towards it. */
data class MemberShare(val billId: Long, val memberId: Long, val share: Paise, val paid: Paise) {
    val pending: Paise get() = (share - paid).coerceAtLeast(0)
    val status: ShareStatus get() = Household.status(share, paid)
}

/** One member's totals for the month: "My share ₹X · Paid ₹Y · Pending ₹Z". */
data class MemberTotal(val memberId: Long, val share: Paise, val paid: Paise) {
    val pending: Paise get() = (share - paid).coerceAtLeast(0)
}

/**
 * Split maths and status rules for family (household) bills.
 * Pure Kotlin: money is paise, and every split adds up exactly to the bill amount.
 */
object Household {
    const val FULL_PERCENT = 10_000L

    /**
     * Each member's share in paise. Paise that do not divide evenly go one each to the first
     * members, so ₹100 split 3 ways is 33.34 + 33.33 + 33.33 and never loses a paisa.
     */
    fun shares(amount: Paise, rule: SplitRule, parts: List<SplitPart>, payerId: Long? = null): Map<Long, Paise> {
        if (parts.isEmpty() || amount <= 0) return parts.associate { it.memberId to 0L }
        return when (rule) {
            SplitRule.EQUAL -> spread(amount, parts.map { it.memberId to 1L })
            SplitRule.FIXED -> parts.associate { it.memberId to it.value.coerceAtLeast(0) }
            SplitRule.PERCENT -> spread(amount, parts.map { it.memberId to it.value.coerceAtLeast(0) })
            SplitRule.ONE_PAYS -> {
                val payer = payerId?.takeIf { id -> parts.any { it.memberId == id } } ?: parts.first().memberId
                parts.associate { it.memberId to if (it.memberId == payer) amount else 0L }
            }
        }
    }

    /** Divides [amount] by weight; leftover paise go one each to the first members. */
    private fun spread(amount: Paise, weights: List<Pair<Long, Long>>): Map<Long, Paise> {
        val total = weights.sumOf { it.second }
        if (total <= 0) return weights.associate { it.first to 0L }
        val base = weights.map { (id, w) -> id to amount * w / total }
        var left = amount - base.sumOf { it.second }
        return base.associate { (id, s) ->
            val w = weights.first { it.first == id }.second
            val extra = if (left > 0 && w > 0) { left--; 1L } else 0L
            id to s + extra
        }
    }

    /** Why the split can't be saved, in plain words, or null when it is fine. */
    fun problem(amount: Paise, rule: SplitRule, parts: List<SplitPart>, payerId: Long? = null): String? = when {
        amount <= 0 -> "Enter the bill amount."
        parts.isEmpty() -> "Pick at least one member."
        rule == SplitRule.FIXED && parts.sumOf { it.value } != amount ->
            "The amounts add up to ₹${rupees(parts.sumOf { it.value })}, but the bill is ₹${rupees(amount)}."
        rule == SplitRule.PERCENT && parts.sumOf { it.value } != FULL_PERCENT ->
            "The percentages add up to ${percent(parts.sumOf { it.value })}%, not 100%."
        rule == SplitRule.ONE_PAYS && (payerId == null || parts.none { it.memberId == payerId }) -> "Choose who pays."
        else -> null
    }

    fun status(share: Paise, paid: Paise): ShareStatus = when {
        share <= 0 || paid >= share -> ShareStatus.PAID
        paid > 0 -> ShareStatus.PARTIAL
        else -> ShareStatus.PENDING
    }

    /** Totals per member over all their shares this month. */
    fun totals(shares: List<MemberShare>): Map<Long, MemberTotal> =
        shares.groupBy { it.memberId }.mapValues { (id, l) -> MemberTotal(id, l.sumOf { it.share }, l.sumOf { minOf(it.paid, it.share) }) }

    /** A bill is settled for the month when every member's share is paid. */
    fun isSettled(billShares: List<MemberShare>): Boolean = billShares.all { it.status == ShareStatus.PAID }

    private fun rupees(p: Paise): String = if (p % 100 == 0L) "${p / 100}" else "%d.%02d".format(p / 100, p % 100)
    private fun percent(bp: Long): String = if (bp % 100 == 0L) "${bp / 100}" else "%d.%02d".format(bp / 100, bp % 100)
}

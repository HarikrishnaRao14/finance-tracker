package com.harikrishnarao.financetracker.domain

/** One "to sort" transaction, reduced to what grouping needs. */
data class SortItem(
    val id: Long,
    /** Payee key (see Categorizer.merchantKey), or null when the SMS had no payee. */
    val key: String?,
    val name: String,
    val type: TxnType,
    val amount: Paise,
    val minuteOfDay: Int,
    /** "2026-10" */
    val month: String,
)

/** All "to sort" payments to (or from) one payee, sorted with one tap. */
data class SortGroup(
    val key: String?,
    val name: String,
    val type: TxnType,
    val ids: List<Long>,
    val total: Paise,
    val suggested: Category,
    val reason: String,
) {
    val count: Int get() = ids.size
}

/**
 * Groups "to sort" transactions by payee so many payments can be sorted at once,
 * biggest groups first. Payments without a payee stay on their own.
 */
object SortByPayee {
    fun group(items: List<SortItem>): List<SortGroup> {
        val (named, unnamed) = items.partition { it.key != null }
        val groups = named.groupBy { it.key!! to it.type }.map { (k, list) -> groupOf(k.first, k.second, list) } +
            unnamed.map { groupOf(null, it.type, listOf(it)) }
        return groups.sortedWith(compareByDescending<SortGroup> { it.count }.thenByDescending { it.total })
    }

    private fun groupOf(key: String?, type: TxnType, list: List<SortItem>): SortGroup {
        val (suggested, reason) = when {
            type == TxnType.CREDIT -> Category.INCOME to "Money you received"
            key == null -> Category.OTHER to "The SMS had no payee name"
            else -> PayeeInsights.analyse(
                key,
                list.map { PayeeTxn(key, it.name, it.amount, it.minuteOfDay, it.month, Category.UNCATEGORISED) },
            ).let { it.suggested to it.reason }
        }
        return SortGroup(key, list.first().name, type, list.map { it.id }, list.sumOf { it.amount }, suggested, reason)
    }
}

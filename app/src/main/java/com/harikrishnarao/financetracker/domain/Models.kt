package com.harikrishnarao.financetracker.domain

/** Money is always stored as paise (Long) to avoid floating-point rounding errors. */
typealias Paise = Long

enum class TxnType { DEBIT, CREDIT }

enum class TxnSource { SMS, MANUAL }

enum class Category(val label: String, val isExpense: Boolean, val isWant: Boolean) {
    FOOD("Food", true, true),
    TRAVEL("Travel", true, false),
    SHOPPING("Shopping", true, true),
    BILLS("Bills", true, false),
    HEALTH("Health", true, false),
    ENTERTAINMENT("Entertainment", true, true),
    /** UPI and bank payments to a person (family, friends, the milkman). Counts as spending. */
    PEOPLE("People", true, false),
    OTHER("Other", true, true),
    UNCATEGORISED("Uncategorised", true, true),
    INCOME("Income", false, false),
    /** Money moved between the user's own accounts. Never counted as spend or income. */
    TRANSFER("Own transfer", false, false);

    companion object {
        val expenseChoices = listOf(FOOD, TRAVEL, SHOPPING, BILLS, HEALTH, ENTERTAINMENT, PEOPLE, OTHER)
        val budgetable = listOf(FOOD, TRAVEL, SHOPPING, BILLS, HEALTH, ENTERTAINMENT, PEOPLE, OTHER)
        val userChoices = expenseChoices + listOf(INCOME, TRANSFER)
    }
}

/** What the SMS parser pulls out of one bank message. */
data class ParsedSms(
    val type: TxnType,
    val amount: Paise,
    val accountLast4: String?,
    val merchant: String?,
    val refNo: String?,
    /** Bank account: balance after this transaction. Credit card: available limit left. */
    val balance: Paise?,
    val isRefund: Boolean,
    /** True for credit card messages: the card is tracked as its own account. */
    val isCard: Boolean = false,
    /** "UPI", "Card", "ATM", "NEFT", "IMPS", "Autopay"... shown under the payee name. */
    val channel: String? = null,
)

/** A transaction before it is saved, used by the duplicate and transfer checks. */
data class TxnCandidate(
    val type: TxnType,
    val amount: Paise,
    val accountLast4: String?,
    val refNo: String?,
    val timestamp: Long,
)

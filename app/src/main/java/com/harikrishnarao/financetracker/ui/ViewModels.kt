package com.harikrishnarao.financetracker.ui

import com.harikrishnarao.financetracker.data.HouseholdMember
import com.harikrishnarao.financetracker.data.HouseholdRepository
import com.harikrishnarao.financetracker.data.SharedBill
import com.harikrishnarao.financetracker.data.SharedBillPart
import com.harikrishnarao.financetracker.data.householdShares
import com.harikrishnarao.financetracker.domain.Household
import com.harikrishnarao.financetracker.domain.MemberShare
import com.harikrishnarao.financetracker.domain.MemberTotal
import com.harikrishnarao.financetracker.work.BillSchedule
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harikrishnarao.financetracker.data.AccountEntity
import com.harikrishnarao.financetracker.data.AppTheme
import com.harikrishnarao.financetracker.data.ThemeMode
import com.harikrishnarao.financetracker.data.Bill
import com.harikrishnarao.financetracker.data.DetectedSender
import com.harikrishnarao.financetracker.data.FinanceRepository
import com.harikrishnarao.financetracker.data.Settings
import com.harikrishnarao.financetracker.data.SettingsStore
import com.harikrishnarao.financetracker.data.SmsLogEntry
import com.harikrishnarao.financetracker.data.TrackedSender
import com.harikrishnarao.financetracker.data.TransactionEntity
import com.harikrishnarao.financetracker.data.accountKey
import com.harikrishnarao.financetracker.data.counts
import com.harikrishnarao.financetracker.domain.BudgetEngine
import com.harikrishnarao.financetracker.domain.BudgetSuggestion
import com.harikrishnarao.financetracker.domain.BudgetTxn
import com.harikrishnarao.financetracker.domain.Category
import com.harikrishnarao.financetracker.domain.FrequentPayee
import com.harikrishnarao.financetracker.domain.Paise
import com.harikrishnarao.financetracker.domain.PayeeInsights
import com.harikrishnarao.financetracker.domain.SortByPayee
import com.harikrishnarao.financetracker.domain.SortGroup
import com.harikrishnarao.financetracker.domain.Cycle
import com.harikrishnarao.financetracker.domain.BalTxn
import com.harikrishnarao.financetracker.domain.Balances
import com.harikrishnarao.financetracker.domain.ManualAnchor
import com.harikrishnarao.financetracker.domain.PayCycle
import com.harikrishnarao.financetracker.domain.PayCycleConfig
import com.harikrishnarao.financetracker.domain.PayRule
import java.time.LocalDate
import com.harikrishnarao.financetracker.domain.TxnSource
import com.harikrishnarao.financetracker.domain.TxnType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

private const val STOP_TIMEOUT = 5_000L
private const val DAY_MS = 24 * 60 * 60 * 1000L
const val SYNC_EVERY_MS = 3 * 60 * 60 * 1000L

/** Lookup data shared by every list: payee nicknames and accounts. */
data class Lookups(val payeeNames: Map<String, String> = emptyMap(), val accounts: Map<String, AccountEntity> = emptyMap())

private fun lookups(repo: FinanceRepository): Flow<Lookups> =
    combine(repo.observePayeeNames(), repo.observeAccounts()) { names, accs -> Lookups(names, accs.associateBy { it.key }) }

/** Frequent payees over the last 60 days. */
private fun frequentPayees(repo: FinanceRepository): Flow<List<FrequentPayee>> =
    combine(repo.observeSince(System.currentTimeMillis() - PayeeInsights.LOOKBACK_DAYS * DAY_MS), repo.observePayeeNames()) { txns, names ->
        PayeeInsights.find(txns.toPayeeTxns(names))
    }

// ---------------- Root (theme, parser upgrade) ----------------

class RootViewModel(store: SettingsStore, repo: FinanceRepository) : ViewModel() {
    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // After an update with better SMS rules, rebuild SMS transactions once.
        viewModelScope.launch { runCatching { repo.ensureParserUpToDate(); repo.resortUncategorised() } }
    }
}

// ---------------- Quick add (centre + button) ----------------

class QuickAddViewModel(private val repo: FinanceRepository) : ViewModel() {
    fun add(amount: Paise, type: TxnType, category: Category, note: String) =
        viewModelScope.launch { repo.addManual(amount, type, category, note, System.currentTimeMillis()) }
}

// ---------------- Onboarding ----------------

class OnboardingViewModel(private val repo: FinanceRepository, private val store: SettingsStore) : ViewModel() {
    data class State(
        val scanning: Boolean = false,
        val senders: List<DetectedSender>? = null,
        val chosen: Set<String> = emptySet(),
        val importing: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    fun setName(name: String) = viewModelScope.launch { store.setUserName(name) }

    fun scan() = viewModelScope.launch {
        _state.update { it.copy(scanning = true) }
        val found = repo.detectBankSenders()
        _state.update { s -> s.copy(scanning = false, senders = found, chosen = found.filter { it.known }.map { it.code }.toSet()) }
    }

    fun toggle(code: String) = _state.update { s ->
        s.copy(chosen = if (code in s.chosen) s.chosen - code else s.chosen + code)
    }

    fun finish() = viewModelScope.launch {
        val s = _state.value
        _state.update { it.copy(importing = true) }
        repo.saveSenders(s.senders.orEmpty(), s.chosen)
        if (s.chosen.isNotEmpty()) {
            store.setSmsEnabled(true)
            runCatching { repo.syncSms() } // import first, so Home opens with data
        }
        store.setParserVersion(com.harikrishnarao.financetracker.sms.SmsParser.VERSION)
        store.setOnboardingDone(smsEnabled = s.chosen.isNotEmpty())
    }

    fun skipSms() = viewModelScope.launch { store.setOnboardingDone(smsEnabled = false) }
}

// ---------------- Home ----------------

enum class Period(val label: String) {
    PAY_CYCLE("This Pay Cycle"), THIS_MONTH("This Month"), LAST_MONTH("Last Month"), LAST_3_MONTHS("Last 3 Months"),
}

data class ChecklistItem(val id: String, val title: String, val done: Boolean)

/** One account on the "Your money" card. */
data class AccountMoney(
    val key: String,
    val label: String,
    val isCard: Boolean,
    /** Bank account: balance now. Card: amount owed now. Null = not known yet. */
    val now: Paise?,
    /** Same, at the start of the period shown (salary day for a pay cycle). */
    val opening: Paise?,
    val note: String,
    /** Card SMS show an available limit, but the card's total limit is not set yet. */
    val needsLimit: Boolean = false,
)

/** Turns all transactions + accounts into running balances (see [Balances]). */
fun accountMoney(all: List<TransactionEntity>, accounts: List<AccountEntity>, periodStart: Long, periodEnd: Long): List<AccountMoney> {
    val now = System.currentTimeMillis()
    val byAccount = all.filter { it.counts }.groupBy { it.accountKey }
    return accounts.map { a ->
        val txns = byAccount[a.key].orEmpty().map { BalTxn(it.id, it.type, it.amount, it.timestamp, it.balance) }
        val manual = if (a.anchorBalance != null && a.anchorAt != null) ManualAnchor(a.anchorBalance, a.anchorAt) else null
        val limit = if (a.isCard) a.creditLimit else null
        val bal = Balances.current(txns, a.isCard, manual, limit)
        val shown = bal?.let { if (periodEnd < now) Balances.at(periodEnd, it.amount, txns, a.isCard) else it.amount }
        val label = a.nickname?.takeIf { it.isNotBlank() } ?: "${shortBank(a.bankName)} ${if (a.isCard) "Credit card" else "A/c"} ··${a.last4}"
        // Newest available limit printed in a card SMS.
        val available = if (a.isCard) txns.filter { it.smsBalance != null }.maxByOrNull { it.timestamp }?.smsBalance else null
        val needsLimit = a.isCard && limit == null && available != null
        val note = when {
            needsLimit && bal == null -> "Available limit ${Format.rupees(available!!)}. Tap to set the card's total limit"
            needsLimit -> "From the amount you entered. Tap to set the total limit to track it from SMS"
            bal == null && a.isCard -> "Tap to enter what you owe now"
            a.isCard && bal != null && bal.fromSms ->"Limit ${Format.rupees(limit!!)} · available ${Format.rupees(available!!)} (SMS ${Format.dateTime(bal.asOf)})"
            bal == null -> "Tap to enter today's balance (ICICI UPI SMS don't show it)"
            bal.fromSms && bal.txnsAfterAnchor == 0 -> "As per bank SMS, ${Format.dateTime(bal.asOf)}"
            bal.fromSms -> "Bank SMS balance + ${bal.txnsAfterAnchor} later transaction(s)"
            else -> "From the amount you entered + ${bal.txnsAfterAnchor} transaction(s) since"
        }
        AccountMoney(a.key, label, a.isCard, shown, bal?.let { Balances.at(periodStart, it.amount, txns, a.isCard) }, note, needsLimit)
    }
}

class HomeViewModel(private val repo: FinanceRepository, private val store: SettingsStore, private val appContext: Context) : ViewModel() {
    data class State(
        val name: String = "",
        val period: Period = Period.THIS_MONTH,
        val spending: Paise = 0,
        val income: Paise = 0,
        val budget: Paise = 0,
        val budgetSpent: Paise = 0,
        val budgetLabel: String = "Budget this month",
        val recent: List<UiTxn> = emptyList(),
        val syncText: String? = null,
        val checklist: List<ChecklistItem> = emptyList(),
        val showChecklist: Boolean = false,
        val toReview: Int = 0,
        val payCycleSet: Boolean = false,
        /** e.g. "30 Nov – 30 Dec" for a pay cycle. */
        val rangeLabel: String? = null,
        val daysToSalary: Long? = null,
        val nextPayday: String? = null,
        val money: List<AccountMoney> = emptyList(),
    ) {
        val net: Paise get() = income - spending
        /** What can be spent per day until the next salary and still end at zero. */
        val perDay: Paise? get() = daysToSalary?.takeIf { it > 0 && net > 0 }?.let { net / it }
        private val banks get() = money.filter { !it.isCard && it.now != null }
        /** Total in bank accounts whose balance is known (null if none known). */
        val bankNow: Paise? get() = banks.takeIf { it.isNotEmpty() }?.sumOf { it.now!! }
        val bankOpening: Paise? get() = banks.takeIf { it.isNotEmpty() }?.sumOf { it.opening ?: it.now!! }
        val cardOwed: Paise? get() = money.filter { it.isCard && it.now != null }.takeIf { it.isNotEmpty() }?.sumOf { it.now!! }
    }

    /** null = automatic: the pay cycle when one is set, otherwise this month. */
    private val period = MutableStateFlow<Period?>(null)
    private val batteryOk = MutableStateFlow(isBatteryUnrestricted())

    private val zone get() = java.time.ZoneId.systemDefault()
    private fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun range(p: Period, cycle: Cycle?): Pair<Long, Long> {
        val now = YearMonth.now()
        return when (p) {
            Period.PAY_CYCLE -> if (cycle == null) range(Period.THIS_MONTH, null) else ms(cycle.start) to ms(cycle.nextPayday)
            Period.THIS_MONTH -> repo.startOf(now) to repo.startOf(now.plusMonths(1))
            Period.LAST_MONTH -> repo.startOf(now.minusMonths(1)) to repo.startOf(now)
            Period.LAST_3_MONTHS -> repo.startOf(now.minusMonths(2)) to repo.startOf(now.plusMonths(1))
        }
    }

    private data class Extra(val limits: Map<Category, Paise>, val billCount: Int, val accounts: List<AccountEntity>, val payees: List<FrequentPayee>)

    private val extra: Flow<Extra> = combine(repo.observeLimits(), repo.observeBills(), repo.observeAccounts(), frequentPayees(repo)) { l, b, a, p ->
        Extra(l.associate { it.category to it.limit }, b.size, a, p)
    }

    val state: StateFlow<State> = combine(
        combine(period, batteryOk) { p, ok -> p to ok },
        repo.observeSince(0L),
        store.settings,
        extra,
        lookups(repo),
    ) { (chosen, battery), all, s, e, look ->
        val today = LocalDate.now()
        val cycle = PayCycle.current(today, s.payCycle)
        val p = chosen ?: if (cycle != null) Period.PAY_CYCLE else Period.THIS_MONTH
        val (from, to) = range(p, cycle)
        val txns = all.filter { it.timestamp in from until to }
        // The budget always follows the current pay cycle when one is set, otherwise the month.
        val (bFrom, bTo) = range(if (cycle != null) Period.PAY_CYCLE else Period.THIS_MONTH, cycle)
        val budgetTxns = all.filter { it.timestamp in bFrom until bTo }
        val money = accountMoney(all, e.accounts, from, to)
        val checklist = listOf(
            ChecklistItem("paycycle", "Set your salary date (pay cycle)", s.payCycle.isSet),
            ChecklistItem("balances", "Enter your account balances", money.none { it.now == null }),
            ChecklistItem("ownname", "Add the name on your bank account", s.bankName.isNotBlank()),
            ChecklistItem("budget", "Set your budget", e.limits.isNotEmpty()),
            ChecklistItem("bills", "Add recurring bills", e.billCount > 0),
            ChecklistItem("payees", "Sort your frequent payees", e.payees.none { it.needsAttention }),
            ChecklistItem("battery", "Allow background SMS check", battery || !s.smsEnabled),
        )
        val isCycle = p == Period.PAY_CYCLE && cycle != null
        State(
            name = s.userName,
            period = p,
            spending = spendByCategory(txns).values.sum(),
            income = incomeOf(txns),
            budget = e.limits.values.sum(),
            budgetSpent = spendByCategory(budgetTxns).values.sum(),
            budgetLabel = if (cycle != null) "Budget this pay cycle" else "Budget this month",
            recent = txns.take(8).map { it.toUi(look.payeeNames, look.accounts) },
            syncText = syncText(s),
            checklist = checklist,
            showChecklist = !s.checklistDismissed && checklist.any { !it.done },
            toReview = txns.count { it.possibleDuplicate || it.category == Category.UNCATEGORISED },
            payCycleSet = cycle != null,
            rangeLabel = if (isCycle) "${Format.dayMonth(cycle!!.start)} – ${Format.dayMonth(cycle.lastDay)}" else null,
            daysToSalary = if (isCycle) cycle!!.daysLeft(today) else null,
            nextPayday = if (isCycle) Format.weekdayDayMonth(cycle!!.nextPayday) else null,
            money = money,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), State())

    fun setPeriod(p: Period) { period.value = p }
    fun setBalance(key: String, amount: Paise?) = viewModelScope.launch { repo.setAccountBalance(key, amount) }
    fun setCreditLimit(key: String, limit: Paise?) = viewModelScope.launch { repo.setCreditLimit(key, limit) }
    fun dismissChecklist() = viewModelScope.launch { store.setChecklistDismissed(true) }
    fun refreshBattery() { batteryOk.value = isBatteryUnrestricted() }

    private fun isBatteryUnrestricted(): Boolean =
        (appContext.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(appContext.packageName)
}

fun syncText(s: Settings): String? = when {
    !s.smsEnabled -> null
    s.lastSyncAt == 0L -> "SMS not checked yet"
    else -> "SMS checked ${Format.time(s.lastSyncAt)}"
}

// ---------------- Spends ----------------

enum class TypeFilter(val label: String) { ALL("All"), SPENT("Spent"), RECEIVED("Received"), TO_SORT("To sort"), DUPLICATES("Possible duplicates") }

/** Account choice in the dropdown: null key = all accounts, CASH = manual entries. */
data class AccountChoice(val key: String?, val label: String, val isCard: Boolean = false) {
    companion object {
        val ALL = AccountChoice(null, "All accounts")
        val CASH = AccountChoice("cash", "Cash (added by you)")
    }
}

/** A payee group on the "To sort" view, with its transactions for the edit dialog. */
data class SortGroupUi(val group: SortGroup, val items: List<UiTxn>)

data class Statement(
    val moneyIn: Paise,
    val moneyOut: Paise,
    val lastBalance: Paise?,
    val lastBalanceAt: Long?,
    val isCard: Boolean,
    val count: Int,
    /** Part of money out that went to your own accounts or card bill. */
    val transfersOut: Paise = 0,
)

class SpendsViewModel(private val repo: FinanceRepository, store: SettingsStore) : ViewModel() {
    data class Filters(
        val month: YearMonth = YearMonth.now(),
        val account: AccountChoice = AccountChoice.ALL,
        val type: TypeFilter = TypeFilter.ALL,
        val category: Category? = null,
        val query: String = "",
    )

    data class State(
        val filters: Filters = Filters(),
        val items: List<UiTxn> = emptyList(),
        val accounts: List<AccountChoice> = listOf(AccountChoice.ALL),
        val statement: Statement? = null,
        val duplicates: Int = 0,
        val toSort: Int = 0,
        val suggestions: List<FrequentPayee> = emptyList(),
        /** "To sort" filter: payments grouped by payee, sorted with one tap each. */
        val sortGroups: List<SortGroupUi> = emptyList(),
        val syncing: Boolean = false,
        val syncStatus: String? = null,
        val smsEnabled: Boolean = false,
        val message: String? = null,
    )

    private val filters = MutableStateFlow(Filters())
    private val syncing = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthTxns = filters.map { it.month }.flatMapLatestDistinct { repo.observeMonth(it) }

    val state: StateFlow<State> = combine(
        combine(filters, monthTxns) { f, t -> f to t },
        lookups(repo),
        frequentPayees(repo),
        combine(syncing, message) { a, b -> a to b },
        store.settings,
    ) { (f, txns), look, payees, (sync, msg), s ->
        val accountChoices = buildList {
            add(AccountChoice.ALL)
            look.accounts.values.forEach { a ->
                add(AccountChoice(a.key, a.nickname?.takeIf { it.isNotBlank() }
                    ?: "${shortBank(a.bankName)} ${if (a.isCard) "Credit card" else "A/c"} ··${a.last4}", a.isCard))
            }
            if (txns.any { it.source == TxnSource.MANUAL }) add(AccountChoice.CASH)
        }
        val byAccount = when (f.account.key) {
            null -> txns
            AccountChoice.CASH.key -> txns.filter { it.source == TxnSource.MANUAL }
            else -> txns.filter { it.accountKey == f.account.key }
        }
        val q = f.query.trim().lowercase()
        val shown = byAccount
            .filter { t ->
                when (f.type) {
                    TypeFilter.ALL -> true
                    TypeFilter.SPENT -> t.type == TxnType.DEBIT
                    TypeFilter.RECEIVED -> t.type == TxnType.CREDIT
                    TypeFilter.TO_SORT -> t.category == Category.UNCATEGORISED
                    TypeFilter.DUPLICATES -> t.possibleDuplicate
                }
            }
            .filter { f.category == null || it.category == f.category }
            .map { it.toUi(look.payeeNames, look.accounts) }
            .filter { u ->
                q.isEmpty() || u.title.lowercase().contains(q) || (u.t.note?.lowercase()?.contains(q) == true) ||
                    (u.t.amount / 100).toString().startsWith(q) || u.subtitle.lowercase().contains(q)
            }
        State(
            filters = f,
            items = shown,
            accounts = accountChoices,
            statement = if (f.account.key == null) null else statementOf(byAccount, f.account.isCard),
            duplicates = txns.count { it.possibleDuplicate },
            toSort = txns.count { it.category == Category.UNCATEGORISED && it.counts },
            suggestions = payees.filter { it.needsAttention }.take(3),
            sortGroups = if (f.type != TypeFilter.TO_SORT) emptyList() else {
                val toSort = shown.filter { it.t.counts }
                val byId = toSort.associateBy { it.t.id }
                SortByPayee.group(toSort.toSortItems()).map { g -> SortGroupUi(g, g.ids.mapNotNull(byId::get)) }
            },
            syncing = sync,
            syncStatus = syncStatus(s),
            smsEnabled = s.smsEnabled,
            message = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), State())

    private fun statementOf(txns: List<TransactionEntity>, isCard: Boolean): Statement {
        val counted = txns.filter { it.counts }
        val withBal = txns.filter { it.balance != null }.maxByOrNull { it.timestamp }
        return Statement(
            moneyIn = counted.filter { it.type == TxnType.CREDIT }.sumOf { it.amount },
            moneyOut = counted.filter { it.type == TxnType.DEBIT }.sumOf { it.amount },
            lastBalance = withBal?.balance,
            lastBalanceAt = withBal?.timestamp,
            isCard = isCard,
            count = counted.size,
            transfersOut = counted.filter { it.type == TxnType.DEBIT && it.category == Category.TRANSFER }.sumOf { it.amount },
        )
    }

    private fun syncStatus(s: Settings): String? {
        if (!s.smsEnabled) return null
        if (s.lastSyncAt == 0L) return "Bank SMS not checked yet. Tap Sync now."
        val next = Format.time(s.lastSyncAt + SYNC_EVERY_MS)
        val found = if (s.lastSyncAdded == 0L) "no new transactions" else "${s.lastSyncAdded} new transaction(s)"
        val skipped = if (s.lastSyncSkipped.isBlank()) "" else "\nSkipped: ${s.lastSyncSkipped}"
        return "Last checked ${Format.dateTime(s.lastSyncAt)}: ${s.lastSyncRead} bank SMS, $found.$skipped\nNext automatic check around $next."
    }

    fun update(change: (Filters) -> Filters) = filters.update(change)
    fun previousMonth() = filters.update { it.copy(month = it.month.minusMonths(1)) }
    fun nextMonth() = filters.update { if (it.month < YearMonth.now()) it.copy(month = it.month.plusMonths(1)) else it }
    fun clearMessage() { message.value = null }

    fun syncNow() = viewModelScope.launch {
        syncing.value = true
        val r = runCatching { repo.syncSms() }.getOrNull()
        syncing.value = false
        message.value = when {
            r == null -> "Could not read SMS. Check that SMS permission is allowed."
            r.added == 0 -> "Up to date. No new bank transactions."
            else -> "Added ${r.added} new transaction(s)."
        }
    }

    fun recategorise(t: TransactionEntity, c: Category, applyToMerchant: Boolean) =
        viewModelScope.launch { repo.recategorise(t, c, applyToMerchant) }

    fun renamePayee(key: String, name: String) = viewModelScope.launch { repo.renamePayee(key, name) }

    fun applySuggestion(p: FrequentPayee, category: Category) =
        viewModelScope.launch { repo.applyCategoryToPayee(p.key, category) }

    /** Sorts every payment in the group; for a named payee the choice is remembered for new SMS too. */
    fun sortGroup(g: SortGroup, category: Category) = viewModelScope.launch {
        if (g.key != null) repo.applyCategoryToPayee(g.key, category, g.type, g.ids)
        else repo.setCategory(g.ids, category)
        message.value = "Sorted ${g.count} payment(s) as ${category.label}."
    }

    fun delete(t: TransactionEntity) = viewModelScope.launch { repo.deleteTransaction(t) }
    fun keep(t: TransactionEntity) = viewModelScope.launch { repo.keepTransaction(t) }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun <T, R> Flow<T>.flatMapLatestDistinct(transform: (T) -> Flow<R>): Flow<R> =
    distinctUntilChanged().flatMapLatest(transform)

// ---------------- Analysis (spending breakdown + smart budget) ----------------

class AnalysisViewModel(private val repo: FinanceRepository, private val store: SettingsStore) : ViewModel() {
    /** Spend from one account or card in a category (or overall). */
    data class Source(val label: String, val amount: Paise)

    data class State(
        val periodLabel: String = "",
        val canNext: Boolean = false,
        val isPayCycle: Boolean = false,
        val account: AccountChoice = AccountChoice.ALL,
        val accounts: List<AccountChoice> = listOf(AccountChoice.ALL),
        val byCategory: List<Pair<Category, Paise>> = emptyList(),
        /** For each category, where the money came from (largest first). */
        val categorySources: Map<Category, List<Source>> = emptyMap(),
        /** Overall: how much was paid from each account, card and cash. */
        val paidFrom: List<Source> = emptyList(),
        val totalSpent: Paise = 0,
        val income: Paise = 0,
        val topPayees: List<FrequentPayee> = emptyList(),
        val suggestion: BudgetSuggestion? = null,
        val limits: Map<Category, Paise> = emptyMap(),
        val spentThisMonth: Map<Category, Paise> = emptyMap(),
        /** For budget pace: days gone and total days of the current budget period. */
        val budgetDay: Int = 1,
        val budgetDays: Int = 30,
        val budgetTitle: String = "This month's limits",
    )

    /** Any day inside the period being shown; moving it moves the whole period. */
    private val anchor = MutableStateFlow(LocalDate.now())
    private val account = MutableStateFlow(AccountChoice.ALL)
    private val suggestion = MutableStateFlow<BudgetSuggestion?>(null)

    private val zone get() = java.time.ZoneId.systemDefault()
    private fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Period containing [day]: its pay cycle when one is set, otherwise its calendar month. */
    private fun periodOf(day: LocalDate, cfg: PayCycleConfig): Pair<LocalDate, LocalDate> {
        val c = PayCycle.current(day, cfg)
        if (c != null) return c.start to c.nextPayday
        val m = YearMonth.from(day)
        return m.atDay(1) to m.plusMonths(1).atDay(1)
    }

    val state: StateFlow<State> = combine(
        combine(anchor, account, suggestion) { a, acc, sug -> Triple(a, acc, sug) },
        repo.observeSince(0L),
        store.settings.map { it.payCycle }.distinctUntilChanged(),
        combine(repo.observeLimits(), frequentPayees(repo)) { l, p -> l to p },
        lookups(repo),
    ) { (day, acc, sug), all, cfg, (limits, payees), look ->
        val today = LocalDate.now()
        val (start, end) = periodOf(day, cfg)
        val inPeriod = all.filter { it.timestamp >= ms(start) && it.timestamp < ms(end) }
        val txns = when (acc.key) {
            null -> inPeriod
            AccountChoice.CASH.key -> inPeriod.filter { it.source == TxnSource.MANUAL }
            else -> inPeriod.filter { it.accountKey == acc.key }
        }
        val byCat = spendByCategory(txns)

        fun sourceOf(t: TransactionEntity) = t.toUi(look.payeeNames, look.accounts).accountLabel ?: "Other"
        val spends = txns.filter { it.counts && it.category.isExpense && it.type == TxnType.DEBIT }
        val sources = spends.groupBy { it.category }.mapValues { (_, l) ->
            l.groupBy(::sourceOf).map { (k, v) -> Source(k, v.sumOf { it.amount }) }.sortedByDescending { it.amount }
        }
        val paidFrom = spends.groupBy(::sourceOf).map { (k, v) -> Source(k, v.sumOf { it.amount }) }.sortedByDescending { it.amount }

        val (bStart, bEnd) = periodOf(today, cfg)
        val budgetTxns = all.filter { it.timestamp >= ms(bStart) && it.timestamp < ms(bEnd) }
        val isCycle = cfg.isSet
        val label = if (isCycle) "${Format.dayMonth(start)} – ${Format.dayMonth(end.minusDays(1))}"
            else YearMonth.from(start).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.ENGLISH))

        State(
            periodLabel = label,
            canNext = end <= today,
            isPayCycle = isCycle,
            account = acc,
            accounts = buildList {
                add(AccountChoice.ALL)
                look.accounts.values.forEach { a ->
                    add(AccountChoice(a.key, a.nickname?.takeIf { it.isNotBlank() }
                        ?: "${shortBank(a.bankName)} ${if (a.isCard) "Credit card" else "A/c"} ··${a.last4}", a.isCard))
                }
                add(AccountChoice.CASH)
            },
            byCategory = byCat.entries.sortedByDescending { it.value }.map { it.key to it.value },
            categorySources = sources,
            paidFrom = paidFrom,
            totalSpent = byCat.values.sum(),
            income = incomeOf(txns),
            topPayees = payees.sortedByDescending { it.totalAmount }.take(5),
            suggestion = sug,
            limits = limits.associate { it.category to it.limit },
            spentThisMonth = spendByCategory(budgetTxns),
            budgetDay = (java.time.temporal.ChronoUnit.DAYS.between(bStart, today) + 1).toInt(),
            budgetDays = java.time.temporal.ChronoUnit.DAYS.between(bStart, bEnd).toInt().coerceAtLeast(1),
            budgetTitle = if (isCycle) "This pay cycle's limits" else "This month's limits",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), State())

    fun previousPeriod() = viewModelScope.launch {
        val cfg = store.current().payCycle
        anchor.update { d -> periodOf(d, cfg).first.minusDays(1) }
    }
    fun nextPeriod() = viewModelScope.launch {
        val cfg = store.current().payCycle
        anchor.update { d -> periodOf(d, cfg).second.let { if (it <= LocalDate.now()) it else d } }
    }
    fun setAccount(a: AccountChoice) { account.value = a }

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        val now = YearMonth.now()
        val history = mutableListOf<BudgetTxn>()
        val incomes = mutableListOf<Paise>()
        for (i in 0 until BudgetEngine.HISTORY_MONTHS) {
            val txns = repo.monthTransactions(now.minusMonths(i + 1L)).filter { it.counts }
            incomes += incomeOf(txns)
            txns.filter { it.category.isExpense }.forEach { t ->
                if (t.type == TxnType.DEBIT) history += BudgetTxn(t.category, t.amount, i)
                else if (t.isRefund) history += BudgetTxn(t.category, t.amount, i, isRefund = true)
            }
        }
        val override = store.current().incomeOverride.takeIf { it > 0 }
        suggestion.value = BudgetEngine.suggest(history, incomes, override)
    }

    fun setIncome(paise: Paise) = viewModelScope.launch {
        store.setIncomeOverride(paise)
        refresh()
    }

    fun applySuggestion() = viewModelScope.launch {
        val s = suggestion.value ?: return@launch
        repo.applyLimits(s.advice.associate { it.category to it.suggestedLimit })
    }

    fun setLimit(category: Category, paise: Paise) = viewModelScope.launch {
        val current = state.value.limits.toMutableMap()
        if (paise > 0) current[category] = paise else current.remove(category)
        repo.applyLimits(current)
    }
}

// ---------------- Bills ----------------

class BillsViewModel(private val repo: FinanceRepository) : ViewModel() {
    val bills: StateFlow<List<Bill>> = repo.observeBills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    fun save(bill: Bill) = viewModelScope.launch { repo.saveBill(bill) }
    fun delete(bill: Bill) = viewModelScope.launch { repo.deleteBill(bill.id) }
    fun toggleReminder(bill: Bill) = viewModelScope.launch { repo.saveBill(bill.copy(reminderOn = !bill.reminderOn)) }
    fun markPaid(bill: Bill) = viewModelScope.launch { repo.saveBill(bill.copy(lastPaidMonth = YearMonth.now().toString())) }
    fun markUnpaid(bill: Bill) = viewModelScope.launch { repo.saveBill(bill.copy(lastPaidMonth = null)) }
}

// ---------------- Settings ----------------

class SettingsViewModel(private val repo: FinanceRepository, private val store: SettingsStore) : ViewModel() {
    val settings: StateFlow<Settings> = store.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), Settings())
    val senders: StateFlow<List<TrackedSender>> = repo.observeSenders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())
    val accounts: StateFlow<List<AccountEntity>> = repo.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy

    fun setTheme(t: AppTheme) = viewModelScope.launch { store.setTheme(t) }
    fun setThemeMode(m: ThemeMode) = viewModelScope.launch { store.setThemeMode(m) }
    fun setPayRule(rule: PayRule, day: Int) = viewModelScope.launch { store.setPayRule(rule, day); store.setActualPayday(null) }
    fun setActualPayday(day: LocalDate?) = viewModelScope.launch { store.setActualPayday(day) }
    fun setName(n: String) = viewModelScope.launch { store.setUserName(n) }
    fun setAccountBalance(a: AccountEntity, amount: Paise?) = viewModelScope.launch { repo.setAccountBalance(a.key, amount) }
    fun setCreditLimit(a: AccountEntity, limit: Paise?) = viewModelScope.launch { repo.setCreditLimit(a.key, limit) }

    /** Saves the name on your bank account and marks earlier transfers to that name as own transfers. */
    fun setBankName(n: String) = viewModelScope.launch {
        val changed = repo.setBankAccountName(n)
        _busy.value = if (changed > 0) "Marked $changed earlier payment(s) to your own name as own transfers." else null
        if (changed > 0) { kotlinx.coroutines.delay(4000); _busy.value = null }
    }
    fun setSenderTracked(s: TrackedSender, on: Boolean) = viewModelScope.launch { repo.setSenderTracked(s, on) }
    fun renameAccount(a: AccountEntity, name: String) = viewModelScope.launch { repo.renameAccount(a.key, name) }
    fun setAccountIsCard(a: AccountEntity, isCard: Boolean) = viewModelScope.launch { repo.setAccountIsCard(a.key, isCard) }

    /** Find banks again (e.g. a new account) and read the last 90 days for them. */
    fun rescanBanks() = viewModelScope.launch {
        _busy.value = "Looking for bank SMS..."
        val existing = senders.value
        val found = repo.detectBankSenders()
        val chosen = found.filter { f -> existing.firstOrNull { it.code == f.code }?.tracked ?: f.known }.map { it.code }.toSet() +
            existing.filter { it.tracked }.map { it.code }
        repo.saveSenders(found.filter { f -> existing.none { it.code == f.code } }, chosen)
        store.setSmsEnabled(true)
        repo.rescan()
        _busy.value = null
    }

    /** Start over: re-import SMS transactions with the current rules (manual entries and rules are kept). */
    fun rebuild() = viewModelScope.launch {
        _busy.value = "Rebuilding from SMS..."
        runCatching { repo.rebuildFromSms() }
        _busy.value = null
    }
}

// ---------------- SMS activity ----------------

class SmsActivityViewModel(repo: FinanceRepository) : ViewModel() {
    val log: StateFlow<List<SmsLogEntry>?> = repo.observeSmsLog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)
}

// ---------------- Family (household) bills ----------------

/** One shared bill with this month's shares, for the Family tab. */
data class FamilyBillUi(
    val bill: SharedBill,
    val parts: List<SharedBillPart>,
    val shares: List<MemberShare>,
    val nextDue: LocalDate,
) {
    val settled: Boolean get() = Household.isSettled(shares)
}

class FamilyViewModel(private val household: HouseholdRepository, store: SettingsStore) : ViewModel() {
    data class State(
        val loaded: Boolean = false,
        val householdName: String = "",
        val userName: String = "",
        val members: List<HouseholdMember> = emptyList(),
        val bills: List<FamilyBillUi> = emptyList(),
        val totals: Map<Long, MemberTotal> = emptyMap(),
        val monthLabel: String = "",
    ) {
        val hasHousehold: Boolean get() = householdName.isNotBlank() && members.isNotEmpty()
        val pendingTotal: Paise get() = totals.values.sumOf { it.pending }
        fun name(id: Long): String = members.firstOrNull { it.id == id }?.name ?: "Removed member"
    }

    private val month = YearMonth.now()

    val state: StateFlow<State> = combine(
        store.settings,
        household.observeMembers(),
        household.observeBills(),
        household.observeParts(),
        household.observePayments(month),
    ) { s, members, bills, parts, payments ->
        val today = LocalDate.now()
        val shares = householdShares(bills, parts, payments)
        val byBill = shares.groupBy { it.billId }
        val partsByBill = parts.groupBy { it.billId }
        State(
            loaded = true,
            householdName = s.householdName,
            userName = s.userName,
            members = members,
            bills = bills.map { b ->
                val sh = byBill[b.id].orEmpty()
                FamilyBillUi(b, partsByBill[b.id].orEmpty(), sh, BillSchedule.nextDueDate(b.dueDay, today, Household.isSettled(sh)))
            }.sortedWith(compareBy<FamilyBillUi> { it.settled }.thenBy { it.nextDue }),
            totals = Household.totals(shares),
            monthLabel = month.format(java.time.format.DateTimeFormatter.ofPattern("MMMM", java.util.Locale.ENGLISH)),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), State())

    fun create(name: String, yourName: String) = viewModelScope.launch { household.createHousehold(name, yourName) }
    fun renameHousehold(name: String) = viewModelScope.launch { household.renameHousehold(name) }
    fun saveMember(m: HouseholdMember) = viewModelScope.launch { household.saveMember(m) }
    fun deleteMember(m: HouseholdMember) = viewModelScope.launch { household.deleteMember(m) }
    fun saveBill(b: SharedBill, parts: List<SharedBillPart>) = viewModelScope.launch { household.saveBill(b, parts) }
    fun deleteBill(id: Long) = viewModelScope.launch { household.deleteBill(id) }
    fun setPaid(billId: Long, memberId: Long, paid: Paise) = viewModelScope.launch { household.setPaid(billId, memberId, month, paid) }
}

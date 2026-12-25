package com.harikrishnarao.financetracker.data

import com.harikrishnarao.financetracker.domain.Household
import com.harikrishnarao.financetracker.domain.MemberShare
import com.harikrishnarao.financetracker.domain.Paise
import java.time.YearMonth

/** Each member's share of each bill in a month, with what they paid (see [Household]). */
fun householdShares(bills: List<SharedBill>, parts: List<SharedBillPart>, payments: List<SharePayment>): List<MemberShare> {
    val partsByBill = parts.groupBy { it.billId }
    val paid = payments.associate { (it.billId to it.memberId) to it.paid }
    return bills.flatMap { b ->
        val billParts = partsByBill[b.id].orEmpty()
        Household.shares(b.amount, b.splitRule, billParts.toSplitParts(), b.payerId).map { (memberId, share) ->
            MemberShare(b.id, memberId, share, paid[b.id to memberId] ?: 0L)
        }
    }
}

/**
 * Family bills on this phone: members, shared bills and who paid what each month.
 * (Syncing between family phones comes later; then this is where the cloud plugs in.)
 */
class HouseholdRepository(private val db: AppDatabase, private val settings: SettingsStore) {
    private val dao get() = db.household()

    fun observeMembers() = dao.observeMembers()
    fun observeBills() = dao.observeBills()
    fun observeParts() = dao.observeParts()
    fun observePayments(month: YearMonth) = dao.observePayments(month.toString())

    /** Creates the household with you as its admin. */
    suspend fun createHousehold(name: String, yourName: String) {
        settings.setHouseholdName(name.trim().take(30).ifBlank { "Home" })
        if (dao.members().none { it.isSelf }) {
            dao.upsertMember(HouseholdMember(name = yourName.trim().take(30).ifBlank { "Me" }, isAdmin = true, isSelf = true))
        }
    }

    suspend fun renameHousehold(name: String) = settings.setHouseholdName(name.trim().take(30).ifBlank { "Home" })

    suspend fun saveMember(m: HouseholdMember) = dao.upsertMember(m.copy(name = m.name.trim().take(30)))

    /** You can't remove yourself; anyone else is taken out of every bill too. */
    suspend fun deleteMember(m: HouseholdMember) { if (!m.isSelf) dao.deleteMember(m.id) }

    suspend fun saveBill(b: SharedBill, parts: List<SharedBillPart>) = dao.saveBill(b.copy(name = b.name.trim().take(30)), parts)
    suspend fun deleteBill(id: Long) = dao.deleteBill(id)

    /** What [memberId] has paid towards a bill this month; 0 clears it. */
    suspend fun setPaid(billId: Long, memberId: Long, month: YearMonth, paid: Paise) {
        if (paid <= 0) dao.deletePayment(billId, memberId, month.toString())
        else dao.upsertPayment(SharePayment(billId, memberId, month.toString(), paid, System.currentTimeMillis()))
    }

    suspend fun members() = dao.members()
    suspend fun bills() = dao.bills()
    suspend fun shares(month: YearMonth): List<MemberShare> = householdShares(dao.bills(), dao.parts(), dao.payments(month.toString()))
}

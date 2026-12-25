package com.harikrishnarao.financetracker.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.harikrishnarao.financetracker.domain.Paise
import com.harikrishnarao.financetracker.domain.SplitPart
import com.harikrishnarao.financetracker.domain.SplitRule
import kotlinx.coroutines.flow.Flow

// Family (household) data, added in database v5. For now it lives only on this phone;
// syncing it between family phones (Firebase) comes later.

/** A family member. The admin (you) adds bills and marks payments, also for members without the app. */
@Entity(tableName = "household_members")
data class HouseholdMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "0") val isAdmin: Boolean = false,
    /** The phone's owner. */
    @ColumnInfo(defaultValue = "0") val isSelf: Boolean = false,
)

/** A bill shared by the family, e.g. streaming ₹649 split between four. */
@Entity(tableName = "shared_bills")
data class SharedBill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Paise,
    /** Day of month the bill is due (1..31; clamped to the month's last day). */
    val dueDay: Int,
    val splitRule: SplitRule,
    /** For [SplitRule.ONE_PAYS]: who pays. */
    val payerId: Long? = null,
    @ColumnInfo(defaultValue = "1") val reminderOn: Boolean = true,
    @ColumnInfo(defaultValue = "3") val remindDaysBefore: Int = 3,
)

/** A member taking part in a bill, with their amount (paise) or percentage (basis points). */
@Entity(tableName = "shared_bill_parts", primaryKeys = ["billId", "memberId"])
data class SharedBillPart(
    val billId: Long,
    val memberId: Long,
    @ColumnInfo(defaultValue = "0") val value: Long = 0,
)

/** What a member paid towards a bill in one month ("2026-12"). */
@Entity(tableName = "share_payments", primaryKeys = ["billId", "memberId", "month"])
data class SharePayment(
    val billId: Long,
    val memberId: Long,
    val month: String,
    val paid: Paise,
    /** When it was marked, for the record. */
    val markedAt: Long,
)

fun List<SharedBillPart>.toSplitParts() = map { SplitPart(it.memberId, it.value) }

@Dao
interface HouseholdDao {
    @Query("SELECT * FROM household_members ORDER BY isSelf DESC, id")
    fun observeMembers(): Flow<List<HouseholdMember>>

    @Query("SELECT * FROM household_members ORDER BY isSelf DESC, id")
    suspend fun members(): List<HouseholdMember>

    @Upsert
    suspend fun upsertMember(m: HouseholdMember): Long

    @Query("SELECT * FROM shared_bills ORDER BY dueDay, id")
    fun observeBills(): Flow<List<SharedBill>>

    @Query("SELECT * FROM shared_bills")
    suspend fun bills(): List<SharedBill>

    @Insert
    suspend fun insertBill(b: SharedBill): Long

    @Upsert
    suspend fun upsertBill(b: SharedBill)

    @Query("SELECT * FROM shared_bill_parts")
    fun observeParts(): Flow<List<SharedBillPart>>

    @Query("SELECT * FROM shared_bill_parts")
    suspend fun parts(): List<SharedBillPart>

    @Insert
    suspend fun insertParts(p: List<SharedBillPart>)

    @Query("DELETE FROM shared_bill_parts WHERE billId = :billId")
    suspend fun deleteParts(billId: Long)

    @Query("SELECT * FROM share_payments WHERE month = :month")
    fun observePayments(month: String): Flow<List<SharePayment>>

    @Query("SELECT * FROM share_payments WHERE month = :month")
    suspend fun payments(month: String): List<SharePayment>

    @Upsert
    suspend fun upsertPayment(p: SharePayment)

    @Query("DELETE FROM share_payments WHERE billId = :billId AND memberId = :memberId AND month = :month")
    suspend fun deletePayment(billId: Long, memberId: Long, month: String)

    /** Saves a bill and replaces who takes part in it. */
    @Transaction
    suspend fun saveBill(b: SharedBill, parts: List<SharedBillPart>): Long {
        val id = if (b.id == 0L) insertBill(b) else { upsertBill(b); b.id }
        deleteParts(id)
        insertParts(parts.map { it.copy(billId = id) })
        return id
    }

    @Query("DELETE FROM shared_bills WHERE id = :id")
    suspend fun deleteBillRow(id: Long)

    @Query("DELETE FROM share_payments WHERE billId = :billId")
    suspend fun deleteBillPayments(billId: Long)

    @Transaction
    suspend fun deleteBill(id: Long) {
        deleteParts(id); deleteBillPayments(id); deleteBillRow(id)
    }

    @Query("DELETE FROM household_members WHERE id = :id")
    suspend fun deleteMemberRow(id: Long)

    @Query("DELETE FROM shared_bill_parts WHERE memberId = :id")
    suspend fun deleteMemberParts(id: Long)

    @Query("DELETE FROM share_payments WHERE memberId = :id")
    suspend fun deleteMemberPayments(id: Long)

    /** Removes a member from the family and from every bill they were part of. */
    @Transaction
    suspend fun deleteMember(id: Long) {
        deleteMemberParts(id); deleteMemberPayments(id); deleteMemberRow(id)
    }
}

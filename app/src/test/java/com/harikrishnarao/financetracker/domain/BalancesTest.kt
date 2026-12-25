package com.harikrishnarao.financetracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalancesTest {
    private fun d(id: Long, amt: Long, t: Long, bal: Long? = null) = BalTxn(id, TxnType.DEBIT, amt, t, bal)
    private fun c(id: Long, amt: Long, t: Long, bal: Long? = null) = BalTxn(id, TxnType.CREDIT, amt, t, bal)

    @Test fun `no balance known means no guess`() {
        assertNull(Balances.current(listOf(d(1, 500, 10)), isCard = false, manual = null))
    }

    @Test fun `starts from the bank SMS balance and adds later transactions`() {
        val txns = listOf(
            d(1, 1_000_00, 10, bal = 9_000_00), // bank says 9,000 after this
            c(2, 40_000_00, 20),                // salary
            d(3, 110_00, 30),                   // canteen
        )
        val b = Balances.current(txns, false, null)!!
        assertEquals(48_890_00L, b.amount)
        assertTrue(b.fromSms)
        assertEquals(2, b.txnsAfterAnchor)
        assertEquals(30L, b.asOf)
    }

    @Test fun `newer SMS balance replaces the running total`() {
        val txns = listOf(d(1, 100_00, 10, bal = 5_000_00), d(2, 200_00, 20), c(3, 50_00, 30, bal = 4_000_00))
        assertEquals(4_000_00L, Balances.current(txns, false, null)!!.amount)
    }

    @Test fun `typed-in balance wins when newer than the SMS one`() {
        val txns = listOf(d(1, 100_00, 10, bal = 5_000_00), d(2, 300_00, 40))
        val b = Balances.current(txns, false, ManualAnchor(12_000_00, 30))!!
        assertEquals(11_700_00L, b.amount)
        assertFalse(b.fromSms)
    }

    @Test fun `card outstanding grows with spends and drops with bill payment`() {
        val txns = listOf(d(1, 1_499_00, 20), c(2, 1_000_00, 30), d(3, 200_00, 40))
        // You said you owed 3,000 at time 10.
        assertEquals(3_699_00L, Balances.current(txns, true, ManualAnchor(3_000_00, 10))!!.amount)
        // A card SMS "balance" is ignored (it is the available limit).
        assertNull(Balances.current(listOf(d(1, 100_00, 10, bal = 50_000_00)), true, null))
    }

    @Test fun `card owed is total limit minus the available limit in the newest SMS`() {
        val txns = listOf(
            d(1, 1_499_00, 10, bal = 45_000_00), // limit 50,000, 45,000 left -> owes 5,000
            c(2, 2_000_00, 20),                  // bill payment, no SMS limit
            d(3, 500_00, 30, bal = 47_500_00),   // newest SMS: 47,500 left -> owes 2,500
            d(4, 300_00, 40),                    // later spend without a limit in its SMS
        )
        val b = Balances.current(txns, true, null, creditLimit = 50_000_00)!!
        assertEquals(2_800_00L, b.amount)
        assertTrue(b.fromSms)
        assertEquals(1, b.txnsAfterAnchor)
        // A newer typed-in amount still wins.
        assertEquals(1_300_00L, Balances.current(txns, true, ManualAnchor(1_000_00, 35), creditLimit = 50_000_00)!!.amount)
        // An older typed-in amount is replaced by the newer SMS.
        assertEquals(2_800_00L, Balances.current(txns, true, ManualAnchor(9_000_00, 5), creditLimit = 50_000_00)!!.amount)
    }

    @Test fun `opening balance on salary day is worked back from today`() {
        val txns = listOf(d(1, 0, 5, bal = 10_000_00), c(2, 40_000_00, 100), d(3, 5_000_00, 150))
        val now = Balances.current(txns, false, null)!!.amount // 45,000
        assertEquals(45_000_00L, now)
        assertEquals(10_000_00L, Balances.at(100, now, txns, false)) // just before salary
        assertEquals(50_000_00L, Balances.at(120, now, txns, false)) // after salary
    }
}

class OwnNameTest {
    @Test fun `bank-shortened own name matches`() {
        assertTrue(OwnName.matches("Allur Harikrish", "Allur Harikrishna Rao"))
        assertTrue(OwnName.matches("ALLUR HARIKRISHNA RAO", "Allur Harikrishna Rao"))
        assertTrue(OwnName.matches("Harikrishna Rao", "Allur Harikrishna Rao"))
    }

    @Test fun `other people and shops do not match`() {
        assertFalse(OwnName.matches("Veena Chandra", "Allur Harikrishna Rao"))
        assertFalse(OwnName.matches("Harikrishna Stores", "Allur Harikrishna Rao"))
        assertFalse(OwnName.matches("Rao", "Allur Harikrishna Rao")) // one word is too little
        assertFalse(OwnName.matches("allurhari@okicici", "Allur Harikrishna Rao"))
        assertFalse(OwnName.matches("Allur Harikrish", ""))
    }
}

package com.harikrishnarao.financetracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdTest {
    private val four = listOf(SplitPart(1), SplitPart(2), SplitPart(3), SplitPart(4))

    @Test fun `streaming 649 split equally between four`() {
        val s = Household.shares(649_00, SplitRule.EQUAL, four)
        assertEquals(listOf(162_25L, 162_25L, 162_25L, 162_25L), s.values.toList())
    }

    @Test fun `equal split never loses a paisa`() {
        val s = Household.shares(100_00, SplitRule.EQUAL, four.take(3))
        assertEquals(mapOf(1L to 33_34L, 2L to 33_33L, 3L to 33_33L), s)
        assertEquals(100_00L, s.values.sum())
    }

    @Test fun `fixed amounts are used as given and must add up`() {
        val parts = listOf(SplitPart(1, 400_00), SplitPart(2, 249_00))
        assertEquals(mapOf(1L to 400_00L, 2L to 249_00L), Household.shares(649_00, SplitRule.FIXED, parts))
        assertNull(Household.problem(649_00, SplitRule.FIXED, parts))
        assertNotNull(Household.problem(700_00, SplitRule.FIXED, parts))
    }

    @Test fun `percentages split the bill and must add up to 100`() {
        val parts = listOf(SplitPart(1, 5_000), SplitPart(2, 3_000), SplitPart(3, 2_000))
        val s = Household.shares(1_000_01, SplitRule.PERCENT, parts)
        assertEquals(1_000_01L, s.values.sum())
        assertEquals(500_01L, s[1]) // 500.005 rounds down, leftover paisa goes to the first member
        assertNull(Household.problem(1_000_00, SplitRule.PERCENT, parts))
        assertEquals("The percentages add up to 90%, not 100%.",
            Household.problem(1_000_00, SplitRule.PERCENT, parts.dropLast(1) + SplitPart(3, 1_000)))
    }

    @Test fun `one person pays all`() {
        val s = Household.shares(649_00, SplitRule.ONE_PAYS, four, payerId = 3)
        assertEquals(649_00L, s[3])
        assertEquals(0L, s[1])
        assertNotNull(Household.problem(649_00, SplitRule.ONE_PAYS, four, payerId = null))
    }

    @Test fun `status follows what was paid`() {
        assertEquals(ShareStatus.PENDING, Household.status(162_25, 0))
        assertEquals(ShareStatus.PARTIAL, Household.status(162_25, 100_00))
        assertEquals(ShareStatus.PAID, Household.status(162_25, 162_25))
        assertEquals(ShareStatus.PAID, Household.status(162_25, 200_00)) // paid extra
        assertEquals(ShareStatus.PAID, Household.status(0, 0)) // nothing owed
    }

    @Test fun `member totals and settled bills`() {
        val shares = listOf(
            MemberShare(1, 1, 162_25, 162_25), MemberShare(1, 2, 162_25, 50_00),
            MemberShare(2, 2, 500_00, 0),
        )
        val t = Household.totals(shares)
        assertEquals(662_25L, t[2]!!.share)
        assertEquals(50_00L, t[2]!!.paid)
        assertEquals(612_25L, t[2]!!.pending)
        assertEquals(0L, t[1]!!.pending)
        assertFalse(Household.isSettled(shares.filter { it.billId == 1L }))
        assertTrue(Household.isSettled(listOf(MemberShare(1, 1, 100, 100))))
    }

    @Test fun `empty or zero bills give zero shares`() {
        assertTrue(Household.shares(0, SplitRule.EQUAL, four).values.all { it == 0L })
        assertEquals("Pick at least one member.", Household.problem(100_00, SplitRule.EQUAL, emptyList()))
    }
}

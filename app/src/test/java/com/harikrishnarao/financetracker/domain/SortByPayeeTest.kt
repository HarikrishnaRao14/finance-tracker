package com.harikrishnarao.financetracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SortByPayeeTest {
    private var nextId = 1L
    private fun item(key: String?, amount: Long, minute: Int = 13 * 60, type: TxnType = TxnType.DEBIT, name: String = key ?: "Payment") =
        SortItem(nextId++, key, name, type, amount, minute, "2026-12")

    @Test fun `payments to one payee become one group, biggest group first`() {
        val items = listOf(
            item("ravi kirana", 200_00),
            item("sodexo pay", 110_00, 12 * 60 + 50),
            item("sodexo pay", 110_00, 13 * 60 + 5),
            item("sodexo pay", 110_00, 12 * 60 + 40),
        )
        val groups = SortByPayee.group(items)
        assertEquals(2, groups.size)
        assertEquals("sodexo pay", groups[0].key)
        assertEquals(3, groups[0].count)
        assertEquals(330_00L, groups[0].total)
        assertEquals(Category.FOOD, groups[0].suggested) // lunch-time payments
        assertEquals(1, groups[1].count)
    }

    @Test fun `money received from a payee is a separate group suggested as income`() {
        val groups = SortByPayee.group(listOf(item("veena c", 500_00), item("veena c", 1_000_00, type = TxnType.CREDIT)))
        assertEquals(2, groups.size)
        assertEquals(Category.INCOME, groups.single { it.type == TxnType.CREDIT }.suggested)
    }

    @Test fun `payments without a payee are never merged`() {
        val groups = SortByPayee.group(listOf(item(null, 100_00), item(null, 100_00)))
        assertEquals(2, groups.size)
        groups.forEach { assertNull(it.key); assertEquals(Category.OTHER, it.suggested) }
    }

    @Test fun `known shop names are suggested from the name`() {
        assertEquals(Category.TRAVEL, SortByPayee.group(listOf(item("uber", 250_00, 9 * 60))).single().suggested)
    }
}

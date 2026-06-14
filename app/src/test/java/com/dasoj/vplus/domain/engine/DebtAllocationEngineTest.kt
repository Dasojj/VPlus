package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class DebtAllocationEngineTest {
    @Test
    fun `minimum payments are funded before expensive early repayment`() {
        val today = LocalDate.of(2026, 6, 13)
        val cheap = card("cheap", 300_000, 1_000, today.plusDays(2), 1_000)
        val expensive = card("expensive", 500_000, 9_000, today.plusDays(3), 1_000)
        val result = DebtAllocationEngine().allocate(3_000, today, listOf(cheap, expensive), emptyList(), UserFinancialStrategy("s", StrategyType.MINIMIZE_INTEREST))
        assertEquals(0, result.deficit)
        assertTrue(result.allocations.take(2).map { it.sourceId }.containsAll(listOf("cheap", "expensive")))
        assertEquals("expensive", result.allocations.last().sourceId)
    }

    @Test
    fun `early repayment respects permission and fee`() {
        val today = LocalDate.of(2026, 6, 13)
        val blocked = DebtInstrument("blocked", "Нельзя досрочно", DebtInstrumentType.LOAN, 100_000, emptyList(), 9_000, earlyRepaymentAllowed = false, updatedAt = Instant.now())
        val allowed = DebtInstrument("allowed", "Можно досрочно", DebtInstrumentType.LOAN, 100_000, emptyList(), 5_000, earlyRepaymentAllowed = true, earlyRepaymentFee = FeeRule.Fixed(10_000), updatedAt = Instant.now())
        val result = DebtAllocationEngine().allocate(50_000, today, emptyList(), listOf(blocked, allowed), UserFinancialStrategy("s", StrategyType.MINIMIZE_INTEREST))
        assertEquals("allowed", result.allocations.single().sourceId)
        assertEquals(50_000, result.allocations.single().amount)
        assertTrue(result.allocations.single().reason.contains("10000"))
    }

    private fun card(id: String, debt: Long, apr: Int, due: LocalDate, minimum: Long) =
        CreditCard(id, id, 1_000_000, debt, 1_000_000 - debt, minPaymentRule = MinPaymentRule.Fixed(minimum), interestRateAprBasisPoints = apr, nextDueDate = due, updatedAt = Instant.now())
}

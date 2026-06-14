package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.CreditCard
import com.dasoj.vplus.domain.model.MinPaymentRule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CreditCardEngineTest {
    private val engine = CreditCardEngine()

    @Test
    fun `manual schedule has priority`() {
        val due = LocalDate.of(2026, 6, 20)
        val card = CreditCard(
            "id", "Карта", 1_000_000, 500_000, 500_000, nextDueDate = due,
            minPaymentRule = MinPaymentRule.ManualSchedule(listOf(com.dasoj.vplus.domain.model.ScheduledPayment(due, 77_000))),
            updatedAt = Instant.now(),
        )
        assertEquals(77_000, engine.minimumPayment(card, due))
    }

    @Test
    fun `payment day repeats after first due date`() {
        val card = CreditCard(
            id = "card", name = "Карта", creditLimit = 1_000_000, currentDebt = 500_000,
            availableLimit = 500_000, paymentDueDay = 15, nextDueDate = LocalDate.of(2026, 6, 15),
            minPaymentRule = MinPaymentRule.Fixed(50_000), updatedAt = Instant.now(),
        )
        assertEquals(50_000, engine.minimumPayment(card, LocalDate.of(2026, 7, 15)))
        assertEquals(0, engine.minimumPayment(card, LocalDate.of(2026, 7, 14)))
    }
}

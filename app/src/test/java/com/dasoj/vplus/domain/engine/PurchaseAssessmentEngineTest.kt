package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PurchaseAssessmentEngineTest {
    private val today = LocalDate.of(2026, 6, 14)
    private val engine = PurchaseAssessmentEngine(FinancialProjectionEngine())

    @Test
    fun `small purchase inside comfortable limit is safe`() {
        assertEquals(PurchaseAssessment.SAFE, assess(amount = 10_000).assessment)
    }

    @Test
    fun `purchase that noticeably tightens plan is acceptable`() {
        assertEquals(PurchaseAssessment.ACCEPTABLE, assess(amount = 100_000).assessment)
    }

    @Test
    fun `purchase that consumes most safe room produces warning`() {
        assertEquals(PurchaseAssessment.WARNING, assess(amount = 650_000).assessment)
    }

    @Test
    fun `purchase creating future payment gap is dangerous`() {
        val input = baseInput(
            balance = 300_000,
            payments = listOf(
                RequiredPayment(
                    "rent", "Аренда", 250_000, today.plusDays(1),
                    category = RequiredPaymentCategory.RENT,
                    priority = PaymentPriority.LEGAL_DEADLINE,
                )
            ),
        )
        assertEquals(PurchaseAssessment.DANGEROUS, engine.assess(input, expense(100_000)).assessment)
    }

    @Test
    fun `purchase above selected account balance is impossible`() {
        assertEquals(PurchaseAssessment.IMPOSSIBLE, assess(amount = 1_100_000).assessment)
    }

    @Test
    fun `missing financial data produces warning rather than false certainty`() {
        val input = ProjectionInput(today, today.plusDays(7), strategy = strategy())
        assertEquals(PurchaseAssessment.WARNING, engine.assess(input, expense(10_000, "unknown")).assessment)
    }

    @Test
    fun `configured personal plan explains credit purchase and remaining month`() {
        val input = baseInput(balance = 0).copy(
            creditCards = listOf(CreditCard("card", "Кредитка", 2_000_000, 700_000, 1_300_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())),
            strategy = strategy().copy(comfortMonthlyBudget = 600_000, minimumLivingMonthlyBudget = 400_000),
        )
        val result = engine.assess(input, expense(200_000, "card"))

        assertEquals(PurchaseAssessment.ACCEPTABLE, result.assessment)
        assertEquals(400_000L, result.afterStrategy?.remainingForMonth)
        assertTrue(result.usesCreditMoney)
        assertTrue(result.explanation.contains("кредитке"))
    }

    @Test
    fun `credit purchase inside daily allowance is safe`() {
        val input = baseInput(balance = 0).copy(
            creditCards = listOf(CreditCard("card", "Кредитка", 2_000_000, 700_000, 1_300_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())),
            strategy = strategy().copy(comfortMonthlyBudget = 600_000, minimumLivingMonthlyBudget = 400_000),
        )

        val result = engine.assess(input, expense(30_000, "card"))

        assertEquals(PurchaseAssessment.SAFE, result.assessment)
        assertTrue(result.usesCreditMoney)
        assertTrue(result.explanation.contains("дневную норму"))
        assertTrue(result.explanation.contains("кредитке"))
    }

    @Test
    fun `purchase above daily allowance but inside monthly plan is acceptable`() {
        val input = baseInput().copy(
            strategy = strategy().copy(comfortMonthlyBudget = 600_000, minimumLivingMonthlyBudget = 400_000),
        )

        val result = engine.assess(input, expense(100_000))

        assertEquals(PurchaseAssessment.ACCEPTABLE, result.assessment)
        assertTrue(result.explanation.contains("на остальные дни"))
    }

    @Test
    fun `purchase over configured monthly plan produces warning`() {
        val alreadySpent = expense(550_000)
        val input = baseInput().copy(
            expenses = listOf(alreadySpent),
            strategy = strategy().copy(comfortMonthlyBudget = 600_000, minimumLivingMonthlyBudget = 400_000),
        )
        assertEquals(PurchaseAssessment.WARNING, engine.assess(input, expense(100_000)).assessment)
    }

    @Test
    fun `purchase that requires extra saving to keep target date produces warning`() {
        val target = today.plusMonths(2).withDayOfMonth(today.plusMonths(2).lengthOfMonth())
        val input = ProjectionInput(
            today = today,
            horizonEnd = today.plusMonths(6),
            creditCards = listOf(CreditCard("card", "Кредитка", 20_000_000, 5_000_000, 15_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())),
            incomes = listOf(IncomeEvent("salary", 3_000_000, today, RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Зарплата")),
            strategy = strategy().copy(
                type = StrategyType.EXIT_DEBT_BY_DATE,
                targetDate = target,
                comfortMonthlyBudget = 2_000_000,
                minimumLivingMonthlyBudget = 1_000_000,
            ),
        )

        val result = engine.assess(input, expense(2_000_000, "card"))

        assertEquals(PurchaseAssessment.WARNING, result.assessment)
        assertTrue(result.explanation.contains("месячный бюджет придётся дополнительно снизить"))
    }

    @Test
    fun `purchase inside daily allowance stays safe with debt deadline`() {
        val target = today.plusMonths(3).withDayOfMonth(today.plusMonths(3).lengthOfMonth())
        val input = ProjectionInput(
            today = today,
            horizonEnd = today.plusMonths(6),
            creditCards = listOf(CreditCard("card", "Кредитка", 20_000_000, 5_000_000, 15_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())),
            incomes = listOf(IncomeEvent("salary", 3_000_000, today, RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Зарплата")),
            strategy = strategy().copy(
                type = StrategyType.EXIT_DEBT_BY_DATE,
                targetDate = target,
                comfortMonthlyBudget = 2_000_000,
                minimumLivingMonthlyBudget = 1_000_000,
            ),
        )

        val result = engine.assess(input, expense(10_000, "card"))

        assertEquals(PurchaseAssessment.SAFE, result.assessment)
        assertEquals(result.beforeStrategy?.targetFeasible, result.afterStrategy?.targetFeasible)
        assertEquals(result.beforeStrategy?.spendingReductionNeeded, result.afterStrategy?.spendingReductionNeeded)
    }

    private fun assess(amount: Long) = engine.assess(baseInput(), expense(amount))

    private fun baseInput(
        balance: Long = 1_000_000,
        payments: List<RequiredPayment> = emptyList(),
    ) = ProjectionInput(
        today = today,
        horizonEnd = today.plusDays(7),
        accounts = listOf(AssetAccount("cash", "Основной счёт", AssetAccountType.DEBIT_CARD, balance, updatedAt = Instant.now())),
        requiredPayments = payments,
        strategy = strategy(),
    )

    private fun strategy() = UserFinancialStrategy(
        id = "strategy",
        type = StrategyType.COMFORT_BUDGET_THEN_DEBT,
        desiredEndBalance = 500_000,
        minimumReserve = 100_000,
    )

    private fun expense(amount: Long, source: String = "cash") = Expense(
        id = "purchase",
        amount = amount,
        date = today,
        category = ExpenseCategory.OTHER,
        paymentSourceId = source,
        necessity = ExpenseNecessity.DISCRETIONARY,
    )
}

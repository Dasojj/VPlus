package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class StrategyProgressEngineTest {
    private val today = LocalDate.of(2026, 6, 14)
    private val engine = StrategyProgressEngine()

    @Test
    fun `user example produces clear debt payoff plan`() {
        val result = engine.calculate(input())

        assertEquals(-7_000_000, result.netPosition)
        assertEquals(16_500_000, result.guaranteedIncomeNext30Days)
        assertEquals(1_500_000, result.mandatoryPaymentsNext30Days)
        assertEquals(11_000_000, result.expectedDebtPaymentThisMonth)
        assertEquals(4_000_000, result.plannedMonthlySpending)
        assertEquals(today, result.estimatedDebtFreeDate)
        assertTrue(result.mandatoryPaymentsCovered)
    }

    @Test
    fun `purchase reduces remaining monthly budget`() {
        val purchase = expense(2_000_000)
        val result = engine.calculate(input().copy(expenses = listOf(purchase)))

        assertEquals(2_000_000, result.remainingForMonth)
        assertEquals(4_000_000, result.plannedMonthlySpending)
        assertEquals(result.remainingForMonth / 17, result.remainingPerDay)
    }

    @Test
    fun `target date is marked unrealistic when calculated payoff is later`() {
        val result = engine.calculate(
            input().copy(
                creditCards = listOf(
                    CreditCard("card", "Кредитка", 40_000_000, 30_000_000, 10_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
                ),
                strategy = strategy().copy(targetDate = today.plusDays(10)),
            )
        )

        assertEquals(false, result.targetFeasible)
    }

    @Test
    fun `payoff date uses exact second income day`() {
        val beforeIncome = engine.calculate(exactIncomeInput(LocalDate.of(2026, 7, 16)))
        val onIncome = engine.calculate(exactIncomeInput(LocalDate.of(2026, 7, 17)))

        assertEquals(false, beforeIncome.targetFeasible)
        assertNull(beforeIncome.requiredMonthlySpendingForTarget)
        assertEquals(true, onIncome.targetFeasible)
        assertEquals(LocalDate.of(2026, 7, 17), onIncome.estimatedDebtFreeDate)
    }

    @Test
    fun `target can require spending below necessary minimum`() {
        val result = engine.calculate(userDeadlineInput(LocalDate.of(2026, 7, 16), StrategyType.EXIT_DEBT_BY_DATE))

        assertEquals(false, result.targetFeasible)
        assertNotNull(result.requiredMonthlySpendingForTarget)
        assertTrue(result.requiredMonthlySpendingForTarget!! < result.minimumMonthlySpending)
        assertEquals(
            result.minimumMonthlySpending - result.requiredMonthlySpendingForTarget!!,
            result.minimumSpendingGapForTarget,
        )
    }

    @Test
    fun `asap payoff does not round july thirtieth to month end`() {
        val july30 = engine.calculate(userDeadlineInput(LocalDate.of(2026, 7, 30), StrategyType.EXIT_DEBT_ASAP))
        val july31 = engine.calculate(userDeadlineInput(LocalDate.of(2026, 7, 31), StrategyType.EXIT_DEBT_ASAP))

        assertEquals(LocalDate.of(2026, 7, 17), july30.estimatedDebtFreeDate)
        assertEquals(july30.estimatedDebtFreeDate, july31.estimatedDebtFreeDate)
    }

    @Test
    fun `july deadline counts remaining june and july spending`() {
        val july30 = engine.calculate(userDeadlineInput(LocalDate.of(2026, 7, 30), StrategyType.EXIT_DEBT_BY_DATE))
        val july31 = engine.calculate(userDeadlineInput(LocalDate.of(2026, 7, 31), StrategyType.EXIT_DEBT_BY_DATE))

        assertEquals(true, july30.targetFeasible)
        assertEquals(true, july31.targetFeasible)
        assertTrue(july30.plannedMonthlySpending < july30.preferredMonthlySpending)
        assertTrue(july31.plannedMonthlySpending < july31.preferredMonthlySpending)
        assertTrue(july30.plannedMonthlySpending >= july31.plannedMonthlySpending)
    }

    @Test
    fun `target date lowers preferred budget only as much as needed`() {
        val target = LocalDate.of(2026, 10, 31)
        val input = ProjectionInput(
            today = today,
            horizonEnd = today.plusMonths(6),
            creditCards = listOf(
                CreditCard("card", "Кредитка", 10_000_000, 5_000_000, 5_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
            ),
            incomes = listOf(
                IncomeEvent("first", 8_000_000, LocalDate.of(2026, 7, 3), RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Первая часть зарплаты"),
                IncomeEvent("second", 8_500_000, LocalDate.of(2026, 6, 17), RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Вторая часть зарплаты"),
            ),
            requiredPayments = listOf(
                RequiredPayment("required", "Обязательные платежи", 4_000_000, LocalDate.of(2026, 6, 20), RecurrenceRule(RecurrenceFrequency.MONTHLY), RequiredPaymentCategory.OTHER, PaymentPriority.ESSENTIAL)
            ),
            strategy = strategy().copy(
                type = StrategyType.EXIT_DEBT_BY_DATE,
                comfortMonthlyBudget = 5_500_000,
                minimumLivingMonthlyBudget = 4_000_000,
                targetDate = target,
            ),
        )

        val result = engine.calculate(input)

        assertTrue(result.targetFeasible == true)
        assertNotNull(result.targetCompatibleMonthlySpending)
        assertTrue(result.plannedMonthlySpending in result.minimumMonthlySpending..result.preferredMonthlySpending)
        assertTrue(result.estimatedDebtFreeDate!! <= target)
    }

    @Test
    fun `impossible target suggests realistic minimum budget date`() {
        val result = engine.calculate(
            input().copy(
                creditCards = listOf(
                    CreditCard("card", "Кредитка", 30_000_000, 20_000_000, 10_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
                ),
                strategy = strategy().copy(type = StrategyType.EXIT_DEBT_BY_DATE, targetDate = today.plusDays(10)),
            )
        )

        assertEquals(false, result.targetFeasible)
        assertNotNull(result.minimumBudgetDebtFreeDate)
        assertEquals(result.minimumMonthlySpending, result.plannedMonthlySpending)
    }

    @Test
    fun `user figures keep preferred spending when october target is already feasible`() {
        val target = LocalDate.of(2026, 10, 31)
        val result = engine.calculate(
            ProjectionInput(
                today = today,
                horizonEnd = today.plusMonths(6),
                creditCards = listOf(
                    CreditCard("card", "Кредитка", 20_000_000, 7_000_000, 13_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
                ),
                incomes = listOf(
                    IncomeEvent("first", 8_000_000, LocalDate.of(2026, 7, 3), RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Первая часть зарплаты"),
                    IncomeEvent("second", 8_500_000, LocalDate.of(2026, 6, 17), RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Вторая часть зарплаты"),
                ),
                requiredPayments = listOf(
                    RequiredPayment("required", "Обязательные платежи", 1_500_000, LocalDate.of(2026, 6, 20), RecurrenceRule(RecurrenceFrequency.MONTHLY), RequiredPaymentCategory.OTHER, PaymentPriority.ESSENTIAL)
                ),
                strategy = strategy().copy(
                    type = StrategyType.EXIT_DEBT_BY_DATE,
                    comfortMonthlyBudget = 5_500_000,
                    minimumLivingMonthlyBudget = 4_000_000,
                    targetDate = target,
                ),
            )
        )

        assertEquals(true, result.targetFeasible)
        assertEquals(5_500_000L, result.plannedMonthlySpending)
        assertEquals(0L, result.spendingReductionNeeded)
        assertTrue(result.estimatedDebtFreeDate!! <= target)
    }

    private fun input() = ProjectionInput(
        today = today,
        horizonEnd = today.plusMonths(6),
        creditCards = listOf(
            CreditCard("card", "Кредитка", 20_000_000, 7_000_000, 13_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
        ),
        incomes = listOf(IncomeEvent("salary", 16_500_000, today, RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Зарплата")),
        requiredPayments = listOf(RequiredPayment("rent", "Обязательные платежи", 1_500_000, today, RecurrenceRule(RecurrenceFrequency.MONTHLY), RequiredPaymentCategory.RENT, PaymentPriority.ESSENTIAL)),
        strategy = strategy(),
    )

    private fun strategy() = UserFinancialStrategy(
        id = "strategy",
        type = StrategyType.EXIT_DEBT_ASAP,
        comfortMonthlyBudget = 6_000_000,
        minimumLivingMonthlyBudget = 4_000_000,
        postDebtComfortMonthlyBudget = 8_000_000,
    )

    private fun expense(amount: Long) = Expense("expense", amount, today, ExpenseCategory.OTHER, "card", ExpenseNecessity.DISCRETIONARY)

    private fun exactIncomeInput(target: LocalDate) = ProjectionInput(
        today = today,
        horizonEnd = today.plusMonths(3),
        creditCards = listOf(
            CreditCard("card", "Кредитка", 20_000_000, 15_000_000, 5_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
        ),
        incomes = listOf(
            IncomeEvent("first", 8_000_000, LocalDate.of(2026, 7, 3), null, IncomeConfidence.GUARANTEED, "Первая часть"),
            IncomeEvent("second", 8_500_000, LocalDate.of(2026, 7, 17), null, IncomeConfidence.GUARANTEED, "Вторая часть"),
        ),
        strategy = strategy().copy(
            type = StrategyType.EXIT_DEBT_BY_DATE,
            comfortMonthlyBudget = 0,
            minimumLivingMonthlyBudget = 0,
            targetDate = target,
        ),
    )

    private fun userDeadlineInput(target: LocalDate, type: StrategyType) = ProjectionInput(
        today = today,
        horizonEnd = today.plusMonths(3),
        creditCards = listOf(
            CreditCard("card", "Кредитка", 20_000_000, 7_000_000, 13_000_000, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
        ),
        incomes = listOf(
            IncomeEvent("first", 8_000_000, LocalDate.of(2026, 7, 3), RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Первая часть"),
            IncomeEvent("second", 8_500_000, LocalDate.of(2026, 7, 17), RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Вторая часть"),
        ),
        strategy = strategy().copy(
            type = type,
            comfortMonthlyBudget = 5_500_000,
            minimumLivingMonthlyBudget = 4_500_000,
            targetDate = target,
        ),
    )
}

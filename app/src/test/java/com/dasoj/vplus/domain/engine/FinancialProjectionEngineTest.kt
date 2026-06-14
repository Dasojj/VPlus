package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FinancialProjectionEngineTest {
    private val today = LocalDate.of(2026, 6, 13)
    private val engine = FinancialProjectionEngine()
    private val strategy = UserFinancialStrategy("s", StrategyType.COMFORT_BUDGET_THEN_DEBT, desiredEndBalance = 100_000, minimumReserve = 50_000)

    @Test
    fun `managed debt is not treated as catastrophe`() {
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(30),
                accounts = listOf(account(300_000)),
                creditCards = listOf(card(debt = 200_000, limit = 1_000_000)),
                incomes = listOf(IncomeEvent("salary", 1_000_000, today.plusDays(5), confidence = IncomeConfidence.GUARANTEED, sourceName = "Зарплата")),
                requiredPayments = listOf(payment(250_000, today.plusDays(7))),
                strategy = strategy,
            )
        )
        assertEquals(FinancialPrimaryState.MANAGED_DEBT, result.primaryState)
        assertTrue(result.criticalDailyLimit!! > 0)
    }

    @Test
    fun `payment before income creates cashflow gap`() {
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(10),
                accounts = listOf(account(100_000)),
                incomes = listOf(IncomeEvent("salary", 1_000_000, today.plusDays(5), confidence = IncomeConfidence.GUARANTEED, sourceName = "Зарплата")),
                requiredPayments = listOf(payment(200_000, today.plusDays(2))),
                strategy = strategy,
            )
        )
        assertEquals(FinancialPrimaryState.CASHFLOW_GAP, result.primaryState)
        assertEquals(0L, result.criticalDailyLimit)
    }

    @Test
    fun `credit card purchase increases debt and reduces available limit`() {
        val input = ProjectionInput(
            today, today.plusDays(7), accounts = listOf(account(100_000)),
            creditCards = listOf(card(0, 500_000)), strategy = strategy.copy(desiredEndBalance = null, minimumReserve = null),
        )
        val purchase = Expense("p", 120_000, today, ExpenseCategory.CAFE, "card", ExpenseNecessity.DISCRETIONARY)
        val assessment = PurchaseAssessmentEngine(engine).assess(input, purchase)
        assertEquals(120_000, assessment.creditDebtImpact)
        assertTrue(assessment.after.dailyProjections.first().availableCreditLimit < assessment.before.dailyProjections.first().availableCreditLimit)
    }

    @Test
    fun `explicit debit source does not silently fall back to credit`() {
        val expense = Expense("p", 200_000, today, ExpenseCategory.FOOD, "cash", ExpenseNecessity.REQUIRED)
        val result = engine.project(
            ProjectionInput(
                today, today, accounts = listOf(account(100_000)),
                creditCards = listOf(card(0, 500_000)), expenses = listOf(expense),
                strategy = strategy.copy(desiredEndBalance = null, minimumReserve = null),
            )
        )
        assertEquals(-100_000, result.dailyProjections.single().liquidMoney)
        assertEquals(0, result.dailyProjections.single().creditCardDebt)
    }

    @Test
    fun `credit card payment reduces interest bearing category`() {
        val dueCard = card(100_000, 500_000).copy(
            nonGraceDebt = 100_000, nextDueDate = today,
            minPaymentRule = MinPaymentRule.Fixed(100_000), interestRateAprBasisPoints = 36_500,
        )
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(1), accounts = listOf(account(200_000)),
                creditCards = listOf(dueCard), strategy = strategy.copy(desiredEndBalance = null, minimumReserve = null),
            )
        )
        assertEquals(0, result.dailyProjections.last().creditCardDebt)
    }

    @Test
    fun `locked deposit contributes capital but not liquidity`() {
        val locked = AssetAccount("locked", "Вклад", AssetAccountType.LOCKED_DEPOSIT, 2_000_000, isLiquid = false, canWithdraw = false, updatedAt = Instant.now())
        val result = engine.project(ProjectionInput(today, today.plusDays(1), accounts = listOf(locked), strategy = strategy))
        assertEquals(0, result.dailyProjections.first().liquidMoney)
        assertEquals(2_000_000, result.dailyProjections.first().totalCapital)
        assertTrue(FinancialRiskFlag.LOCKED_SAVINGS_ONLY in result.riskFlags)
    }

    @Test
    fun `account unavailable until future date is not liquid`() {
        val future = account(500_000).copy(availableFromDate = today.plusDays(2))
        val result = engine.project(ProjectionInput(today, today, accounts = listOf(future), strategy = strategy))
        assertEquals(0, result.dailyProjections.single().liquidMoney)
        assertEquals(500_000, result.dailyProjections.single().totalCapital)
    }

    @Test
    fun `unpaid payment before horizon is overdue`() {
        val result = engine.project(
            ProjectionInput(today, today.plusDays(2), accounts = listOf(account(1_000_000)), requiredPayments = listOf(payment(10_000, today.minusDays(1))), strategy = strategy)
        )
        assertEquals(FinancialPrimaryState.OVERDUE, result.primaryState)
        assertTrue(FinancialRiskFlag.OVERDUE_PAYMENT in result.riskFlags)
    }

    @Test
    fun `impossible grace payment does not magically reduce full debt`() {
        val dueCard = card(300_000, 500_000).copy(nextDueDate = today, lastStatementBalance = 300_000)
        val result = engine.project(ProjectionInput(today, today, accounts = listOf(account(50_000)), creditCards = listOf(dueCard), strategy = strategy.copy(preserveGracePeriod = true)))
        assertEquals(250_000, result.dailyProjections.single().creditCardDebt)
        assertTrue(FinancialRiskFlag.GRACE_PERIOD_RISK in result.riskFlags)
    }

    @Test
    fun `purchase enters statement cycle and is paid to preserve grace`() {
        val cyclingCard = card(0, 500_000).copy(
            statementDay = 14, paymentDueDay = 15, nextDueDate = today.plusDays(2),
            gracePeriodEnabled = true,
        )
        val purchase = Expense("p", 100_000, today, ExpenseCategory.CAFE, "card", ExpenseNecessity.DISCRETIONARY)
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(2), accounts = listOf(account(200_000)),
                creditCards = listOf(cyclingCard), expenses = listOf(purchase),
                strategy = strategy.copy(preserveGracePeriod = true, desiredEndBalance = null, minimumReserve = null),
            )
        )
        assertEquals(0, result.dailyProjections.last().creditCardDebt)
        assertTrue(result.dailyProjections.last().events.any { it.type == ProjectionEventType.CREDIT_CARD_PAYMENT })
    }

    @Test
    fun `monthly recurring income is applied on every occurrence`() {
        val income = IncomeEvent("salary", 100_000, today, RecurrenceRule(RecurrenceFrequency.MONTHLY), IncomeConfidence.GUARANTEED, "Зарплата")
        val result = engine.project(ProjectionInput(today, today.plusMonths(2), incomes = listOf(income), strategy = strategy.copy(desiredEndBalance = null, minimumReserve = null)))
        assertEquals(3, result.dailyProjections.sumOf { day -> day.events.count { it.type == ProjectionEventType.INCOME } })
    }

    @Test
    fun `expected income requires explicit permission`() {
        val income = IncomeEvent("bonus", 500_000, today, confidence = IncomeConfidence.EXPECTED, sourceName = "Премия")
        val without = engine.project(ProjectionInput(today, today, incomes = listOf(income), strategy = strategy.copy(minimumReserve = null, desiredEndBalance = null), expectedIncomeAllowed = false))
        val with = engine.project(ProjectionInput(today, today, incomes = listOf(income), strategy = strategy.copy(minimumReserve = null, desiredEndBalance = null), expectedIncomeAllowed = true))
        assertEquals(0, without.dailyProjections.single().liquidMoney)
        assertEquals(500_000, with.dailyProjections.single().liquidMoney)
    }

    @Test
    fun `refund restores debit liquidity`() {
        val refund = Expense("r", 25_000, today, ExpenseCategory.OTHER, "cash", ExpenseNecessity.NORMAL, status = TransactionStatus.REFUNDED)
        val result = engine.project(ProjectionInput(today, today, accounts = listOf(account(100_000)), expenses = listOf(refund), strategy = strategy))
        assertEquals(125_000, result.dailyProjections.single().liquidMoney)
    }

    @Test
    fun `comfort budget caps desired limit using weekend weight`() {
        val saturday = LocalDate.of(2026, 6, 13)
        val comfort = strategy.copy(comfortMonthlyBudget = 300_000, desiredEndBalance = null, minimumReserve = null)
        val result = engine.project(ProjectionInput(saturday, saturday.plusDays(7), accounts = listOf(account(10_000_000)), strategy = comfort))
        assertTrue(result.desiredDailyLimit!! < 30_000)
        assertTrue(result.desiredDailyLimit!! > 20_000)
    }

    @Test
    fun `annual subscription spike is flagged before charge`() {
        val subscription = Subscription("annual", "Годовая", 500_000, today.plusDays(30), RecurrenceRule(RecurrenceFrequency.YEARLY))
        val result = engine.project(ProjectionInput(today, today.plusDays(40), accounts = listOf(account(600_000)), subscriptions = listOf(subscription), strategy = strategy))
        assertTrue(FinancialRiskFlag.SUBSCRIPTIONS_SPIKE in result.riskFlags)
    }

    @Test
    fun `delayable payment applies configured penalty instead of false cashflow gap`() {
        val delayable = payment(200_000, today).copy(canBeDelayed = true, delayPenalty = FeeRule.Fixed(10_000))
        val result = engine.project(
            ProjectionInput(today, today, accounts = listOf(account(100_000)), requiredPayments = listOf(delayable), strategy = strategy.copy(minimumReserve = null, desiredEndBalance = null))
        )
        assertEquals(90_000, result.dailyProjections.single().liquidMoney)
        assertTrue(result.dailyProjections.single().events.any { it.type == ProjectionEventType.FEE })
        assertNotEquals(FinancialPrimaryState.CASHFLOW_GAP, result.primaryState)
    }

    @Test
    fun `payment funding restriction can create critical risk`() {
        val restricted = payment(50_000, today).copy(fundingRestrictions = FundingRestrictions(cashOnly = true))
        val result = engine.project(
            ProjectionInput(
                today, today, accounts = listOf(account(500_000)), requiredPayments = listOf(restricted),
                strategy = strategy.copy(minimumReserve = null, desiredEndBalance = null),
            )
        )
        assertEquals(0L, result.criticalDailyLimit)
        assertTrue(FinancialRiskFlag.UPCOMING_LARGE_PAYMENT in result.riskFlags)
    }

    @Test
    fun `loan interest accrues through calendar simulation`() {
        val debt = DebtInstrument("loan", "Кредит", DebtInstrumentType.LOAN, 1_000_000, emptyList(), interestRateAprBasisPoints = 3_650, updatedAt = Instant.now())
        val result = engine.project(ProjectionInput(today, today, debts = listOf(debt), strategy = strategy))
        assertTrue(result.dailyProjections.single().totalDebt > 1_000_000)
        assertTrue(result.dailyProjections.single().events.any { it.type == ProjectionEventType.INTEREST })
    }

    @Test
    fun `critical limit protects minimum reserve on every day`() {
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(2),
                accounts = listOf(account(200_000)),
                requiredPayments = listOf(payment(100_000, today.plusDays(1))),
                strategy = strategy.copy(desiredEndBalance = null, minimumReserve = 100_000),
            )
        )
        assertEquals(0L, result.criticalDailyLimit)
    }

    @Test
    fun `desired limit protects unexpected expense reserve`() {
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(9), accounts = listOf(account(1_000_000)),
                strategy = strategy.copy(desiredEndBalance = null, minimumReserve = 100_000),
                unexpectedExpenseReserve = UnexpectedExpenseReserve(fixedAmount = 500_000),
            )
        )
        assertTrue(result.desiredDailyLimit!! <= 50_000)
        assertTrue(result.criticalDailyLimit!! > result.desiredDailyLimit!!)
    }

    @Test
    fun `unexpected reserve can be based on recent expense history`() {
        val history = listOf(
            Expense("a", 300_000, today.minusDays(20), ExpenseCategory.HEALTH, "cash", ExpenseNecessity.NORMAL),
            Expense("b", 300_000, today.minusDays(50), ExpenseCategory.OTHER, "cash", ExpenseNecessity.NORMAL),
            Expense("c", 300_000, today.minusDays(80), ExpenseCategory.OTHER, "cash", ExpenseNecessity.NORMAL),
        )
        val result = engine.project(
            ProjectionInput(
                today, today.plusDays(9), accounts = listOf(account(1_000_000)), expenses = history,
                strategy = strategy.copy(desiredEndBalance = null, minimumReserve = null),
                unexpectedExpenseReserve = UnexpectedExpenseReserve(basedOnHistory = true),
            )
        )
        assertTrue(result.desiredDailyLimit!! <= 70_000)
    }

    @Test
    fun `empty financial data resolves to unknown`() {
        val result = engine.project(ProjectionInput(today, today, strategy = strategy))
        assertEquals(FinancialPrimaryState.UNKNOWN_DATA, result.primaryState)
        assertEquals(ForecastConfidence.LOW, result.confidence)
        assertEquals(0L, result.criticalDailyLimit)
        assertTrue(FinancialRiskFlag.LOW_CREDIT_LIMIT !in result.riskFlags)
        assertTrue(FinancialRiskFlag.UNEXPECTED_EXPENSE_RESERVE_LOW !in result.riskFlags)
    }

    private fun account(balance: Long) = AssetAccount("cash", "Счёт", AssetAccountType.DEBIT_CARD, balance, updatedAt = Instant.now())
    private fun card(debt: Long, limit: Long) = CreditCard("card", "Кредитка", limit, debt, limit - debt, minPaymentRule = MinPaymentRule.Fixed(0), updatedAt = Instant.now())
    private fun payment(amount: Long, date: LocalDate) = RequiredPayment("p", "Обязательный платёж", amount, date, category = RequiredPaymentCategory.RENT, priority = PaymentPriority.LEGAL_DEADLINE)
}

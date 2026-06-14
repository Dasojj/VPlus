package com.dasoj.vplus.domain.model

import java.time.Instant
import java.time.LocalDate

enum class FinancialPrimaryState { POSITIVE_STABLE, POSITIVE_OVERRUN_RISK, MANAGED_DEBT, DEBT_SERVICE_MODE, FUTURE_PAYMENT_RISK, CASHFLOW_GAP, CREDIT_LIMIT_RISK, OVERDUE, CRITICAL, UNKNOWN_DATA }
enum class FinancialRiskFlag { LOW_CREDIT_LIMIT, UPCOMING_LARGE_PAYMENT, MISSING_PAYMENT_SCHEDULE, STALE_BALANCE, UNCERTAIN_INCOME, GRACE_PERIOD_RISK, HIGH_INTEREST_ACCRUAL, SUBSCRIPTIONS_SPIKE, LOW_LIQUIDITY, LOCKED_SAVINGS_ONLY, MANUAL_OVERRIDE_ACTIVE, UNEXPECTED_EXPENSE_RESERVE_LOW, PAYMENT_BEFORE_INCOME, CREDIT_LIMIT_MAY_END_BEFORE_SALARY, FORECAST_CONFIDENCE_LOW, OVERDUE_PAYMENT }
data class FinancialState(val primaryState: FinancialPrimaryState, val riskFlags: List<FinancialRiskFlag>, val severity: RiskSeverity, val explanation: String)

enum class ProjectionEventType { INCOME, REQUIRED_PAYMENT, DEBT_PAYMENT, CREDIT_CARD_PAYMENT, SUBSCRIPTION, INTEREST, FEE, PLANNED_EXPENSE, EXPENSE, CORRECTION, DAILY_ALLOWANCE }
data class ProjectionEvent(val type: ProjectionEventType, val title: String, val amount: Long, val sourceId: String? = null, val mandatory: Boolean = false)
data class ProjectionExplanation(val title: String, val details: String, val severity: RiskSeverity)
data class FinancialRecommendation(val title: String, val details: String)

data class DailyProjection(
    val date: LocalDate, val liquidMoney: Long, val totalCapital: Long, val totalDebt: Long,
    val creditCardDebt: Long, val availableCreditLimit: Long, val requiredPaymentsLeft: Long,
    val desiredLimitForDay: Long? = null, val criticalLimitForDay: Long? = null,
    val projectedEndBalance: Long, val riskFlags: List<FinancialRiskFlag>, val events: List<ProjectionEvent>,
)

data class FinancialProjectionResult(
    val generatedAt: Instant, val horizonStart: LocalDate, val horizonEnd: LocalDate,
    val dailyProjections: List<DailyProjection>, val desiredDailyLimit: Long?,
    val criticalDailyLimit: Long?, val primaryState: FinancialPrimaryState,
    val riskFlags: List<FinancialRiskFlag>, val confidence: ForecastConfidence,
    val explanations: List<ProjectionExplanation>, val recommendations: List<FinancialRecommendation>,
) {
    val endBalance: Long get() = dailyProjections.lastOrNull()?.projectedEndBalance ?: 0
}

data class ProjectionInput(
    val today: LocalDate, val horizonEnd: LocalDate, val accounts: List<AssetAccount> = emptyList(),
    val creditCards: List<CreditCard> = emptyList(), val debts: List<DebtInstrument> = emptyList(),
    val incomes: List<IncomeEvent> = emptyList(), val requiredPayments: List<RequiredPayment> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(), val expenses: List<Expense> = emptyList(),
    val corrections: List<CorrectionTransaction> = emptyList(), val strategy: UserFinancialStrategy,
    val unexpectedExpenseReserve: UnexpectedExpenseReserve? = null,
    val expectedIncomeAllowed: Boolean = true, val staleAfterDays: Long = 7,
)

enum class PurchaseAssessment { SAFE, ACCEPTABLE, WARNING, DANGEROUS, IMPOSSIBLE }
data class PurchaseAssessmentResult(
    val assessment: PurchaseAssessment, val before: FinancialProjectionResult,
    val after: FinancialProjectionResult, val endBalanceImpact: Long, val creditDebtImpact: Long,
    val desiredLimitImpact: Long?, val criticalLimitImpact: Long?, val gracePeriodAtRisk: Boolean,
    val explanation: String, val beforeStrategy: StrategyProgress? = null,
    val afterStrategy: StrategyProgress? = null, val usesCreditMoney: Boolean = false,
)

data class StrategyProgress(
    val totalDebt: Long, val availableMoney: Long, val netPosition: Long,
    val guaranteedIncomeNext30Days: Long, val mandatoryPaymentsNext30Days: Long,
    val plannedMonthlySpending: Long, val minimumMonthlySpending: Long,
    val comfortableAfterDebtSpending: Long, val spentThisMonth: Long,
    val remainingForMonth: Long, val remainingPerDay: Long,
    val expectedDebtPaymentThisMonth: Long, val estimatedDebtFreeDate: LocalDate?,
    val targetDebtFreeDate: LocalDate?, val targetFeasible: Boolean?,
    val mandatoryPaymentsCovered: Boolean, val preferredMonthlySpending: Long = plannedMonthlySpending,
    val targetCompatibleMonthlySpending: Long? = null,
    val preferredBudgetDebtFreeDate: LocalDate? = estimatedDebtFreeDate,
    val minimumBudgetDebtFreeDate: LocalDate? = estimatedDebtFreeDate,
    val spendingReductionNeeded: Long = 0,
    val requiredMonthlySpendingForTarget: Long? = null,
    val minimumSpendingGapForTarget: Long = 0,
)

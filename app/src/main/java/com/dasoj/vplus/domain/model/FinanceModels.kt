package com.dasoj.vplus.domain.model

import java.time.Instant
import java.time.LocalDate

enum class AssetAccountType { CASH, DEBIT_CARD, SAVINGS, DEPOSIT, LOCKED_DEPOSIT }
data class AssetAccount(
    val id: String, val name: String, val type: AssetAccountType, val balance: Long,
    val currency: String = "RUB", val isLiquid: Boolean = true, val canWithdraw: Boolean = true,
    val withdrawalPenalty: Long? = null, val availableFromDate: LocalDate? = null,
    val updatedAt: Instant,
)

data class FeeEvent(val date: LocalDate, val amount: Long, val name: String)
data class CreditCard(
    val id: String, val name: String, val creditLimit: Long, val currentDebt: Long,
    val availableLimit: Long, val statementDay: Int? = null, val paymentDueDay: Int? = null,
    val gracePeriodEnabled: Boolean = true, val graceEligibleDebt: Long = 0,
    val nonGraceDebt: Long = 0, val cashAdvanceDebt: Long = 0, val installmentDebt: Long = 0,
    val feesAndInterestDebt: Long = 0, val minPaymentRule: MinPaymentRule,
    val interestRateAprBasisPoints: Int? = null, val cashAdvanceAprBasisPoints: Int? = null,
    val lateFeeRule: FeeRule? = null, val cashAdvanceFeeRule: FeeRule? = null,
    val annualFeeEvents: List<FeeEvent> = emptyList(), val lastStatementBalance: Long? = null,
    val lastStatementDate: LocalDate? = null, val nextDueDate: LocalDate? = null,
    val manualPaymentSchedule: List<ScheduledPayment> = emptyList(), val isBlocked: Boolean = false,
    val updatedAt: Instant,
)

enum class DebtInstrumentType { LOAN, INSTALLMENT, BNPL, PERSONAL_DEBT, OTHER }
data class ScheduledDebtPayment(val date: LocalDate, val amount: Long, val principalPart: Long? = null, val isPaid: Boolean = false)
data class DebtInstrument(
    val id: String, val name: String, val type: DebtInstrumentType, val remainingPrincipal: Long,
    val paymentSchedule: List<ScheduledDebtPayment>, val interestRateAprBasisPoints: Int? = null,
    val penaltyRule: FeeRule? = null, val earlyRepaymentAllowed: Boolean = true,
    val earlyRepaymentFee: FeeRule? = null, val isRevolving: Boolean = false, val updatedAt: Instant,
)

enum class IncomeConfidence { GUARANTEED, EXPECTED, UNCERTAIN }
data class IncomeEvent(
    val id: String, val amount: Long, val date: LocalDate, val recurrence: RecurrenceRule? = null,
    val confidence: IncomeConfidence, val sourceName: String, val isReceived: Boolean = false,
)

enum class RequiredPaymentCategory {
    RENT, UTILITIES, INTERNET, MOBILE, CREDIT_PAYMENT, CREDIT_CARD_PAYMENT, SUBSCRIPTION,
    TAX, INSURANCE, TRANSPORT, FOOD, OTHER
}
data class RequiredPayment(
    val id: String, val name: String, val amount: Long, val dueDate: LocalDate,
    val recurrence: RecurrenceRule? = null, val category: RequiredPaymentCategory,
    val priority: PaymentPriority, val canBeDelayed: Boolean = false, val delayPenalty: FeeRule? = null,
    val fundingRestrictions: FundingRestrictions = FundingRestrictions(), val isPaid: Boolean = false,
)

enum class ExpenseCategory { FOOD, DELIVERY, CAFE, TRANSPORT, TAXI, MARKETPLACE, ENTERTAINMENT, HEALTH, SUBSCRIPTIONS, HOUSING, DEBTS, OTHER }
enum class ExpenseNecessity { REQUIRED, NORMAL, DISCRETIONARY, IMPULSE }
enum class TransactionStatus { PENDING, POSTED, REFUNDED, CANCELLED }
data class Expense(
    val id: String, val amount: Long, val date: LocalDate, val category: ExpenseCategory,
    val paymentSourceId: String, val necessity: ExpenseNecessity, val isRecurring: Boolean = false,
    val isPlanned: Boolean = false, val status: TransactionStatus = TransactionStatus.POSTED,
    val comment: String? = null,
)

data class Subscription(
    val id: String, val name: String, val amount: Long, val nextChargeDate: LocalDate,
    val recurrence: RecurrenceRule, val paymentSourceId: String? = null, val isActive: Boolean = true,
)

enum class StrategyType { EXIT_DEBT_ASAP, EXIT_DEBT_BY_DATE, REDUCE_DEBT_BY_AMOUNT, PAY_ONLY_REQUIRED, COMFORT_BUDGET_THEN_DEBT, BUILD_RESERVE_THEN_DEBT, PRESERVE_GRACE_PERIOD, MINIMIZE_INTEREST, AVOID_OVERDUE_ONLY }
data class UserFinancialStrategy(
    val id: String, val type: StrategyType, val targetDate: LocalDate? = null, val targetAmount: Long? = null,
    val comfortMonthlyBudget: Long? = null, val desiredEndBalance: Long? = null,
    val minimumReserve: Long? = null, val preserveGracePeriod: Boolean = false,
    val minimizeInterest: Boolean = false, val minimumLivingMonthlyBudget: Long? = null,
    val postDebtComfortMonthlyBudget: Long? = null,
)

enum class BalanceSource { MANUAL, IMPORTED, CALCULATED }
data class BalanceSnapshot(val accountId: String, val balance: Long, val capturedAt: Instant, val source: BalanceSource)
data class CorrectionTransaction(val id: String, val accountId: String, val amount: Long, val date: LocalDate, val reason: String)
data class UnexpectedExpenseReserve(val fixedAmount: Long? = null, val percentOfIncomeBasisPoints: Int? = null, val basedOnHistory: Boolean = false)

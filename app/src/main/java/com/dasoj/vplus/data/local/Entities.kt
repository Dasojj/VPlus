package com.dasoj.vplus.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

@Entity("asset_accounts")
data class AssetAccountEntity(
    @PrimaryKey val id: String, val name: String, val type: String, val balance: Long, val currency: String,
    val isLiquid: Boolean, val canWithdraw: Boolean, val updatedAt: Instant,
    val withdrawalPenalty: Long? = null, val availableFromDate: LocalDate? = null,
)

@Entity("credit_cards")
data class CreditCardEntity(
    @PrimaryKey val id: String, val name: String, val creditLimit: Long, val currentDebt: Long,
    val availableLimit: Long, val statementDay: Int?, val paymentDueDay: Int?, val gracePeriodEnabled: Boolean,
    val graceEligibleDebt: Long, val nonGraceDebt: Long, val cashAdvanceDebt: Long, val installmentDebt: Long,
    val feesAndInterestDebt: Long, val minPaymentFixed: Long, val interestRateAprBasisPoints: Int?,
    val lastStatementBalance: Long?, val nextDueDate: LocalDate?, val isBlocked: Boolean, val updatedAt: Instant,
    val cashAdvanceAprBasisPoints: Int? = null, val lateFeeFixed: Long? = null, val cashAdvanceFeeFixed: Long? = null,
    val lastStatementDate: LocalDate? = null,
)

@Entity("debts")
data class DebtEntity(
    @PrimaryKey val id: String, val name: String, val type: String, val remainingPrincipal: Long,
    val interestRateAprBasisPoints: Int?, val earlyRepaymentAllowed: Boolean, val isRevolving: Boolean,
    val updatedAt: Instant, val penaltyFixed: Long? = null, val earlyRepaymentFeeFixed: Long? = null,
)

@Entity("debt_payments")
data class DebtPaymentEntity(@PrimaryKey val id: String, val debtId: String, val date: LocalDate, val amount: Long, val principalPart: Long?, val isPaid: Boolean)

@Entity("income_events")
data class IncomeEntity(@PrimaryKey val id: String, val amount: Long, val date: LocalDate, val recurrence: String?, val confidence: String, val sourceName: String, val isReceived: Boolean)

@Entity("required_payments")
data class RequiredPaymentEntity(
    @PrimaryKey val id: String, val name: String, val amount: Long, val dueDate: LocalDate,
    val recurrence: String?, val category: String, val priority: String, val canBeDelayed: Boolean,
    val isPaid: Boolean, val delayPenaltyFixed: Long? = null, val allowedSourceIds: String? = null,
    val cashOnly: Boolean = false,
)

@Entity("expenses")
data class ExpenseEntity(@PrimaryKey val id: String, val amount: Long, val date: LocalDate, val category: String, val paymentSourceId: String, val necessity: String, val isRecurring: Boolean, val isPlanned: Boolean, val status: String, val comment: String?)

@Entity("subscriptions")
data class SubscriptionEntity(@PrimaryKey val id: String, val name: String, val amount: Long, val nextChargeDate: LocalDate, val recurrence: String, val paymentSourceId: String?, val isActive: Boolean)

@Entity("balance_snapshots")
data class BalanceSnapshotEntity(@PrimaryKey val id: String, val accountId: String, val balance: Long, val capturedAt: Instant, val source: String)

@Entity("corrections")
data class CorrectionEntity(@PrimaryKey val id: String, val accountId: String, val amount: Long, val date: LocalDate, val reason: String)

@Entity("task_items")
data class TaskEntity(@PrimaryKey val id: String, val title: String, val description: String?, val estimateMinutes: Int?, val type: String, val importance: String, val status: String, val plannedDate: LocalDate?, val movedCount: Int, val doneDefinition: String?)

@Entity("evening_plans")
data class EveningPlanEntity(@PrimaryKey val date: LocalDate, val primaryTaskId: String?, val secondaryTaskId: String?, val minimumAction: String, val eveningBudget: Long, val primaryDone: Boolean, val secondaryDone: Boolean)

@Entity("credit_card_payments")
data class CreditCardPaymentEntity(@PrimaryKey val id: String, val cardId: String, val date: LocalDate, val amount: Long, val isPaid: Boolean)

@Entity("credit_card_fees")
data class CreditCardFeeEntity(@PrimaryKey val id: String, val cardId: String, val date: LocalDate, val amount: Long, val name: String)

@Entity("financial_strategies")
data class FinancialStrategyEntity(
    @PrimaryKey val id: String, val type: String, val targetDate: LocalDate?, val targetAmount: Long?,
    val comfortMonthlyBudget: Long?, val desiredEndBalance: Long?, val minimumReserve: Long?,
    val preserveGracePeriod: Boolean, val minimizeInterest: Boolean,
    val unexpectedReserveFixed: Long? = null, val unexpectedReservePercentBasisPoints: Int? = null,
    val unexpectedReserveBasedOnHistory: Boolean = false,
    val minimumLivingMonthlyBudget: Long? = null, val postDebtComfortMonthlyBudget: Long? = null,
)

@Entity("wishlist")
data class WishlistEntity(
    @PrimaryKey val id: String, val name: String, val amount: Long, val category: String,
    val preferredSourceId: String?, val createdAt: Instant, val plannedDate: LocalDate?,
)

@Entity("projection_history")
data class ProjectionSnapshotEntity(
    @PrimaryKey val id: String, val generatedAt: Instant, val horizonEnd: LocalDate,
    val endBalance: Long, val desiredDailyLimit: Long?, val criticalDailyLimit: Long?,
    val primaryState: String, val confidence: String,
)

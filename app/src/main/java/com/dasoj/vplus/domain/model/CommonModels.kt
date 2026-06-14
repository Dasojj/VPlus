package com.dasoj.vplus.domain.model

import java.time.LocalDate

enum class RecurrenceFrequency { DAILY, WEEKLY, MONTHLY, YEARLY }

data class RecurrenceRule(
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    val endDate: LocalDate? = null,
)

sealed interface FeeRule {
    data class Fixed(val amount: Long) : FeeRule
    data class Percent(val basisPoints: Int, val minimum: Long = 0, val maximum: Long? = null) : FeeRule
    data class FixedPlusPercent(val fixed: Long, val basisPoints: Int) : FeeRule
}

sealed interface MinPaymentRule {
    data class Fixed(val amount: Long) : MinPaymentRule
    data class PercentOfDebt(val basisPoints: Int) : MinPaymentRule
    data class MaxFixedOrPercent(val fixed: Long, val basisPoints: Int) : MinPaymentRule
    data object StatementBalance : MinPaymentRule
    data class ManualSchedule(val payments: List<ScheduledPayment>) : MinPaymentRule
}

data class ScheduledPayment(val date: LocalDate, val amount: Long, val isPaid: Boolean = false)

data class FundingRestrictions(
    val allowedSourceIds: Set<String> = emptySet(),
    val cashOnly: Boolean = false,
)

enum class PaymentPriority { LEGAL_DEADLINE, MINIMUM_DEBT, GRACE_PERIOD, ESSENTIAL, NORMAL }
enum class RiskSeverity { INFO, LOW, MEDIUM, HIGH, CRITICAL }
enum class ForecastConfidence { HIGH, MEDIUM, LOW }

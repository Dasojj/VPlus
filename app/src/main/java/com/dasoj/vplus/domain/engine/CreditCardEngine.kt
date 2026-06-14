package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.core.money.MoneyMath
import com.dasoj.vplus.domain.model.CreditCard
import com.dasoj.vplus.domain.model.MinPaymentRule
import java.time.LocalDate

class CreditCardEngine {
    fun minimumPayment(card: CreditCard, date: LocalDate): Long {
        card.manualPaymentSchedule.firstOrNull { it.date == date && !it.isPaid }?.let { return it.amount }
        if (!isPaymentDate(card, date)) return 0
        return when (val rule = card.minPaymentRule) {
            is MinPaymentRule.Fixed -> rule.amount
            is MinPaymentRule.PercentOfDebt -> MoneyMath.percentOf(card.currentDebt, rule.basisPoints)
            is MinPaymentRule.MaxFixedOrPercent -> maxOf(rule.fixed, MoneyMath.percentOf(card.currentDebt, rule.basisPoints))
            MinPaymentRule.StatementBalance -> card.lastStatementBalance ?: card.currentDebt
            is MinPaymentRule.ManualSchedule -> rule.payments.firstOrNull { it.date == date && !it.isPaid }?.amount ?: 0
        }.coerceAtMost(card.currentDebt)
    }

    fun gracePaymentRequired(card: CreditCard, date: LocalDate): Long =
        if (card.gracePeriodEnabled && isPaymentDate(card, date)) {
            (card.lastStatementBalance ?: card.graceEligibleDebt).coerceAtMost(card.currentDebt)
        } else {
            0
        }

    private fun isPaymentDate(card: CreditCard, date: LocalDate): Boolean {
        val firstDue = card.nextDueDate
        if (firstDue != null && date == firstDue) return true
        val dueDay = card.paymentDueDay ?: return false
        if (firstDue != null && date.isBefore(firstDue)) return false
        return date.dayOfMonth == dueDay.coerceAtMost(date.lengthOfMonth())
    }

    fun dailyInterest(card: CreditCard): Long {
        val regular = MoneyMath.dailyInterest(card.nonGraceDebt, card.interestRateAprBasisPoints ?: 0)
        val cash = MoneyMath.dailyInterest(card.cashAdvanceDebt, card.cashAdvanceAprBasisPoints ?: card.interestRateAprBasisPoints ?: 0)
        return regular + cash
    }
}

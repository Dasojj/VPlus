package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import java.time.YearMonth

class PurchaseAssessmentEngine(
    private val projectionEngine: FinancialProjectionEngine,
    private val strategyProgressEngine: StrategyProgressEngine = StrategyProgressEngine(),
) {
    fun assess(input: ProjectionInput, purchase: Expense): PurchaseAssessmentResult {
        val before = projectionEngine.project(input)
        val after = projectionEngine.project(input.copy(expenses = input.expenses + purchase))
        val beforeStrategy = strategyProgressEngine.calculate(input)
        val afterStrategy = strategyProgressEngine.calculate(input.copy(expenses = input.expenses + purchase))
        val selectedCard = input.creditCards.firstOrNull { it.id == purchase.paymentSourceId }
        val selectedAccount = input.accounts.firstOrNull { it.id == purchase.paymentSourceId }
        val sourceCannotPay = selectedCard?.let { it.isBlocked || purchase.amount > it.availableLimit } == true ||
            selectedAccount?.let { purchase.amount > it.balance.coerceAtLeast(0) } == true
        val newCriticalRisk = after.primaryState in setOf(
            FinancialPrimaryState.CASHFLOW_GAP, FinancialPrimaryState.CREDIT_LIMIT_RISK,
            FinancialPrimaryState.OVERDUE, FinancialPrimaryState.CRITICAL,
        ) && before.primaryState !in setOf(
            FinancialPrimaryState.CASHFLOW_GAP, FinancialPrimaryState.CREDIT_LIMIT_RISK,
            FinancialPrimaryState.OVERDUE, FinancialPrimaryState.CRITICAL,
        )
        val beforeDesired = before.desiredDailyLimit ?: 0
        val beforeCritical = before.criticalDailyLimit ?: 0
        val afterDesired = after.desiredDailyLimit ?: 0
        val afterCritical = after.criticalDailyLimit ?: 0
        val newRisks = after.riskFlags - before.riskFlags.toSet()
        val hasPersonalPlan = beforeStrategy.plannedMonthlySpending > 0
        val dailyAllowance = dailyAllowanceFor(purchase, input, beforeStrategy)
        val fitsDailyAllowance = hasPersonalPlan && purchase.amount <= dailyAllowance
        val targetBecameHarder = targetBecameHarder(beforeStrategy, afterStrategy)
        val assessment = when {
            sourceCannotPay || after.dailyProjections.any { it.availableCreditLimit < 0 } -> PurchaseAssessment.IMPOSSIBLE
            before.primaryState == FinancialPrimaryState.UNKNOWN_DATA -> PurchaseAssessment.WARNING
            hasPersonalPlan && !afterStrategy.mandatoryPaymentsCovered -> PurchaseAssessment.DANGEROUS
            beforeStrategy.targetFeasible == true && afterStrategy.targetFeasible == false -> PurchaseAssessment.DANGEROUS
            newCriticalRisk || (afterCritical == 0L && beforeCritical > 0L) -> PurchaseAssessment.DANGEROUS
            hasPersonalPlan && afterStrategy.remainingForMonth < 0 -> PurchaseAssessment.WARNING
            hasPersonalPlan && targetBecameHarder -> PurchaseAssessment.WARNING
            fitsDailyAllowance -> PurchaseAssessment.SAFE
            hasPersonalPlan -> PurchaseAssessment.ACCEPTABLE
            FinancialRiskFlag.GRACE_PERIOD_RISK in newRisks -> PurchaseAssessment.WARNING
            beforeCritical > 0 && afterCritical * 2 < beforeCritical -> PurchaseAssessment.WARNING
            purchase.amount > beforeCritical && beforeCritical > 0 -> PurchaseAssessment.WARNING
            purchase.amount <= beforeDesired && afterDesired > 0 -> PurchaseAssessment.SAFE
            purchase.amount <= beforeCritical && afterCritical > 0 -> PurchaseAssessment.ACCEPTABLE
            afterDesired < beforeDesired -> PurchaseAssessment.ACCEPTABLE
            else -> PurchaseAssessment.WARNING
        }
        return PurchaseAssessmentResult(
            assessment = assessment, before = before, after = after,
            endBalanceImpact = after.endBalance - before.endBalance,
            creditDebtImpact = (after.dailyProjections.lastOrNull()?.creditCardDebt ?: 0) - (before.dailyProjections.lastOrNull()?.creditCardDebt ?: 0),
            desiredLimitImpact = delta(before.desiredDailyLimit, after.desiredDailyLimit),
            criticalLimitImpact = delta(before.criticalDailyLimit, after.criticalDailyLimit),
            gracePeriodAtRisk = FinancialRiskFlag.GRACE_PERIOD_RISK in newRisks,
            explanation = explanation(assessment, selectedCard != null, fitsDailyAllowance, dailyAllowance, beforeStrategy, afterStrategy),
            beforeStrategy = beforeStrategy, afterStrategy = afterStrategy, usesCreditMoney = selectedCard != null,
        )
    }

    private fun delta(before: Long?, after: Long?): Long? = if (before == null || after == null) null else after - before

    private fun dailyAllowanceFor(purchase: Expense, input: ProjectionInput, strategy: StrategyProgress): Long {
        val purchaseMonth = YearMonth.from(purchase.date)
        return if (purchaseMonth == YearMonth.from(input.today)) {
            strategy.remainingPerDay.coerceAtLeast(0)
        } else {
            strategy.plannedMonthlySpending / purchaseMonth.lengthOfMonth()
        }
    }

    private fun targetBecameHarder(before: StrategyProgress, after: StrategyProgress): Boolean {
        if (after.spendingReductionNeeded > before.spendingReductionNeeded) return true
        val beforeRequired = before.requiredMonthlySpendingForTarget
        val afterRequired = after.requiredMonthlySpendingForTarget
        return beforeRequired != null && (afterRequired == null || afterRequired < beforeRequired)
    }

    private fun explanation(
        value: PurchaseAssessment,
        usesCredit: Boolean,
        fitsDailyAllowance: Boolean,
        dailyAllowance: Long,
        before: StrategyProgress,
        after: StrategyProgress,
    ): String {
        val source = if (usesCredit) "Покупка пойдёт в долг по кредитке. " else ""
        val budget = "После неё на этот месяц останется ${after.remainingForMonth / 100} ₽, или около ${after.remainingPerDay / 100} ₽ в день."
        val dateShift = if (before.estimatedDebtFreeDate != after.estimatedDebtFreeDate && after.estimatedDebtFreeDate != null) {
            " Оценочная дата выхода из долгов станет ${after.estimatedDebtFreeDate}."
        } else ""
        val targetImpact = when {
            before.targetFeasible == true && after.targetFeasible == false ->
                after.requiredMonthlySpendingForTarget?.let {
                    " После покупки для выбранной даты понадобился бы бюджет не больше ${it / 100} ₽ в месяц — ниже необходимого минимума."
                } ?: " После покупки известных доходов уже не хватит для выбранной даты даже без новых трат."
            after.spendingReductionNeeded > before.spendingReductionNeeded ->
                " Чтобы сохранить выбранную дату, месячный бюджет придётся дополнительно снизить на ${(after.spendingReductionNeeded - before.spendingReductionNeeded) / 100} ₽."
            before.requiredMonthlySpendingForTarget != null && after.requiredMonthlySpendingForTarget == null ->
                " Покупка делает выбранную дату недостижимой даже при нулевых новых тратах."
            before.requiredMonthlySpendingForTarget != null && after.requiredMonthlySpendingForTarget != null &&
                after.requiredMonthlySpendingForTarget < before.requiredMonthlySpendingForTarget ->
                " Чтобы сохранить выбранную дату, допустимый месячный бюджет уменьшится ещё на ${(before.requiredMonthlySpendingForTarget - after.requiredMonthlySpendingForTarget) / 100} ₽."
            else -> ""
        }
        val verdict = when (value) {
            PurchaseAssessment.SAFE -> if (fitsDailyAllowance) {
                "Она укладывается в дневную норму ${dailyAllowance / 100} ₽ и не ломает выбранный план."
            } else {
                "Она укладывается в выбранный план."
            }
            PurchaseAssessment.ACCEPTABLE -> "Она помещается в месячный план, но после неё на остальные дни будет оставаться меньше."
            PurchaseAssessment.WARNING -> "Она заметно ухудшает выбранный план."
            PurchaseAssessment.DANGEROUS -> "После неё может не хватить денег на обязательные платежи или необходимый минимум."
            PurchaseAssessment.IMPOSSIBLE -> "На выбранном счёте или кредитке недостаточно доступных средств."
        }
        return source + verdict + if (value == PurchaseAssessment.IMPOSSIBLE) "" else " $budget$dateShift$targetImpact"
    }
}

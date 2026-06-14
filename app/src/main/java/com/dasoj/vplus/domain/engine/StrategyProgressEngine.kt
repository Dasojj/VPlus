package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.core.date.occursOn
import com.dasoj.vplus.domain.model.*
import java.time.LocalDate
import java.time.YearMonth

class StrategyProgressEngine {
    fun calculate(input: ProjectionInput): StrategyProgress {
        val end = input.today.plusDays(29)
        val dates = generateSequence(input.today) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
        val rawAvailable = input.accounts.filter {
            it.isLiquid && it.canWithdraw && (it.availableFromDate == null || !it.availableFromDate.isAfter(input.today))
        }.sumOf { it.balance.coerceAtLeast(0) }
        val activeExpenses = input.expenses.filter {
            !it.date.isBefore(input.today) && it.status in setOf(TransactionStatus.POSTED, TransactionStatus.PENDING)
        }
        val cardIds = input.creditCards.mapTo(mutableSetOf()) { it.id }
        val available = rawAvailable - activeExpenses.filter { it.paymentSourceId !in cardIds }.sumOf { it.amount }
        val debt = input.creditCards.sumOf { it.currentDebt } + input.debts.sumOf { it.remainingPrincipal } +
            activeExpenses.filter { it.paymentSourceId in cardIds }.sumOf { it.amount }
        val income = dates.sumOf { date ->
            input.incomes.filter {
                occursOn(it.date, it.recurrence, date) &&
                    !it.isReceived && it.confidence == IncomeConfidence.GUARANTEED
            }.sumOf { it.amount }
        }
        val mandatory = dates.sumOf { date ->
            mandatoryOn(input, date)
        }
        val mandatoryDebtPayments = dates.sumOf { date -> debtPaymentsOn(input, date) }
        val month = YearMonth.from(input.today)
        val spent = input.expenses.filter {
            YearMonth.from(it.date) == month && it.status in setOf(TransactionStatus.POSTED, TransactionStatus.PENDING) &&
                !it.isPlanned
        }.sumOf { it.amount }
        val baseBudget = input.strategy.comfortMonthlyBudget ?: input.strategy.minimumLivingMonthlyBudget ?: 0
        val minimum = input.strategy.minimumLivingMonthlyBudget ?: baseBudget
        val spendableCash = (available - (input.strategy.minimumReserve ?: 0)).coerceAtLeast(0)
        val debtAfterCash = (debt - spendableCash).coerceAtLeast(0)
        val target = input.strategy.targetDate
        val preferredDate = estimateDebtFreeDate(input, debtAfterCash, baseBudget, (baseBudget - spent).coerceAtLeast(0))
        val minimumDate = estimateDebtFreeDate(input, debtAfterCash, minimum, (minimum - spent).coerceAtLeast(0))
        val requiredBudgetForTarget = target?.let {
            findHighestBudgetForTarget(input, debtAfterCash, spent, baseBudget, it)
        }
        val targetFeasible = target?.let { requiredBudgetForTarget != null && requiredBudgetForTarget >= minimum }
        val targetCompatibleBudget = requiredBudgetForTarget?.takeIf { targetFeasible == true }
        val planned = when (input.strategy.type) {
            StrategyType.EXIT_DEBT_ASAP -> minimum
            StrategyType.EXIT_DEBT_BY_DATE -> targetCompatibleBudget ?: minimum
            else -> baseBudget
        }
        val afterDebt = input.strategy.postDebtComfortMonthlyBudget ?: planned
        val remaining = planned - spent
        val daysRemaining = (month.lengthOfMonth() - input.today.dayOfMonth + 1).coerceAtLeast(1)
        val expectedDebtPayment = mandatoryDebtPayments + (income - mandatory - remaining.coerceAtLeast(0)).coerceAtLeast(0)
        val estimatedDate = estimateDebtFreeDate(input, debtAfterCash, planned, remaining.coerceAtLeast(0))
        return StrategyProgress(
            totalDebt = debt,
            availableMoney = available,
            netPosition = available - debt,
            guaranteedIncomeNext30Days = income,
            mandatoryPaymentsNext30Days = mandatory,
            plannedMonthlySpending = planned,
            minimumMonthlySpending = minimum,
            comfortableAfterDebtSpending = afterDebt,
            spentThisMonth = spent,
            remainingForMonth = remaining,
            remainingPerDay = remaining / daysRemaining,
            expectedDebtPaymentThisMonth = expectedDebtPayment,
            estimatedDebtFreeDate = estimatedDate,
            targetDebtFreeDate = target,
            targetFeasible = target?.let { targetFeasible },
            mandatoryPaymentsCovered = available + income >= mandatory,
            preferredMonthlySpending = baseBudget,
            targetCompatibleMonthlySpending = targetCompatibleBudget,
            preferredBudgetDebtFreeDate = preferredDate,
            minimumBudgetDebtFreeDate = minimumDate,
            spendingReductionNeeded = (baseBudget - planned).coerceAtLeast(0),
            requiredMonthlySpendingForTarget = requiredBudgetForTarget,
            minimumSpendingGapForTarget = requiredBudgetForTarget?.let { (minimum - it).coerceAtLeast(0) } ?: 0,
        )
    }

    private fun findHighestBudgetForTarget(
        input: ProjectionInput,
        debt: Long,
        spent: Long,
        preferred: Long,
        target: LocalDate,
    ): Long? {
        if (projectedNetAt(input, debt, 0, 0, target) < 0) return null
        var low = 0L
        var high = preferred.coerceAtLeast(0)
        while (low < high) {
            val candidate = low + (high - low + 1) / 2
            val netAtTarget = projectedNetAt(input, debt, candidate, (candidate - spent).coerceAtLeast(0), target)
            if (netAtTarget >= 0) low = candidate else high = candidate - 1
        }
        return low
    }

    private fun estimateDebtFreeDate(input: ProjectionInput, startingDebt: Long, monthlyBudget: Long, firstMonthBudget: Long): LocalDate? {
        if (startingDebt == 0L) return input.today
        var net = -startingDebt
        val firstMonth = YearMonth.from(input.today)
        val horizonEnd = input.today.plusYears(10)
        var date = input.today
        while (!date.isAfter(horizonEnd)) {
            net = netAfterDay(input, date, net, startingDebt, monthlyBudget, firstMonthBudget, firstMonth)
            if (net >= 0) return date
            date = date.plusDays(1)
        }
        return null
    }

    private fun projectedNetAt(
        input: ProjectionInput,
        startingDebt: Long,
        monthlyBudget: Long,
        firstMonthBudget: Long,
        target: LocalDate,
    ): Long {
        if (target.isBefore(input.today)) return -startingDebt
        var net = -startingDebt
        val firstMonth = YearMonth.from(input.today)
        var date = input.today
        while (!date.isAfter(target)) {
            net = netAfterDay(input, date, net, startingDebt, monthlyBudget, firstMonthBudget, firstMonth)
            date = date.plusDays(1)
        }
        return net
    }

    private fun netAfterDay(
        input: ProjectionInput,
        date: LocalDate,
        currentNet: Long,
        startingDebt: Long,
        monthlyBudget: Long,
        firstMonthBudget: Long,
        firstMonth: YearMonth,
    ): Long {
        val income = input.incomes.filter {
            !it.isReceived && it.confidence == IncomeConfidence.GUARANTEED && occursOn(it.date, it.recurrence, date)
        }.sumOf { it.amount }
        val nonPrincipalMandatory = (mandatoryOn(input, date) - debtPaymentsOn(input, date)).coerceAtLeast(0)
        val allowance = dailyAllowance(
            date = date,
            budget = if (YearMonth.from(date) == firstMonth) firstMonthBudget else monthlyBudget,
            periodStart = if (YearMonth.from(date) == firstMonth) input.today else date.withDayOfMonth(1),
        )
        val interest = if (currentNet < 0 && date == YearMonth.from(date).atEndOfMonth()) {
            estimatedMonthlyInterest(input, -currentNet, startingDebt)
        } else {
            0
        }
        return currentNet + income - nonPrincipalMandatory - allowance - interest
    }

    private fun dailyAllowance(date: LocalDate, budget: Long, periodStart: LocalDate): Long {
        if (budget <= 0) return 0
        val days = (YearMonth.from(date).atEndOfMonth().dayOfMonth - periodStart.dayOfMonth + 1).coerceAtLeast(1)
        val dayIndex = date.dayOfMonth - periodStart.dayOfMonth
        val base = budget / days
        val remainder = budget % days
        return base + if (dayIndex < remainder) 1 else 0
    }

    private fun mandatoryOn(input: ProjectionInput, date: LocalDate): Long =
        input.requiredPayments.filter { !it.isPaid && occursOn(it.dueDate, it.recurrence, date) }.sumOf { it.amount } +
            input.subscriptions.filter { it.isActive && occursOn(it.nextChargeDate, it.recurrence, date) }.sumOf { it.amount } +
            input.debts.flatMap { it.paymentSchedule }.filter { !it.isPaid && it.date == date }.sumOf { it.amount } +
            input.creditCards.flatMap { it.manualPaymentSchedule }.filter { !it.isPaid && it.date == date }.sumOf { it.amount }

    private fun debtPaymentsOn(input: ProjectionInput, date: LocalDate): Long =
        input.debts.flatMap { it.paymentSchedule }.filter { !it.isPaid && it.date == date }.sumOf { it.principalPart ?: it.amount } +
            input.creditCards.flatMap { it.manualPaymentSchedule }.filter { !it.isPaid && it.date == date }.sumOf { it.amount }

    private fun estimatedMonthlyInterest(input: ProjectionInput, remainingDebt: Long, startingDebt: Long): Long {
        if (startingDebt <= 0) return 0
        val initialMonthlyInterest =
            input.creditCards.sumOf { it.currentDebt * (it.interestRateAprBasisPoints ?: 0) / 120_000 } +
                input.debts.sumOf { it.remainingPrincipal * (it.interestRateAprBasisPoints ?: 0) / 120_000 }
        return initialMonthlyInterest * remainingDebt / startingDebt
    }
}

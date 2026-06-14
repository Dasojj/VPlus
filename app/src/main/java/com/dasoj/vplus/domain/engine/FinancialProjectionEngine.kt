package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.core.date.occursOn
import com.dasoj.vplus.core.money.MoneyMath
import com.dasoj.vplus.domain.model.*
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class FinancialProjectionEngine(
    private val creditCardEngine: CreditCardEngine = CreditCardEngine(),
    private val confidenceResolver: ForecastConfidenceResolver = ForecastConfidenceResolver(),
    private val stateResolver: FinancialStateResolver = FinancialStateResolver(),
) {
    fun project(input: ProjectionInput): FinancialProjectionResult {
        require(!input.horizonEnd.isBefore(input.today))
        val desiredLimit = minOf(findLimit(input, desired = true), comfortLimitForToday(input) ?: Long.MAX_VALUE)
        val criticalLimit = findLimit(input, desired = false)
        val run = simulate(input, dailyAllowance = 0, criticalIncomeOnly = false)
        val confidence = confidenceResolver.resolve(input)
        val state = stateResolver.resolve(run.days, confidence)
        return FinancialProjectionResult(
            generatedAt = Instant.now(),
            horizonStart = input.today,
            horizonEnd = input.horizonEnd,
            dailyProjections = run.days.map { it.copy(desiredLimitForDay = desiredLimit, criticalLimitForDay = criticalLimit) },
            desiredDailyLimit = desiredLimit,
            criticalDailyLimit = criticalLimit,
            primaryState = state.primaryState,
            riskFlags = state.riskFlags,
            confidence = confidence,
            explanations = buildExplanations(state, run),
            recommendations = buildRecommendations(state, input),
        )
    }

    private fun comfortLimitForToday(input: ProjectionInput): Long? {
        val budget = input.strategy.comfortMonthlyBudget ?: return null
        val month = input.today.withDayOfMonth(1)
        val spent = input.expenses.filter {
            !it.isPlanned && it.status in setOf(TransactionStatus.POSTED, TransactionStatus.PENDING) &&
                it.date >= month && it.date <= input.today
        }.sumOf { it.amount }
        val remaining = (budget - spent).coerceAtLeast(0)
        val remainingDates = (input.today.dayOfMonth..month.lengthOfMonth()).map { month.withDayOfMonth(it) }
        return remaining * dayWeight(input.today) / remainingDates.sumOf(::dayWeight).coerceAtLeast(1)
    }

    private fun dayWeight(date: LocalDate): Long = when (date.dayOfWeek.value) {
        5 -> 12
        6 -> 15
        7 -> 13
        else -> 10
    }

    private fun findLimit(input: ProjectionInput, desired: Boolean): Long {
        val days = ChronoUnit.DAYS.between(input.today, input.horizonEnd).coerceAtLeast(0) + 1
        val liquid = input.accounts.filter { it.isAvailableLiquid(input.today) }.sumOf { it.balance.coerceAtLeast(0) }
        val credit = input.creditCards.filterNot { it.isBlocked }.sumOf { it.availableLimit.coerceAtLeast(0) }
        val income = input.incomes.filter {
            it.isReceived || it.confidence == IncomeConfidence.GUARANTEED ||
                (input.expectedIncomeAllowed && it.confidence == IncomeConfidence.EXPECTED)
        }.sumOf { it.amount.coerceAtLeast(0) }
        var low = 0L
        var high = (liquid + credit + income) / days
        while (low < high) {
            val mid = low + (high - low + 1) / 2
            val run = simulate(input, mid, criticalIncomeOnly = !desired)
            val valid = if (desired) desiredGoalMet(input, run) else criticalGoalMet(input, run)
            if (valid) low = mid else high = mid - 1
        }
        return low
    }

    private fun desiredGoalMet(input: ProjectionInput, run: SimulationRun): Boolean {
        if (run.criticalFailure) return false
        val last = run.days.lastOrNull() ?: return false
        val strategy = input.strategy
        if (last.liquidMoney < desiredReserve(input)) return false
        strategy.minimumReserve?.let { if (last.liquidMoney < it) return false }
        strategy.desiredEndBalance?.let { if (last.projectedEndBalance < it) return false }
        strategy.targetAmount?.let { target ->
            if (strategy.type == StrategyType.REDUCE_DEBT_BY_AMOUNT && run.initialDebt - last.totalDebt < target) return false
        }
        if (strategy.preserveGracePeriod && run.gracePeriodFailure) return false
        return true
    }

    private fun criticalGoalMet(input: ProjectionInput, run: SimulationRun): Boolean {
        if (run.criticalFailure) return false
        val minimumReserve = input.strategy.minimumReserve ?: 0
        return run.days.isNotEmpty() && run.days.all { it.liquidMoney >= minimumReserve }
    }

    private fun desiredReserve(input: ProjectionInput): Long {
        val reserve = input.unexpectedExpenseReserve ?: return input.strategy.minimumReserve ?: 0
        val fixed = reserve.fixedAmount ?: 0
        val percent = reserve.percentOfIncomeBasisPoints?.let { basisPoints ->
            val monthlyIncome = input.incomes
                .filter { it.isReceived || it.confidence != IncomeConfidence.UNCERTAIN }
                .filter { !it.date.isAfter(input.today.plusMonths(1)) }
                .sumOf { it.amount.coerceAtLeast(0) }
            MoneyMath.percentOf(monthlyIncome, basisPoints)
        } ?: 0
        val history = if (reserve.basedOnHistory) {
            input.expenses.filter {
                !it.isPlanned && it.status == TransactionStatus.POSTED &&
                    !it.date.isBefore(input.today.minusDays(90)) && !it.date.isAfter(input.today)
            }.sumOf { it.amount } / 3
        } else {
            0
        }
        return maxOf(input.strategy.minimumReserve ?: 0, fixed, percent, history)
    }

    private fun simulate(input: ProjectionInput, dailyAllowance: Long, criticalIncomeOnly: Boolean): SimulationRun {
        var liquid = input.accounts.filter { it.isAvailableLiquid(input.today) }.sumOf { it.balance }
        val nonLiquidCapital = input.accounts.filterNot { it.isAvailableLiquid(input.today) }.sumOf { it.balance }
        val cards = input.creditCards.associate { it.id to MutableCard(it) }.toMutableMap()
        val debtRemaining = input.debts.associate { it.id to it.remainingPrincipal }.toMutableMap()
        val initialDebt = cards.values.sumOf { it.debt } + debtRemaining.values.sum()
        val days = mutableListOf<DailyProjection>()
        var criticalFailure = false
        var gracePeriodFailure = false
        var date = input.today
        while (!date.isAfter(input.horizonEnd)) {
            val events = mutableListOf<ProjectionEvent>()
            val flags = mutableSetOf<FinancialRiskFlag>()
            if (date == input.today && input.requiredPayments.any { !it.isPaid && !it.canBeDelayed && it.dueDate < input.today }) {
                flags += FinancialRiskFlag.OVERDUE_PAYMENT
                criticalFailure = true
            }

            input.incomes.filter { occursOn(it.date, it.recurrence, date) && !it.isReceived }.forEach {
                val allowed = it.confidence == IncomeConfidence.GUARANTEED ||
                    (!criticalIncomeOnly && input.expectedIncomeAllowed && it.confidence == IncomeConfidence.EXPECTED)
                if (allowed) {
                    liquid += it.amount
                    events += ProjectionEvent(ProjectionEventType.INCOME, it.sourceName, it.amount)
                } else {
                    flags += FinancialRiskFlag.UNCERTAIN_INCOME
                }
            }

            input.requiredPayments
                .filter { !it.isPaid && occursOn(it.dueDate, it.recurrence, date) }
                .sortedBy { it.priority.ordinal }
                .forEach {
                    val restrictedFunding = restrictedFundingAvailable(it, input, liquid)
                    if (it.canBeDelayed && restrictedFunding < it.amount) {
                        val penalty = FeeRuleEvaluator.calculate(it.delayPenalty, it.amount)
                        liquid -= penalty
                        flags += FinancialRiskFlag.UPCOMING_LARGE_PAYMENT
                        events += ProjectionEvent(ProjectionEventType.FEE, "Штраф за задержку: ${it.name}", -penalty, it.id, true)
                        return@forEach
                    }
                    liquid -= it.amount
                    events += ProjectionEvent(ProjectionEventType.REQUIRED_PAYMENT, it.name, -it.amount, mandatory = true)
                    if ((liquid < 0 || restrictedFunding < it.amount) && !it.canBeDelayed) {
                        criticalFailure = true
                        if (restrictedFunding < it.amount) flags += FinancialRiskFlag.UPCOMING_LARGE_PAYMENT
                        if (input.incomes.any { income -> income.date > date && income.confidence == IncomeConfidence.GUARANTEED }) {
                            flags += FinancialRiskFlag.PAYMENT_BEFORE_INCOME
                        }
                    }
                }

            input.debts.forEach { debt ->
                debt.paymentSchedule.filter { it.date == date && !it.isPaid }.forEach { payment ->
                    val missed = liquid < payment.amount
                    liquid -= payment.amount
                    debtRemaining[debt.id] = MoneyMath.clampNonNegative((debtRemaining[debt.id] ?: 0) - (payment.principalPart ?: payment.amount))
                    events += ProjectionEvent(ProjectionEventType.DEBT_PAYMENT, debt.name, -payment.amount, debt.id, true)
                    if (liquid < 0) {
                        criticalFailure = true
                        if (missed) {
                            val penalty = FeeRuleEvaluator.calculate(debt.penaltyRule, payment.amount)
                            debtRemaining[debt.id] = (debtRemaining[debt.id] ?: 0) + penalty
                            if (penalty > 0) events += ProjectionEvent(ProjectionEventType.FEE, "Штраф: ${debt.name}", -penalty, debt.id, true)
                        }
                    }
                }
                val interest = MoneyMath.dailyInterest(debtRemaining[debt.id] ?: 0, debt.interestRateAprBasisPoints ?: 0)
                if (interest > 0) {
                    debtRemaining[debt.id] = (debtRemaining[debt.id] ?: 0) + interest
                    events += ProjectionEvent(ProjectionEventType.INTEREST, "Проценты: ${debt.name}", -interest, debt.id, true)
                }
            }

            input.creditCards.forEach { card ->
                val mutable = cards.getValue(card.id)
                if (mutable.isStatementDate(card, date)) mutable.captureStatement()
                val currentCard = mutable.asProjectionCard(card)
                val minimum = creditCardEngine.minimumPayment(currentCard, date)
                val grace = creditCardEngine.gracePaymentRequired(currentCard, date)
                val payment = maxOf(minimum, if (input.strategy.preserveGracePeriod) grace else 0)
                if (payment > 0) {
                    val actuallyPaid = liquid.coerceAtLeast(0).coerceAtMost(payment)
                    liquid -= payment
                    mutable.applyPayment(actuallyPaid)
                    events += ProjectionEvent(ProjectionEventType.CREDIT_CARD_PAYMENT, card.name, -payment, card.id, true)
                    if (liquid < 0) criticalFailure = true
                    if (actuallyPaid < grace) {
                        gracePeriodFailure = true
                        flags += FinancialRiskFlag.GRACE_PERIOD_RISK
                    }
                    if (actuallyPaid < minimum) {
                        val lateFee = FeeRuleEvaluator.calculate(card.lateFeeRule, minimum - actuallyPaid)
                        if (lateFee > 0) {
                            mutable.addFee(lateFee)
                            events += ProjectionEvent(ProjectionEventType.FEE, "Штраф за пропуск платежа: ${card.name}", -lateFee, card.id, true)
                        }
                    }
                }
            }

            input.subscriptions.filter { it.isActive && occursOn(it.nextChargeDate, it.recurrence, date) }.forEach {
                spend(it.amount, it.paymentSourceId, liquid, cards).also { outcome -> liquid = outcome.liquid }
                events += ProjectionEvent(ProjectionEventType.SUBSCRIPTION, it.name, -it.amount, it.paymentSourceId, true)
            }
            input.subscriptions.filter { it.isActive && it.recurrence.frequency == RecurrenceFrequency.YEARLY }.forEach {
                val daysUntilCharge = ChronoUnit.DAYS.between(date, it.nextChargeDate)
                if (daysUntilCharge in 0..60 && it.amount > liquid.coerceAtLeast(0) / 2) flags += FinancialRiskFlag.SUBSCRIPTIONS_SPIKE
            }

            cards.forEach { (id, mutable) ->
                val card = input.creditCards.first { it.id == id }
                val interest = mutable.dailyInterest(card)
                if (interest > 0) {
                    mutable.addInterest(interest)
                    events += ProjectionEvent(ProjectionEventType.INTEREST, "Проценты: ${card.name}", -interest, id, true)
                }
                card.annualFeeEvents.filter { it.date == date }.forEach {
                    mutable.addFee(it.amount)
                    events += ProjectionEvent(ProjectionEventType.FEE, it.name, -it.amount, id, true)
                }
            }

            input.expenses.filter { it.date == date && it.status != TransactionStatus.CANCELLED && it.status != TransactionStatus.REFUNDED }
                .sortedBy { if (it.isPlanned) 0 else 1 }
                .forEach {
                    spend(it.amount, it.paymentSourceId, liquid, cards).also { outcome -> liquid = outcome.liquid }
                    events += ProjectionEvent(if (it.isPlanned) ProjectionEventType.PLANNED_EXPENSE else ProjectionEventType.EXPENSE, it.category.name, -it.amount, it.paymentSourceId)
                }
            input.expenses.filter { it.date == date && it.status == TransactionStatus.REFUNDED }.forEach {
                val card = cards[it.paymentSourceId]
                if (card != null) card.applyRefund(it.amount) else liquid += it.amount
                events += ProjectionEvent(ProjectionEventType.CORRECTION, "Возврат: ${it.category.name}", it.amount, it.paymentSourceId)
            }

            if (dailyAllowance > 0) {
                spend(dailyAllowance, null, liquid, cards).also { outcome -> liquid = outcome.liquid }
                events += ProjectionEvent(ProjectionEventType.DAILY_ALLOWANCE, "Свободные траты", -dailyAllowance)
            }

            input.corrections.filter { it.date == date }.forEach {
                liquid += it.amount
                flags += FinancialRiskFlag.MANUAL_OVERRIDE_ACTIVE
                events += ProjectionEvent(ProjectionEventType.CORRECTION, it.reason, it.amount, it.accountId)
            }

            val cardDebt = cards.values.sumOf { it.debt }
            val availableCredit = cards.values.sumOf { it.available }
            if (availableCredit < 0) criticalFailure = true
            if (input.creditCards.isNotEmpty() && availableCredit <= input.creditCards.sumOf { it.creditLimit } / 10) flags += FinancialRiskFlag.LOW_CREDIT_LIMIT
            if (liquid < 0) flags += FinancialRiskFlag.LOW_LIQUIDITY
            if (input.accounts.any { !it.isLiquid && it.balance > 0 } && liquid <= 0) flags += FinancialRiskFlag.LOCKED_SAVINGS_ONLY
            if (input.creditCards.any { Duration.between(it.updatedAt, Instant.now()).toDays() > input.staleAfterDays }) flags += FinancialRiskFlag.STALE_BALANCE
            val remainingRequired = input.requiredPayments.filter { !it.isPaid && (!it.dueDate.isBefore(date) || it.canBeDelayed) }.sumOf { it.amount }
            if (remainingRequired > liquid.coerceAtLeast(0) + availableCredit.coerceAtLeast(0)) flags += FinancialRiskFlag.UPCOMING_LARGE_PAYMENT
            val desiredReserve = desiredReserve(input)
            val hasFinancialData = input.accounts.isNotEmpty() || input.creditCards.isNotEmpty() || input.incomes.isNotEmpty()
            if (hasFinancialData && desiredReserve > 0 && liquid.coerceAtLeast(0) * 5 < desiredReserve) {
                flags += FinancialRiskFlag.UNEXPECTED_EXPENSE_RESERVE_LOW
            }
            days += DailyProjection(
                date, liquid, nonLiquidCapital + liquid, cardDebt + debtRemaining.values.sum(),
                cardDebt, availableCredit, remainingRequired, projectedEndBalance = liquid - cardDebt - debtRemaining.values.sum(),
                riskFlags = flags.toList(), events = events,
            )
            date = date.plusDays(1)
        }
        return SimulationRun(days, initialDebt, criticalFailure, gracePeriodFailure)
    }

    private fun spend(amount: Long, sourceId: String?, currentLiquid: Long, cards: MutableMap<String, MutableCard>): SpendOutcome {
        val card = sourceId?.let(cards::get)
            ?: if (sourceId == null && currentLiquid < amount) cards.values.firstOrNull { !it.blocked && it.available >= amount } else null
        return if (card != null) {
            card.addPurchase(amount)
            SpendOutcome(currentLiquid)
        } else {
            SpendOutcome(currentLiquid - amount)
        }
    }

    private fun AssetAccount.isAvailableLiquid(today: LocalDate): Boolean =
        isLiquid && canWithdraw && (availableFromDate == null || !availableFromDate.isAfter(today))

    private fun restrictedFundingAvailable(payment: RequiredPayment, input: ProjectionInput, liquid: Long): Long {
        val restrictions = payment.fundingRestrictions
        if (!restrictions.cashOnly && restrictions.allowedSourceIds.isEmpty()) return liquid
        val eligible = input.accounts.filter { account ->
            account.isAvailableLiquid(input.today) &&
                (!restrictions.cashOnly || account.type == AssetAccountType.CASH) &&
                (restrictions.allowedSourceIds.isEmpty() || account.id in restrictions.allowedSourceIds)
        }.sumOf { it.balance.coerceAtLeast(0) }
        return minOf(liquid.coerceAtLeast(0), eligible)
    }

    private fun buildExplanations(state: FinancialState, run: SimulationRun): List<ProjectionExplanation> {
        val result = mutableListOf(ProjectionExplanation("Финансовое состояние", state.explanation, state.severity))
        run.days.firstOrNull { it.liquidMoney < 0 }?.let {
            result += ProjectionExplanation("Кассовый разрыв ${it.date}", "Не хватает ${-it.liquidMoney} в минимальных единицах валюты.", RiskSeverity.HIGH)
        }
        return result
    }

    private fun buildRecommendations(state: FinancialState, input: ProjectionInput): List<FinancialRecommendation> = buildList {
        if (state.riskFlags.contains(FinancialRiskFlag.STALE_BALANCE)) add(FinancialRecommendation("Обновить балансы", "Актуальные данные повысят точность прогноза."))
        if (state.primaryState == FinancialPrimaryState.FUTURE_PAYMENT_RISK) add(FinancialRecommendation("Зарезервировать деньги", "Будущий платёж уже влияет на безопасную траекторию."))
        val debtFirst = input.creditCards.sumOf { it.currentDebt } + input.debts.sumOf { it.remainingPrincipal } > 0 &&
            input.strategy.type in setOf(StrategyType.EXIT_DEBT_ASAP, StrategyType.EXIT_DEBT_BY_DATE, StrategyType.MINIMIZE_INTEREST)
        if (!debtFirst && state.riskFlags.contains(FinancialRiskFlag.UNEXPECTED_EXPENSE_RESERVE_LOW)) {
            add(FinancialRecommendation("Вернуть неприкосновенный остаток", "Свободных денег стало меньше суммы, которую вы решили оставлять на непредвиденные расходы."))
        }
        if (input.creditCards.any { it.nextDueDate == null }) add(FinancialRecommendation("Уточнить график кредитки", "Добавьте ручную дату платежа для надёжного прогноза."))
    }

    private class MutableCard(card: CreditCard) {
        val limit = card.creditLimit
        val blocked = card.isBlocked
        private val graceEnabled = card.gracePeriodEnabled
        private var grace = card.graceEligibleDebt
        private var nonGrace = card.nonGraceDebt
        private var cash = card.cashAdvanceDebt
        private var installment = card.installmentDebt
        private var fees = card.feesAndInterestDebt + (card.currentDebt - card.graceEligibleDebt - card.nonGraceDebt - card.cashAdvanceDebt - card.installmentDebt - card.feesAndInterestDebt).coerceAtLeast(0)
        private var statementBalance = card.lastStatementBalance ?: card.graceEligibleDebt
        val debt: Long get() = grace + nonGrace + cash + installment + fees
        val available: Long get() = limit - debt

        fun addPurchase(amount: Long) {
            if (graceEnabled) grace += amount else nonGrace += amount
        }

        fun addFee(amount: Long) {
            fees += amount
        }

        fun addInterest(amount: Long) {
            fees += amount
        }

        fun isStatementDate(card: CreditCard, date: LocalDate): Boolean {
            val statementDay = card.statementDay ?: return false
            return date.dayOfMonth == statementDay.coerceAtMost(date.lengthOfMonth())
        }

        fun captureStatement() {
            statementBalance = grace
        }

        fun asProjectionCard(card: CreditCard): CreditCard =
            card.copy(currentDebt = debt, graceEligibleDebt = grace, lastStatementBalance = statementBalance)

        fun dailyInterest(card: CreditCard): Long =
            MoneyMath.dailyInterest(nonGrace, card.interestRateAprBasisPoints ?: 0) +
                MoneyMath.dailyInterest(cash, card.cashAdvanceAprBasisPoints ?: card.interestRateAprBasisPoints ?: 0)

        fun applyPayment(amount: Long) {
            statementBalance = MoneyMath.clampNonNegative(statementBalance - amount)
            var left = amount
            left = consume(left, { fees }, { fees = it })
            left = consume(left, { cash }, { cash = it })
            left = consume(left, { nonGrace }, { nonGrace = it })
            left = consume(left, { installment }, { installment = it })
            consume(left, { grace }, { grace = it })
        }

        fun applyRefund(amount: Long) {
            statementBalance = MoneyMath.clampNonNegative(statementBalance - amount)
            var left = amount
            left = consume(left, { grace }, { grace = it })
            left = consume(left, { nonGrace }, { nonGrace = it })
            left = consume(left, { cash }, { cash = it })
            left = consume(left, { installment }, { installment = it })
            consume(left, { fees }, { fees = it })
        }

        private fun consume(amount: Long, current: () -> Long, set: (Long) -> Unit): Long {
            val used = minOf(amount, current())
            set(current() - used)
            return amount - used
        }
    }
    private data class SpendOutcome(val liquid: Long)
    private data class SimulationRun(val days: List<DailyProjection>, val initialDebt: Long, val criticalFailure: Boolean, val gracePeriodFailure: Boolean)
}

package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import java.time.LocalDate

data class DebtAllocation(
    val sourceId: String,
    val amount: Long,
    val reason: String,
)

data class DebtAllocationResult(
    val allocations: List<DebtAllocation>,
    val remainingMoney: Long,
    val deficit: Long,
)

class DebtAllocationEngine(private val creditCardEngine: CreditCardEngine = CreditCardEngine()) {
    fun allocate(
        availableMoney: Long,
        today: LocalDate,
        cards: List<CreditCard>,
        debts: List<DebtInstrument>,
        strategy: UserFinancialStrategy,
    ): DebtAllocationResult {
        var remaining = availableMoney.coerceAtLeast(0)
        val allocations = mutableListOf<DebtAllocation>()
        val required = buildList {
            debts.forEach { debt ->
                debt.paymentSchedule.filter { !it.isPaid && !it.date.isBefore(today) }.forEach {
                    add(Candidate(debt.id, it.amount, it.date, "Обязательный платёж: ${debt.name}", debt.interestRateAprBasisPoints ?: 0, 0))
                }
            }
            cards.forEach { card ->
                val due = card.nextDueDate ?: today.plusYears(1)
                val minimum = creditCardEngine.minimumPayment(card, due)
                if (minimum > 0) add(Candidate(card.id, minimum, due, "Минимальный платёж: ${card.name}", card.interestRateAprBasisPoints ?: 0, 1))
                if (strategy.preserveGracePeriod) {
                    val grace = creditCardEngine.gracePaymentRequired(card, due)
                    if (grace > minimum) add(Candidate(card.id, grace - minimum, due, "Сохранить льготный период: ${card.name}", card.interestRateAprBasisPoints ?: 0, 2))
                }
            }
        }.sortedWith(compareBy<Candidate> { it.priority }.thenBy { it.dueDate }.thenByDescending { it.apr })

        required.forEach { candidate ->
            val amount = minOf(remaining, candidate.amount)
            if (amount > 0) {
                allocations += DebtAllocation(candidate.id, amount, candidate.reason)
                remaining -= amount
            }
        }

        if (remaining > 0 && strategy.type !in setOf(StrategyType.PAY_ONLY_REQUIRED, StrategyType.AVOID_OVERDUE_ONLY)) {
            val expensive = (
                cards.filter { it.currentDebt > 0 }.map {
                    ExtraTarget(it.id, it.currentDebt, it.interestRateAprBasisPoints ?: 0, 0, "Досрочно в дорогую кредитку: ${it.name}")
                } + debts.filter { it.remainingPrincipal > 0 && it.earlyRepaymentAllowed }.map {
                    ExtraTarget(
                        it.id, it.remainingPrincipal, it.interestRateAprBasisPoints ?: 0,
                        FeeRuleEvaluator.calculate(it.earlyRepaymentFee, it.remainingPrincipal),
                        "Досрочно в дорогой долг: ${it.name}",
                    )
                }
            ).maxByOrNull { it.apr }
            if (expensive != null) {
                val principalPayment = minOf((remaining - expensive.fee).coerceAtLeast(0), expensive.debt)
                if (principalPayment > 0) {
                    val total = principalPayment + expensive.fee
                    allocations += DebtAllocation(expensive.id, total, "${expensive.reason}; комиссия ${expensive.fee}")
                    remaining -= total
                }
            }
        }
        val totalRequired = required.sumOf { it.amount }
        return DebtAllocationResult(allocations, remaining, (totalRequired - availableMoney).coerceAtLeast(0))
    }

    private data class Candidate(val id: String, val amount: Long, val dueDate: LocalDate, val reason: String, val apr: Int, val priority: Int)
    private data class ExtraTarget(val id: String, val debt: Long, val apr: Int, val fee: Long, val reason: String)
}

package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import java.time.LocalDate
import java.time.YearMonth

data class PeriodReport(
    val plannedDiscretionary: Long,
    val actualDiscretionary: Long,
    val totalExpenses: Long,
    val creditCardExpenses: Long,
    val categoryTotals: Map<ExpenseCategory, Long>,
    val overrunCategories: List<ExpenseCategory>,
    val debtStart: Long?,
    val debtEnd: Long?,
    val limitStart: Long?,
    val limitEnd: Long?,
    val riskFlags: List<FinancialRiskFlag>,
)

class ReportEngine {
    fun weekly(today: LocalDate, expenses: List<Expense>, projection: FinancialProjectionResult): PeriodReport =
        build(today.minusDays(6), today, expenses, projection)

    fun monthly(month: YearMonth, expenses: List<Expense>, projection: FinancialProjectionResult): PeriodReport =
        build(month.atDay(1), month.atEndOfMonth(), expenses, projection)

    private fun build(start: LocalDate, end: LocalDate, expenses: List<Expense>, projection: FinancialProjectionResult): PeriodReport {
        val actual = expenses.filter { it.date in start..end && it.status in setOf(TransactionStatus.POSTED, TransactionStatus.PENDING) }
        val days = projection.dailyProjections.filter { it.date in start..end }
        val categories = actual.groupBy { it.category }.mapValues { (_, items) -> items.sumOf { it.amount } }
        val total = actual.sumOf { it.amount }
        val average = if (categories.isEmpty()) 0 else total / categories.size
        return PeriodReport(
            plannedDiscretionary = days.sumOf { it.desiredLimitForDay ?: 0 },
            actualDiscretionary = actual.filter { it.necessity in setOf(ExpenseNecessity.DISCRETIONARY, ExpenseNecessity.IMPULSE) }.sumOf { it.amount },
            totalExpenses = total,
            creditCardExpenses = actual.filter { expense -> projection.dailyProjections.any { day -> day.events.any { event -> event.sourceId == expense.paymentSourceId && day.date == expense.date } } }.sumOf { it.amount },
            categoryTotals = categories,
            overrunCategories = categories.filterValues { it > average && average > 0 }.keys.toList(),
            debtStart = days.firstOrNull()?.totalDebt,
            debtEnd = days.lastOrNull()?.totalDebt,
            limitStart = days.firstOrNull()?.availableCreditLimit,
            limitEnd = days.lastOrNull()?.availableCreditLimit,
            riskFlags = days.flatMap { it.riskFlags }.distinct(),
        )
    }
}

package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*

class FinancialStateResolver {
    fun resolve(days: List<DailyProjection>, confidence: ForecastConfidence): FinancialState {
        val flags = days.flatMap { it.riskFlags }.distinct().toMutableList()
        if (confidence == ForecastConfidence.LOW) flags += FinancialRiskFlag.FORECAST_CONFIDENCE_LOW
        val first = days.firstOrNull()
        val last = days.lastOrNull()
        val hasDebt = (first?.totalDebt ?: 0) > 0
        val state = when {
            flags.contains(FinancialRiskFlag.OVERDUE_PAYMENT) -> FinancialPrimaryState.OVERDUE
            days.any { it.liquidMoney < 0 } -> FinancialPrimaryState.CASHFLOW_GAP
            days.any { it.availableCreditLimit < 0 } -> FinancialPrimaryState.CREDIT_LIMIT_RISK
            flags.contains(FinancialRiskFlag.UPCOMING_LARGE_PAYMENT) -> FinancialPrimaryState.FUTURE_PAYMENT_RISK
            confidence == ForecastConfidence.LOW && (days.isEmpty() || days.all { it.totalCapital == 0L && it.totalDebt == 0L && it.events.isEmpty() }) -> FinancialPrimaryState.UNKNOWN_DATA
            hasDebt && (last?.projectedEndBalance ?: 0) >= 0 -> FinancialPrimaryState.MANAGED_DEBT
            hasDebt -> FinancialPrimaryState.DEBT_SERVICE_MODE
            (last?.projectedEndBalance ?: 0) <= 0 -> FinancialPrimaryState.POSITIVE_OVERRUN_RISK
            else -> FinancialPrimaryState.POSITIVE_STABLE
        }
        val severity = when (state) {
            FinancialPrimaryState.OVERDUE, FinancialPrimaryState.CRITICAL -> RiskSeverity.CRITICAL
            FinancialPrimaryState.CASHFLOW_GAP, FinancialPrimaryState.CREDIT_LIMIT_RISK -> RiskSeverity.HIGH
            FinancialPrimaryState.FUTURE_PAYMENT_RISK, FinancialPrimaryState.POSITIVE_OVERRUN_RISK -> RiskSeverity.MEDIUM
            FinancialPrimaryState.UNKNOWN_DATA -> RiskSeverity.MEDIUM
            FinancialPrimaryState.MANAGED_DEBT, FinancialPrimaryState.DEBT_SERVICE_MODE -> RiskSeverity.LOW
            FinancialPrimaryState.POSITIVE_STABLE -> RiskSeverity.INFO
        }
        return FinancialState(state, flags.distinct(), severity, explanationFor(state))
    }

    private fun explanationFor(state: FinancialPrimaryState): String = when (state) {
        FinancialPrimaryState.POSITIVE_STABLE -> "Обязательства покрываются, желаемый план устойчив."
        FinancialPrimaryState.POSITIVE_OVERRUN_RISK -> "Текущий темп трат может съесть положительный остаток."
        FinancialPrimaryState.MANAGED_DEBT -> "Долг есть, но ближайшие платежи и финансовая траектория управляемы."
        FinancialPrimaryState.DEBT_SERVICE_MODE -> "Долг не закрывается сразу, но обслуживается по графику."
        FinancialPrimaryState.FUTURE_PAYMENT_RISK -> "Будущий крупный платёж требует резерва уже сейчас."
        FinancialPrimaryState.CASHFLOW_GAP -> "На одном из дней не хватает ликвидности для обязательств."
        FinancialPrimaryState.CREDIT_LIMIT_RISK -> "Доступный кредитный лимит может быть исчерпан."
        FinancialPrimaryState.OVERDUE -> "Есть просроченный обязательный платёж."
        FinancialPrimaryState.CRITICAL -> "Одновременно нарушено несколько обязательных условий."
        FinancialPrimaryState.UNKNOWN_DATA -> "Для надёжного прогноза недостаточно актуальных данных."
    }
}

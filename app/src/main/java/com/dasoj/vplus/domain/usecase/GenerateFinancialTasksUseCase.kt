package com.dasoj.vplus.domain.usecase

import com.dasoj.vplus.domain.model.*
import java.time.LocalDate
import java.util.UUID

class GenerateFinancialTasksUseCase {
    fun execute(projection: FinancialProjectionResult, existing: List<TaskItem>, today: LocalDate): List<TaskItem> {
        val generated = mutableListOf<TaskItem>()
        fun add(key: String, title: String, date: LocalDate, done: String) {
            if (existing.none { it.description == key && it.status != TaskStatus.DONE }) {
                generated += TaskItem(UUID.randomUUID().toString(), title, key, 15, TaskType.FINANCE, TaskImportance.HIGH, TaskStatus.TODO, date, doneDefinition = done)
            }
        }
        projection.dailyProjections.firstOrNull { day -> day.events.any { it.type == ProjectionEventType.CREDIT_CARD_PAYMENT } }?.let {
            add("auto:card-payment:${it.date}", "Проверить платёж по кредитке", it.date.minusDays(2).coerceAtLeast(today), "Платёж проверен и источник денег подтверждён")
        }
        if (FinancialRiskFlag.STALE_BALANCE in projection.riskFlags) add("auto:stale-balance", "Обновить балансы", today, "Все ключевые балансы актуальны")
        if (FinancialRiskFlag.GRACE_PERIOD_RISK in projection.riskFlags) add("auto:grace", "Проверить льготный период", today, "Сумма и дата полного погашения подтверждены")
        return generated
    }
}

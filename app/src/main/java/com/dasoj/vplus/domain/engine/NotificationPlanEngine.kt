package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import java.time.LocalDate

enum class NotificationKind { PAYMENT, CASHFLOW_GAP, STALE_BALANCE, DESIRED_LIMIT, CRITICAL_LIMIT, GRACE_PERIOD, LOW_CREDIT_LIMIT, EVENING_PLAN, WEEKEND_PLAN, WEEKLY_REPORT, MONTHLY_REPORT, REPEATED_TASK }
data class PlannedNotification(val uniqueKey: String, val kind: NotificationKind, val date: LocalDate, val title: String, val body: String, val severity: RiskSeverity)

class NotificationPlanEngine {
    fun build(projection: FinancialProjectionResult, tasks: List<TaskItem>, today: LocalDate): List<PlannedNotification> = buildList {
        projection.dailyProjections.filter { day -> day.events.any { it.mandatory } && day.date <= today.plusDays(7) }.forEach {
            add(PlannedNotification("payment:${it.date}", NotificationKind.PAYMENT, it.date.minusDays(1).coerceAtLeast(today), "Скоро обязательный платёж", "Проверьте источник денег на ${it.date}.", RiskSeverity.MEDIUM))
        }
        projection.dailyProjections.firstOrNull { it.liquidMoney < 0 }?.let {
            add(PlannedNotification("gap:${it.date}", NotificationKind.CASHFLOW_GAP, today, "Риск кассового разрыва", "На ${it.date} не хватает ${-it.liquidMoney}.", RiskSeverity.CRITICAL))
        }
        if (FinancialRiskFlag.STALE_BALANCE in projection.riskFlags) add(PlannedNotification("stale", NotificationKind.STALE_BALANCE, today, "Обновите балансы", "Прогноз опирается на устаревшие данные.", RiskSeverity.MEDIUM))
        if (FinancialRiskFlag.GRACE_PERIOD_RISK in projection.riskFlags) add(PlannedNotification("grace", NotificationKind.GRACE_PERIOD, today, "Льготный период под риском", "Проверьте сумму полного погашения.", RiskSeverity.HIGH))
        if (FinancialRiskFlag.LOW_CREDIT_LIMIT in projection.riskFlags) add(PlannedNotification("credit-limit", NotificationKind.LOW_CREDIT_LIMIT, today, "Низкий кредитный лимит", "Доступный платёжный ресурс почти исчерпан.", RiskSeverity.HIGH))
        if (projection.primaryState != FinancialPrimaryState.UNKNOWN_DATA && projection.desiredDailyLimit == 0L) add(PlannedNotification("desired-limit:$today", NotificationKind.DESIRED_LIMIT, today, "Желаемый лимит исчерпан", "Свободные траты сегодня ухудшают желаемый план.", RiskSeverity.MEDIUM))
        if (projection.primaryState != FinancialPrimaryState.UNKNOWN_DATA && projection.criticalDailyLimit == 0L) add(PlannedNotification("critical-limit:$today", NotificationKind.CRITICAL_LIMIT, today, "Критический лимит исчерпан", "Новые свободные траты создают обязательный риск.", RiskSeverity.HIGH))
        add(PlannedNotification("evening:$today", NotificationKind.EVENING_PLAN, today, "Вечерний план", "Выберите одно маленькое дело перед отдыхом.", RiskSeverity.INFO))
        if (today.dayOfWeek.value == 5) add(PlannedNotification("weekend:${today}", NotificationKind.WEEKEND_PLAN, today, "Собрать выходные", "Выберите до трёх активных задач на день.", RiskSeverity.INFO))
        if (today.dayOfWeek.value == 7) add(PlannedNotification("weekly:${today}", NotificationKind.WEEKLY_REPORT, today, "Недельный отчёт готов", "Проверьте план/факт, долг и будущие риски.", RiskSeverity.INFO))
        if (today.dayOfMonth == today.lengthOfMonth()) add(PlannedNotification("monthly:${today}", NotificationKind.MONTHLY_REPORT, today, "Месячный отчёт готов", "Посмотрите динамику долга и лимитов.", RiskSeverity.INFO))
        tasks.filter { it.movedCount >= 3 && it.status != TaskStatus.DONE }.forEach {
            add(PlannedNotification("task:${it.id}", NotificationKind.REPEATED_TASK, today, "Задача часто переносится", "Решите, нужна ли задача «${it.title}».", RiskSeverity.LOW))
        }
    }.distinctBy { it.uniqueKey }
}

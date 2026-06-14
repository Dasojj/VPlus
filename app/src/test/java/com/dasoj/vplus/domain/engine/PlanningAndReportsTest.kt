package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PlanningAndReportsTest {
    private val today = LocalDate.of(2026, 6, 13)

    @Test
    fun `notification plan deduplicates risk notifications`() {
        val day = DailyProjection(today, -100, 0, 0, 0, 0, 0, projectedEndBalance = -100, riskFlags = listOf(FinancialRiskFlag.STALE_BALANCE), events = emptyList())
        val result = FinancialProjectionResult(Instant.now(), today, today, listOf(day), 0, 0, FinancialPrimaryState.CASHFLOW_GAP, listOf(FinancialRiskFlag.STALE_BALANCE), ForecastConfidence.LOW, emptyList(), emptyList())
        val notifications = NotificationPlanEngine().build(result, emptyList(), today)
        assertEquals(notifications.size, notifications.distinctBy { it.uniqueKey }.size)
        assertTrue(notifications.any { it.kind == NotificationKind.CASHFLOW_GAP })
    }

    @Test
    fun `task planner rejects fourth active task`() {
        val tasks = (1..4).map { TaskItem("$it", "T$it", type = TaskType.HOME, importance = TaskImportance.NORMAL, status = TaskStatus.TODO, plannedDate = today) }
        assertTrue(TaskPlanningEngine().validatePlan(tasks, today).isNotEmpty())
    }

    @Test
    fun `unknown data does not create false zero limit warning`() {
        val result = FinancialProjectionResult(Instant.now(), today, today, emptyList(), 0, 0, FinancialPrimaryState.UNKNOWN_DATA, emptyList(), ForecastConfidence.LOW, emptyList(), emptyList())
        val notifications = NotificationPlanEngine().build(result, emptyList(), today)
        assertTrue(notifications.none { it.kind == NotificationKind.DESIRED_LIMIT || it.kind == NotificationKind.CRITICAL_LIMIT })
    }
}

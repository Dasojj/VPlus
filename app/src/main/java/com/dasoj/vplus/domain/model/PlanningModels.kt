package com.dasoj.vplus.domain.model

import java.time.LocalDate

enum class TaskType { HOME, WORK, PROJECT, HEALTH, FINANCE, REST, OTHER }
enum class TaskImportance { LOW, NORMAL, HIGH, CRITICAL }
enum class TaskStatus { BACKLOG, TODO, IN_PROGRESS, DONE, MOVED, CANCELLED }
data class TaskItem(
    val id: String, val title: String, val description: String? = null, val estimateMinutes: Int? = null,
    val type: TaskType, val importance: TaskImportance, val status: TaskStatus,
    val plannedDate: LocalDate? = null, val movedCount: Int = 0, val doneDefinition: String? = null,
)
data class EveningPlan(
    val date: LocalDate, val primaryTaskId: String?, val secondaryTaskId: String? = null,
    val minimumAction: String, val eveningBudget: Long, val primaryDone: Boolean = false,
    val secondaryDone: Boolean = false,
) {
    val daySaved: Boolean get() = primaryDone
}

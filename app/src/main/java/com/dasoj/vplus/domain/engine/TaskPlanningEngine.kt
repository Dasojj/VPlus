package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.TaskItem
import com.dasoj.vplus.domain.model.TaskStatus
import java.time.LocalDate

class TaskPlanningEngine {
    fun validatePlan(tasks: List<TaskItem>, date: LocalDate): List<String> {
        val active = tasks.filter { it.plannedDate == date && it.status in setOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS) }
        return buildList {
            if (active.size > 3) add("На день можно запланировать максимум 3 активные задачи.")
            if (active.count { (it.estimateMinutes ?: 0) >= 120 } > 1) add("На день можно запланировать максимум 1 крупную задачу.")
            if (active.any { it.movedCount >= 3 }) add("Есть задача, которую переносили 3 раза. Проверьте, нужна ли она.")
        }
    }

    fun move(task: TaskItem, status: TaskStatus, date: LocalDate? = task.plannedDate): TaskItem =
        task.copy(status = status, plannedDate = date, movedCount = task.movedCount + if (status == TaskStatus.MOVED) 1 else 0)
}

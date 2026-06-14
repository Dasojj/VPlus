package com.dasoj.vplus.core.date

import com.dasoj.vplus.domain.model.RecurrenceFrequency
import com.dasoj.vplus.domain.model.RecurrenceRule
import java.time.LocalDate

fun occursOn(start: LocalDate, recurrence: RecurrenceRule?, date: LocalDate): Boolean {
    if (date < start || recurrence?.endDate?.let { date > it } == true) return false
    if (recurrence == null) return date == start
    var cursor = start
    while (cursor < date) {
        cursor = when (recurrence.frequency) {
            RecurrenceFrequency.DAILY -> cursor.plusDays(recurrence.interval.toLong())
            RecurrenceFrequency.WEEKLY -> cursor.plusWeeks(recurrence.interval.toLong())
            RecurrenceFrequency.MONTHLY -> cursor.plusMonths(recurrence.interval.toLong())
            RecurrenceFrequency.YEARLY -> cursor.plusYears(recurrence.interval.toLong())
        }
    }
    return cursor == date
}

fun RecurrenceRule.encode(): String = listOf(frequency.name, interval.toString(), endDate?.toString().orEmpty()).joinToString(":")

fun decodeRecurrence(value: String?): RecurrenceRule? {
    if (value.isNullOrBlank()) return null
    val parts = value.split(":")
    return runCatching {
        RecurrenceRule(
            frequency = RecurrenceFrequency.valueOf(parts[0]),
            interval = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            endDate = parts.getOrNull(2)?.takeIf(String::isNotBlank)?.let(LocalDate::parse),
        )
    }.getOrNull()
}

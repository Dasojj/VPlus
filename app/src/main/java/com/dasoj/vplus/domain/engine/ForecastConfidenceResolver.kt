package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.domain.model.ForecastConfidence
import com.dasoj.vplus.domain.model.IncomeConfidence
import com.dasoj.vplus.domain.model.ProjectionInput
import java.time.Duration
import java.time.Instant

class ForecastConfidenceResolver {
    fun resolve(input: ProjectionInput, now: Instant = Instant.now()): ForecastConfidence {
        var issues = 0
        if (input.accounts.isEmpty() && input.creditCards.isEmpty()) issues += 3
        if (input.incomes.isEmpty()) issues += 1
        issues += input.accounts.count { Duration.between(it.updatedAt, now).toDays() > input.staleAfterDays }
        issues += input.creditCards.count {
            Duration.between(it.updatedAt, now).toDays() > input.staleAfterDays ||
                it.interestRateAprBasisPoints == null ||
                it.nextDueDate == null
        }
        issues += input.debts.count { it.paymentSchedule.isEmpty() }
        issues += input.incomes.count { !it.isReceived && it.confidence != IncomeConfidence.GUARANTEED }
        return when {
            issues == 0 -> ForecastConfidence.HIGH
            issues <= 2 -> ForecastConfidence.MEDIUM
            else -> ForecastConfidence.LOW
        }
    }
}

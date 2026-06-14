package com.dasoj.vplus.domain.engine

import com.dasoj.vplus.core.money.MoneyMath
import com.dasoj.vplus.domain.model.FeeRule

object FeeRuleEvaluator {
    fun calculate(rule: FeeRule?, baseAmount: Long): Long = when (rule) {
        null -> 0
        is FeeRule.Fixed -> rule.amount
        is FeeRule.Percent -> MoneyMath.percentOf(baseAmount, rule.basisPoints)
            .coerceAtLeast(rule.minimum)
            .let { value -> rule.maximum?.let(value::coerceAtMost) ?: value }
        is FeeRule.FixedPlusPercent -> rule.fixed + MoneyMath.percentOf(baseAmount, rule.basisPoints)
    }
}

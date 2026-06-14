package com.dasoj.vplus.core.money

import kotlin.math.max

object MoneyMath {
    const val BASIS_POINTS = 10_000L
    const val DAYS_IN_YEAR = 365L

    fun percentOf(amount: Long, basisPoints: Int): Long {
        if (amount <= 0 || basisPoints <= 0) return 0
        return divideRoundUp(amount * basisPoints, BASIS_POINTS)
    }

    fun dailyInterest(amount: Long, aprBasisPoints: Int): Long {
        if (amount <= 0 || aprBasisPoints <= 0) return 0
        return divideRoundUp(amount * aprBasisPoints, BASIS_POINTS * DAYS_IN_YEAR)
    }

    fun divideRoundUp(value: Long, divisor: Long): Long =
        if (value <= 0) 0 else (value + divisor - 1) / divisor

    fun clampNonNegative(value: Long): Long = max(0, value)
}

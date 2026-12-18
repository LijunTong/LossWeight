package com.joont.loseweight.domain.rules

import kotlin.math.roundToInt

/** PRD FR-06：按目录 MET 中间值估算总消耗，仅作记录参考，绝不回补摄入预算。 */
object ExerciseCalculator {
    fun estimateKcal(met: Double, weightKg: Double, minutes: Int): Int {
        require(met.isFinite() && met >= 0.0) { "MET must be non-negative" }
        require(weightKg.isFinite() && weightKg > 0.0) { "weight must be positive" }
        require(minutes >= 0) { "minutes must be non-negative" }
        return (met * 3.5 * weightKg / 200.0 * minutes).roundToInt()
    }
}

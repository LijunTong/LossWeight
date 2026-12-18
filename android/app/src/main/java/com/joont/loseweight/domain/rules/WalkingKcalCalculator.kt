package com.joont.loseweight.domain.rules

/** PRD FR-06：把步数折算为等效步行分钟并复用 MET 公式，仅作独立摘要，绝不回补摄入预算。 */
object WalkingKcalCalculator {
    const val STEPS_PER_MINUTE = 100
    const val WALKING_MET = 3.5

    /** 以中等步速把步数折算为整分钟，向下取整；负步数拒绝。 */
    fun equivalentMinutes(steps: Int): Int {
        require(steps >= 0) { "steps must be non-negative" }
        return steps / STEPS_PER_MINUTE
    }

    /** 用目录「步行」中间值估算走路消耗 kcal；体重与分钟校验交由 ExerciseCalculator。 */
    fun estimateKcal(steps: Int, weightKg: Double): Int =
        ExerciseCalculator.estimateKcal(WALKING_MET, weightKg, equivalentMinutes(steps))
}

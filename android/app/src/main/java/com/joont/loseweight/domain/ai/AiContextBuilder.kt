package com.joont.loseweight.domain.ai

import java.util.Locale

object AiContextBuilder {
    fun build(input: AiHealthContextInput, scope: AiContextScope): AiContextSnapshot {
        val lines = mutableListOf<String>()
        val included = mutableListOf<String>()
        if (input.targetKcal != null && input.proteinG != null && input.fatG != null && input.carbsG != null) {
            lines += "每日目标：${input.targetKcal} kcal，蛋白质 ${input.proteinG} g，脂肪 ${input.fatG} g，碳水 ${input.carbsG} g。"
            included += "每日目标"
        }
        if (input.currentWeightKg != null) {
            val goal = input.goalWeightKg?.let { "，目标 ${one(it)} kg" }.orEmpty()
            val change = input.sevenDayChangeKg?.let { "，近 7 日变化 ${signed(it)} kg" }.orEmpty()
            lines += "体重：当前 ${one(input.currentWeightKg)} kg$goal$change。"
            included += "体重摘要"
        }
        if (input.todayConsumedKcal != null) {
            val protein = input.todayProteinG?.let { "，蛋白质 ${one(it)} g" }.orEmpty()
            lines += "今日已摄入：${input.todayConsumedKcal} kcal$protein。"
            included += "今日摄入"
        }
        if (scope == AiContextScope.DETAILED) {
            val parts = mutableListOf<String>()
            input.effectiveDietDays14?.let { parts += "有效饮食日 $it 天" }
            input.averageIntake14?.let { parts += "日均摄入 $it kcal" }
            input.averageProtein14?.let { parts += "日均蛋白质 ${one(it)} g" }
            input.exerciseMinutes14?.let { parts += "运动 $it 分钟" }
            if (parts.isNotEmpty()) {
                lines += "近 14 天：${parts.joinToString("，")}。"
                included += "近 14 天摘要"
            }
        }
        return AiContextSnapshot(lines.joinToString("\n"), included)
    }

    private fun one(value: Double): String = String.format(Locale.US, "%.1f", value)
    private fun signed(value: Double): String = (if (value > 0) "+" else "") + one(value)
}

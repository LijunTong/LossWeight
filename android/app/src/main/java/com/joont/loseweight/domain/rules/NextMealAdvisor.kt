package com.joont.loseweight.domain.rules

data class NextMealSuggestion(
    val title: String,
    val detail: String,
    val estimatedKcal: IntRange?,
    val estimatedProteinG: IntRange?,
)

/** 只给下一顿的方向与粗略范围，不按运动消耗加餐，也不在超预算时建议补偿。 */
object NextMealAdvisor {
    fun advise(
        targetKcal: Int,
        consumedKcal: Int,
        targetProteinG: Int,
        consumedProteinG: Double,
    ): NextMealSuggestion {
        require(targetKcal > 0) { "目标热量必须为正" }
        require(consumedKcal >= 0) { "已摄入热量不能为负" }
        val remaining = targetKcal - consumedKcal
        if (remaining <= 0) {
            val detail = if (consumedKcal > targetKcal) {
                "今天已超出预算，下一餐照常按时吃，不需要跳餐或补偿性节食。可以选一份蛋白质和多一些蔬菜，吃到舒服就好。"
            } else {
                "今天的预算刚刚好。下一餐照常按时吃，不需要跳餐或补偿；可以选一份蛋白质和多一些蔬菜，慢慢吃。"
            }
            return NextMealSuggestion("下一餐照常吃", detail, null, null)
        }
        val proteinGap = targetProteinG - consumedProteinG
        val proteinHint = if (proteinGap > 5) "蛋白质还可以补一点，优先选鸡蛋、鱼虾、豆制品或瘦肉。" else ""
        val suggestion = when {
            remaining >= 500 -> NextMealSuggestion(
                title = "下一顿，可以这样搭",
                detail = "一掌心蛋白质、一拳主食、两拳蔬菜，烹调少油。蛋白质约 25–30 g，热量约 450–500 kcal。" + proteinHint,
                estimatedKcal = 450..500,
                estimatedProteinG = 25..30,
            )
            remaining >= 300 -> NextMealSuggestion(
                title = "下一顿，吃个均衡组合",
                detail = "一掌心蛋白质、一拳主食、一到两拳蔬菜。蛋白质约 22–28 g，热量约 280–${remaining.coerceAtMost(450)} kcal。" + proteinHint,
                estimatedKcal = 280..remaining.coerceAtMost(450),
                estimatedProteinG = 22..28,
            )
            remaining >= 150 -> NextMealSuggestion(
                title = "下一顿，轻一点也够",
                detail = "一份蛋白质配一到两拳蔬菜，主食取小份。蛋白质约 12–18 g，热量约 150–${remaining.coerceAtMost(280)} kcal。" + proteinHint,
                estimatedKcal = 150..remaining.coerceAtMost(280),
                estimatedProteinG = 12..18,
            )
            remaining >= 80 -> NextMealSuggestion(
                title = "如果有点饿，先垫一小份",
                detail = "选一小份蛋白质或蔬菜，慢慢吃。蛋白质约 5–10 g，热量约 80–$remaining kcal。" + proteinHint,
                estimatedKcal = 80..remaining,
                estimatedProteinG = 5..10,
            )
            else -> NextMealSuggestion(
                title = "剩下一点空间，不用算得太细",
                detail = "如果只是有点饿，可以先吃一小份蔬菜或蛋白质；如果还饿，下一餐照常吃，不用硬扛。" + proteinHint,
                estimatedKcal = null,
                estimatedProteinG = 5..10,
            )
        }
        return suggestion
    }
}

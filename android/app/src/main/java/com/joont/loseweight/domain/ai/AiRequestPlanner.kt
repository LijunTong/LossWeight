package com.joont.loseweight.domain.ai

data class AiRequestPlan(
    val includeHealthSummary: Boolean,
    val guidanceTask: AiInsightTask?,
    val shouldBufferResponse: Boolean,
)

/** 决定本次问题是否需要把用户自己的健康摘要发给模型。 */
object AiRequestPlanner {
    private val personalQuestionMarkers = listOf(
        "我的",
        "帮我总结",
        "帮我看",
        "帮我分析",
        "我今天",
        "我今日",
        "我昨天",
        "我昨晚",
        "我前天",
        "我最近",
        "我吃了",
        "我喝了",
        "我运动",
        "我体重",
        "我腰围",
        "我还剩",
        "我还能",
        "我该",
        "下一餐",
        "下一顿",
        "接下来",
        "怎么调",
        "怎么调整",
        "阶段总结",
        "阶段回顾",
        "这阶段",
        "总结阶段",
        "体重趋势",
        "体重变化",
        "体重不降",
        "体重没变",
        "掉秤",
        "平台期",
        "热量预算",
        "营养评估",
        "蛋白质达标",
        "还能吃",
        "还剩",
        "吃了什么",
        "喝了多少",
        "走了多少",
        "步数",
        "腰围记录",
        "称重记录",
        "今日摄入",
        "今天摄入",
        "最近摄入",
        "最近体重",
    )

    fun plan(
        userText: String,
        scope: AiContextScope,
        requestedTask: AiInsightTask?,
    ): AiRequestPlan {
        if (requestedTask != null) {
            return AiRequestPlan(
                includeHealthSummary = true,
                guidanceTask = requestedTask,
                shouldBufferResponse = true,
            )
        }
        if (!requiresLocalContext(userText)) {
            return AiRequestPlan(
                includeHealthSummary = false,
                guidanceTask = null,
                shouldBufferResponse = false,
            )
        }
        val guidanceTask = if (scope == AiContextScope.GUIDED) AiInsightTask.GENERAL_ADVICE else null
        return AiRequestPlan(
            includeHealthSummary = true,
            guidanceTask = guidanceTask,
            shouldBufferResponse = guidanceTask != null,
        )
    }

    fun requiresLocalContext(userText: String): Boolean {
        val normalized = userText.trim().lowercase()
        if (normalized.isBlank()) return false
        return personalQuestionMarkers.any(normalized::contains)
    }
}

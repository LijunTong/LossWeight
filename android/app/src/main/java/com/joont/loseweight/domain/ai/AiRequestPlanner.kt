package com.joont.loseweight.domain.ai

data class AiRequestPlan(
    val includeHealthSummary: Boolean,
    val guidanceTask: AiInsightTask?,
    val shouldBufferResponse: Boolean,
    val requiresLocalDataConsent: Boolean,
)

/** 决定本次问题是否需要把用户自己的健康摘要发给模型。 */
object AiRequestPlanner {
    private val recordPatterns = listOf(
        Regex("""(?:我|本人|今天|今日|昨天|昨晚|前天).{0,16}(?:吃|喝|跑|走|骑|游泳|跳绳|爬楼|运动|锻炼|称|体重|腰围).{0,20}(?:[\d一二两三四五六七八九十半]|了|过)"""),
        Regex("""(?:早餐|午餐|晚餐|加餐).{0,12}(?:吃|喝).{0,20}[\d一二两三四五六七八九十半]"""),
        Regex("""(?:帮我记|帮我记录|记一下|记录一下|记下).{0,24}(?:吃|喝|跑|走|运动|体重|腰围|饮水|水)"""),
    )
    private val questionPattern = Regex("""[?？]|吗|多少|怎么|能不能|可不可以|要不要|是否""")
    private val localAnalysisMarkers = listOf(
        "我的",
        "帮我总结",
        "帮我看",
        "帮我分析",
        "帮我评估",
        "我这几天",
        "我今天",
        "我今日",
        "我昨天",
        "我昨晚",
        "我前天",
        "我最近",
        "饮食习惯",
        "需要改变",
        "怎么改善",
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
        "热量够不够",
        "蛋白质够不够",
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
        requestedTask: AiInsightTask?,
    ): AiRequestPlan {
        if (requestedTask != null) {
            return AiRequestPlan(
                includeHealthSummary = true,
                guidanceTask = requestedTask,
                shouldBufferResponse = true,
                requiresLocalDataConsent = false,
            )
        }
        val normalized = userText.trim()
        if (normalized.isBlank()) {
            return AiRequestPlan(
                includeHealthSummary = false,
                guidanceTask = null,
                shouldBufferResponse = false,
                requiresLocalDataConsent = false,
            )
        }
        val isRecordStatement = !questionPattern.containsMatchIn(normalized) &&
            recordPatterns.any { it.containsMatchIn(normalized) }
        if (isRecordStatement) {
            return AiRequestPlan(
                includeHealthSummary = true,
                guidanceTask = null,
                shouldBufferResponse = false,
                requiresLocalDataConsent = false,
            )
        }
        if (requiresLocalContext(normalized)) {
            return AiRequestPlan(
                includeHealthSummary = false,
                guidanceTask = null,
                shouldBufferResponse = false,
                requiresLocalDataConsent = true,
            )
        }
        return AiRequestPlan(
            includeHealthSummary = false,
            guidanceTask = null,
            shouldBufferResponse = false,
            requiresLocalDataConsent = false,
        )
    }

    fun requiresLocalContext(userText: String): Boolean {
        val normalized = userText.trim().lowercase()
        if (normalized.isBlank()) return false
        return localAnalysisMarkers.any(normalized::contains)
    }

    fun taskForLocalAnalysis(userText: String): AiInsightTask {
        val normalized = userText.trim().lowercase()
        return when {
            listOf("下一餐", "下一顿", "还能吃", "还能喝").any(normalized::contains) ->
                AiInsightTask.NEXT_MEAL
            listOf(
                "体重趋势",
                "体重变化",
                "体重不降",
                "体重没变",
                "掉秤",
                "平台期",
                "最近体重",
                "称重记录",
                "腰围记录",
            ).any(normalized::contains) -> AiInsightTask.WEIGHT_TREND
            listOf("阶段回顾", "回顾这阶段").any(normalized::contains) ->
                AiInsightTask.STAGE_REVIEW_SUMMARY
            listOf("阶段总结", "总结阶段", "这阶段", "帮我总结").any(normalized::contains) ->
                AiInsightTask.PERIOD_SUMMARY
            else -> AiInsightTask.NEXT_STEP
        }
    }
}

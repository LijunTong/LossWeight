package com.joont.loseweight.domain.ai

internal object AiGeneralAdviceFallback {
    fun forTask(
        task: AiInsightTask,
        diagnosticDetail: String,
    ): AiInsightResponseResult.Validated {
        val (title, body) = when (task) {
            AiInsightTask.NEXT_MEAL -> "先用均衡搭配起步" to
                "今天还没有可参考的饮食记录。下一餐可以先按一个简单思路搭配：\n\n" +
                "- 选一份蛋白质，如蛋、鱼、肉或豆制品\n" +
                "- 加一份蔬菜\n" +
                "- 配一份主食\n\n先选方便获得、能坚持的组合。"
            AiInsightTask.NEXT_STEP -> "先从容易做到的一步开始" to
                "目前记录还不够多，不需要一次改很多。可以先做其中一件：\n\n" +
                "- 每餐补一份蛋白质\n" +
                "- 吃饭时加一份蔬菜\n" +
                "- 今天先记下一顿正餐"
            AiInsightTask.PERIOD_SUMMARY -> "先开始稳定记录" to
                "现在还没有足够的阶段记录做总结。可以先连续记几天饮食和体重，再回来看看变化。"
            AiInsightTask.WEIGHT_TREND -> "先建立称重节奏" to
                "现在还没有足够的体重记录判断趋势。可以每周固定几天，在相近时段称重并记录，先看连续变化。"
            AiInsightTask.STAGE_REVIEW_SUMMARY -> "先补齐最近记录" to
                "最近可用于回顾的记录还不足。先记几天饮食、体重和活动，再回来做阶段回顾会更可靠。"
            AiInsightTask.GENERAL_ADVICE -> "从容易坚持的小调整开始" to
                "本机记录还不够，可以先选一件不费力的小调整：\n\n" +
                "- 每餐补一份蛋白质\n" +
                "- 加一份蔬菜\n" +
                "- 今天安排一次短暂活动"
        }
        val displayText = "目前没有足够的本机记录，先给你一些通用建议。"
        val envelope = AiEnvelope(
            kind = AiResponseKind.INSIGHT,
            text = displayText,
            insight = AiInsight(
                task = task,
                primary = AiInsightSuggestion(
                    title = title,
                    bodyMarkdown = body,
                    evidenceIds = emptyList(),
                ),
                alternatives = emptyList(),
                nextStepFocus = null,
            ),
        )
        return AiInsightResponseResult.Validated(
            displayText = displayText,
            structuredJson = AiStoredEnvelopeCodec.encode(envelope, emptyList(), null),
            diagnosticCode = "AI_GENERAL_ADVICE_FALLBACK",
            diagnosticDetail = diagnosticDetail,
        )
    }
}

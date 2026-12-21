package com.joont.loseweight.domain.ai

/** 模型只声称“已记录”却没有返回 drafts 时，为明确的常见运动记录补回待确认草稿。 */
object AiRecordRecoveryRules {
    private val durationPattern = Regex("""(\d{1,4})\s*(?:分钟|min(?:ute)?s?)""", RegexOption.IGNORE_CASE)
    private val claimPatterns = listOf(
        Regex("""(?:帮你|给你|已经|已).{0,6}(?:记下|记录|保存)"""),
        Regex("""(?:记下|已记下|已记录|记好了|已保存)"""),
    )
    private val assistantRefusals = listOf(
        "无法记录", "没有记录", "未记录", "不能记录", "不会记录",
        "没有记下", "还没记下", "没记下", "尚未记录", "尚未记下",
        "没有保存", "未保存", "未能记下", "没有生成",
    )
    private val userNegations = listOf(
        "不要记", "别记", "不用记", "先不记",
        "不要保存", "别保存", "不用保存", "没让你记",
        "只是问", "只是想知道",
    )
    private val questions = Regex("""[?？]|吗|怎么|多少|能不能|可不可以|要不要|是否""")
    private val exerciseNames = listOf(
        Regex("""快走""") to "快走",
        Regex("""慢跑""") to "慢跑",
        Regex("""跑""") to "跑步",
        Regex("""骑行|骑车""") to "骑行",
        Regex("""游泳""") to "游泳",
        Regex("""跳绳""") to "跳绳",
        Regex("""爬楼梯|爬楼""") to "爬楼梯",
        Regex("""力量训练|力量|撸铁""") to "力量训练",
        Regex("""高强度间歇|hiit""", RegexOption.IGNORE_CASE) to "高强度间歇",
        Regex("""羽毛球""") to "羽毛球",
        Regex("""瑜伽""") to "瑜伽",
        Regex("""拉伸""") to "拉伸",
        Regex("""步行|走路|走了""") to "步行",
    )

    fun recover(
        userText: String,
        assistantText: String,
        existingStructuredJson: String? = null,
    ): AiEnvelope? {
        val existing = existingStructuredJson
            ?.takeIf(String::isNotBlank)
            ?.let { (AiEnvelopeParser.parse(it) as? AiParseResult.Success)?.envelope }
        if (existing?.kind == AiResponseKind.RECORD_DRAFTS) return null
        val user = userText.trim()
        val assistant = assistantText.trim()
        if (user.isBlank() || assistant.isBlank()) return null
        if (questions.containsMatchIn(user)) return null
        if (userNegations.any(user::contains) || assistantRefusals.any(assistant::contains)) return null
        if (claimPatterns.none { it.containsMatchIn(assistant) }) return null
        val duration = durationPattern.find(user)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 1..1440 }
            ?: return null
        val activity = exerciseNames.firstOrNull { (pattern, _) -> pattern.containsMatchIn(user) }
            ?.second
            ?: return null
        val date = when {
            "前天" in user || "前日" in user -> "前天"
            "昨天" in user || "昨日" in user -> "昨天"
            else -> null
        }
        return AiEnvelope(
            kind = AiResponseKind.RECORD_DRAFTS,
            text = "已识别到运动记录，请确认后记录。",
            drafts = listOf(
                ExerciseDraft(
                    date = date,
                    typeId = null,
                    name = activity,
                    durationMin = duration,
                ),
            ),
        )
    }
}

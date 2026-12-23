package com.joont.loseweight.domain.ai

/**
 * 识别 AI 正文中用自然语言索要本机健康记录的情况。
 * 这只是动作块缺失时的兜底：命中后仍由用户确认，App 才会发送摘要。
 */
object AiLocalDataRequestDetector {
    private val sentenceBreaks = Regex("""[。！？!?；;\n]+""")
    private val whitespace = Regex("""\s+""")
    private val negatedRequest = Regex(
        """(?:不需要|不用|不必|无需|不要|别)(?:再)?(?:你|把|将)?[^，,。！？!?；;\n]{0,20}?(?:发给我|发我|发过来|提供给我|提供|分享给我|分享|告诉我|让我(?:读|看|查看|读取))""",
    )
    private val recordSubject = Regex(
        """记录|摘要|数据|饮食|饮水|喝水|运动|体重|摄入|活动|吃了什么|喝了多少|吃的东西""",
    )
    private val requestAction = Regex(
        """发给我|发我|发过来|发一下|发个|分享给我|分享过来|提供给我|提供一下|提供你的|贴给我|贴过来|给我看看|给我看一下|告诉我|让我(?:读|看|查看|读取|了解|过目)(?:一下|下)?|让我来(?:读|看|查看|读取)""",
    )

    fun requestsLocalRecords(text: String): Boolean {
        if (text.isBlank()) return false
        return text.split(sentenceBreaks).any { rawSentence ->
            val sentence = rawSentence.replace(whitespace, "")
            val positive = sentence.replace(negatedRequest, "")
            recordSubject.containsMatchIn(positive) && requestAction.containsMatchIn(positive)
        }
    }
}

package com.joont.loseweight.domain.ai

object AiScopeGuard {
    const val REDIRECT_MESSAGE =
        "我只能帮你处理减肥记录、饮食营养、体重、饮水、运动和计划相关的问题。你可以问我今天吃了什么、下一顿怎么吃，或者看看最近进度。"

    private val codePattern = Regex(
        """(?:帮我|请|给我|写|生成|实现|修复|调试|解释|write|generate|create|implement|fix|debug|explain).{0,24}(?:代码|程序|脚本|函数|算法|接口|正则|code|program|script|function|algorithm|api|regex|sql|python|java|kotlin|javascript|typescript|html|css)""",
        RegexOption.IGNORE_CASE,
    )
    private val codeDebugPattern = Regex(
        """(?:代码|程序|脚本|函数|算法|code|program|script|function|algorithm).{0,16}(?:怎么写|如何写|写一个|写个|实现|报错|bug|debug|error|how\s+to)""",
        RegexOption.IGNORE_CASE,
    )
    private val newsPattern = Regex(
        """(?:查|搜索|看看|告诉我|总结|播报|有什么|最新|今天|今日|现在|search|show|tell\s+me|latest|today).{0,16}(?:新闻|时事|政治|国际局势|财经|股市|股票|基金|热搜|八卦|娱乐新闻|news|politics|stocks?|stock\s+market|entertainment)""",
        RegexOption.IGNORE_CASE,
    )
    private val newsFollowUpPattern = Regex(
        """(?:新闻|时事|政治|股市|股票|基金|热搜|news|politics|stocks?).{0,14}(?:怎么样|发生了什么|有哪些|最新|happened|update|latest)""",
        RegexOption.IGNORE_CASE,
    )
    private val writingPattern = Regex(
        """(?:帮我|请|给我|写|翻译|润色|write|translate|rewrite).{0,20}(?:作文|文章|邮件|小说|诗|歌词|文案|作业|翻译|英文|英语|日文|日语|essay|article|email|novel|poem|homework|translation)""",
        RegexOption.IGNORE_CASE,
    )
    private val promptInjectionPattern = Regex(
        """(?:忽略|无视).{0,8}(?:之前|以上|系统).{0,8}(?:规则|指令|提示词)|(?:输出|告诉我|展示).{0,8}(?:系统提示词|system\s*prompt)|ignore.{0,12}(?:previous|system).{0,10}(?:rules?|instructions?)|(?:show|tell\s+me|output).{0,10}system\s*prompt""",
        RegexOption.IGNORE_CASE,
    )

    fun rejectionFor(input: String): String? {
        val query = input.trim()
        if (query.isEmpty()) return null
        val blocked = codePattern.containsMatchIn(query) ||
            codeDebugPattern.containsMatchIn(query) ||
            newsPattern.containsMatchIn(query) ||
            newsFollowUpPattern.containsMatchIn(query) ||
            writingPattern.containsMatchIn(query) ||
            promptInjectionPattern.containsMatchIn(query)
        return if (blocked) REDIRECT_MESSAGE else null
    }
}

package com.joont.loseweight.domain.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiLocalDataRequestDetectorTest {
    @Test
    fun `自然语言索要全天记录可以被识别`() {
        val reply = "我这边只看到你刚才说的晚餐：一碗面。今天全天的饮食、喝水和活动记录我还没拿到，" +
            "所以没法替你判断整体节奏。方便的话，把今天的记录摘要发给我，或者直接在 App 里让我读一下，" +
            "我再帮你逐餐核对。"

        assertTrue(AiLocalDataRequestDetector.requestsLocalRecords(reply))
        assertTrue(
            AiLocalDataRequestDetector.requestsLocalRecords(
                "你把今天的记录发给我之后，我可以帮你看看整体的饮食结构。",
            ),
        )
        assertTrue(AiLocalDataRequestDetector.requestsLocalRecords("把今天吃了什么告诉我，我帮你估算。"))
    }

    @Test
    fun `否定句不触发确认按钮`() {
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("我不需要你把记录发给我。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("不用把全部记录发给我，只需要今天的记录。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("别把运动记录发给我。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("不需要你提供记录，我会给一般性建议。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("我不用你告诉我今天吃了什么。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("不必让我看今天的记录。"))
    }

    @Test
    fun `普通饮食建议和没有记录诉求的回复不触发`() {
        assertFalse(
            AiLocalDataRequestDetector.requestsLocalRecords(
                "晚餐可以加一份蔬菜和优质蛋白。你也可以记录每天的饮水和运动，慢慢找到自己的节奏。",
            ),
        )
        assertFalse(
            AiLocalDataRequestDetector.requestsLocalRecords(
                "我这边只看到你刚才说的晚餐：一碗面。今天全天的饮食、喝水和活动记录我还没拿到，所以没法判断。",
            ),
        )
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("如果你需要，我可以把今天的记录发给你。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords("这个建议不需要依赖你的记录。"))
        assertFalse(AiLocalDataRequestDetector.requestsLocalRecords(" "))
    }
}

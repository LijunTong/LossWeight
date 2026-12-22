package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiInsight
import com.joont.loseweight.domain.ai.AiInsightSuggestion
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiParsedReply
import com.joont.loseweight.domain.ai.AiReplyAction
import com.joont.loseweight.domain.ai.AiResponseKind
import com.joont.loseweight.domain.ai.DishEstimateDraft
import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.ai.RecipeComponentDraft
import com.joont.loseweight.domain.ai.WaterDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReplyPresentationTest {
    @Test
    fun `纯聊天正文保持普通消息且不附加任何动作卡`() {
        val parts = aiReplyParts(
            AiParsedReply(
                text = "今天辛苦了。晚饭吃点热乎的，慢慢吃就好。",
                actions = emptyList(),
            ),
        )

        assertEquals(1, parts.size)
        assertEquals("今天辛苦了。晚饭吃点热乎的，慢慢吃就好。", parts.single().text)
        assertNull(parts.single().envelope)
    }

    @Test
    fun `正文与多类动作拆成各自可确认的消息并保留动作顺序`() {
        val water = WaterDraft(date = "2026-12-23", ml = 250)
        val dish = DishEstimateDraft(
            name = "番茄炒蛋",
            components = listOf(RecipeComponentDraft(name = "番茄", grams = 200.0)),
        )
        val food = FoodDraft(
            date = "2026-12-23",
            meal = "LUNCH",
            name = "米饭",
            grams = 150.0,
            kcal = 174.0,
            proteinG = 3.9,
            fatG = 0.4,
            carbsG = 38.8,
        )

        val parts = aiReplyParts(
            AiParsedReply(
                text = "先按一碗来估算，你看要不要改。",
                actions = listOf(
                    AiReplyAction.Record(water),
                    AiReplyAction.Dish(dish),
                    AiReplyAction.Record(food),
                ),
            ),
        )

        assertEquals(3, parts.size)
        assertEquals("先按一碗来估算，你看要不要改。", parts[0].text)
        assertEquals(AiResponseKind.RECORD_DRAFTS, parts[0].envelope?.kind)
        assertEquals("先按一碗来估算，你看要不要改。", parts[0].envelope?.text)
        assertEquals(listOf(water), parts[0].envelope?.drafts)
        assertEquals("", parts[1].text)
        assertEquals(AiResponseKind.DISH_ESTIMATE, parts[1].envelope?.kind)
        assertEquals("番茄炒蛋", parts[1].envelope?.dish?.name)
        assertEquals("", parts[2].text)
        assertEquals(listOf(food), parts[2].envelope?.drafts)
    }

    @Test
    fun `只有动作没有正文时草稿卡仍可展示`() {
        val parts = aiReplyParts(
            AiParsedReply(
                text = "",
                actions = listOf(AiReplyAction.Record(WaterDraft(date = null, ml = 250))),
            ),
        )

        assertEquals(1, parts.size)
        assertEquals("", parts.single().text)
        assertEquals(AiResponseKind.RECORD_DRAFTS, parts.single().envelope?.kind)
    }

    @Test
    fun `只请求本机数据时给出可读提示`() {
        val parts = aiReplyParts(
            AiParsedReply(
                text = "",
                actions = emptyList(),
                localDataTask = AiInsightTask.NEXT_STEP,
            ),
        )

        assertEquals(1, parts.size)
        assertEquals("我需要先结合你的本机记录，才能把这件事说清楚。", parts.single().text)
        assertNull(parts.single().envelope)
    }

    @Test
    fun `旧总结格式转为普通正文而不再强制旧卡片`() {
        val legacyInsight = AiEnvelope(
            kind = AiResponseKind.INSIGHT,
            text = "先看这里。",
            insight = AiInsight(
                task = AiInsightTask.GENERAL_ADVICE,
                primary = AiInsightSuggestion(
                    title = "这周的重点",
                    bodyMarkdown = "先保持现在的节奏。",
                    evidenceIds = emptyList(),
                ),
            ),
        )

        val parts = aiReplyParts(
            AiParsedReply(
                text = "先看这里。",
                actions = emptyList(),
                legacyInsight = legacyInsight,
            ),
        )

        assertEquals(1, parts.size)
        assertNull(parts.single().envelope)
        assertTrue(parts.single().text.contains("先看这里。"))
        assertTrue(parts.single().text.contains("这周的重点"))
        assertTrue(parts.single().text.contains("先保持现在的节奏。"))
    }

    @Test
    fun `已有消息正文优先于旧草稿卡里的通用提示`() {
        assertEquals(
            "早餐吃了一个鸡蛋，我先按 70 kcal 估算。",
            assistantDisplayText("早餐吃了一个鸡蛋，我先按 70 kcal 估算。", "已识别到记录，请确认后记录"),
        )
        assertEquals("已识别到记录，请确认后记录", assistantDisplayText("", "已识别到记录，请确认后记录"))
    }
}

package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReplyParserTest {
    @Test
    fun `普通自然语言直接成为正文`() {
        val result = AiReplyParser.parse("今天想吃点清淡的，可以试试豆腐和青菜。") as AiReplyParseResult.Success

        assertEquals("今天想吃点清淡的，可以试试豆腐和青菜。", result.reply.text)
        assertTrue(result.reply.actions.isEmpty())
        assertTrue(result.reply.issues.isEmpty())
    }

    @Test
    fun `正文前后的自由回答与动作块分开`() {
        val result = AiReplyParser.parse(
            """
            先吃些蛋白质。
            ```diet-actions
            [{"type":"FOOD","name":"鸡胸肉","grams":150,"kcal":248,"proteinG":46}]
            ```
            也记得喝水。
            """.trimIndent(),
        ) as AiReplyParseResult.Success

        assertEquals("先吃些蛋白质。\n也记得喝水。", result.reply.text)
        assertEquals(1, result.reply.actions.size)
        val action = result.reply.actions.single() as AiReplyAction.Record
        assertEquals("鸡胸肉", (action.draft as FoodDraft).name)
        assertTrue(result.reply.issues.isEmpty())
    }

    @Test
    fun `一个无效动作不影响自由正文和其他动作`() {
        val result = AiReplyParser.parse(
            """
            这些可以分几次记录。
            ```diet-actions
            [
              {"type":"WATER","ml":250},
              {"type":"WEIGHT","kg":999},
              {"type":"FOOD","name":"米饭","grams":150,"kcal":174}
            ]
            ```
            """.trimIndent(),
        ) as AiReplyParseResult.Success

        assertEquals("这些可以分几次记录。", result.reply.text)
        assertEquals(2, result.reply.actions.size)
        assertTrue(result.reply.actions[0] is AiReplyAction.Record)
        assertTrue(result.reply.actions[1] is AiReplyAction.Record)
        assertEquals(1, result.reply.issues.size)
    }

    @Test
    fun `旧记录包拆成独立条目并保留菜品和本机数据请求`() {
        val result = AiReplyParser.parse(
            """
            这餐的蛋白质和主食可以分开确认。
            ```diet-actions
            [
              {"kind":"RECORD_DRAFTS","drafts":[
                {"type":"FOOD","name":"米饭","grams":150,"kcal":174},
                {"type":"FOOD","name":"鸡胸肉","grams":120,"kcal":198},
                {"type":"WATER","ml":300}
              ]},
              {"kind":"DISH_ESTIMATE","dish":{
                "name":"番茄炒蛋",
                "components":[{"name":"番茄","grams":200,"estimatedKcalPer100g":18}],
                "kcalMin":180,"kcalMax":240
              }},
              {"type":"request_local_data","task":"NEXT_MEAL"}
            ]
            ```
            """.trimIndent(),
        ) as AiReplyParseResult.Success

        assertEquals("这餐的蛋白质和主食可以分开确认。", result.reply.text)
        assertEquals(4, result.reply.actions.size)
        assertEquals(3, result.reply.actions.count { it is AiReplyAction.Record })
        val dish = (result.reply.actions.last() as AiReplyAction.Dish).draft
        assertEquals("番茄炒蛋", dish.name)
        assertEquals(180.0, dish.kcalMin ?: 0.0, 0.0)
        assertEquals(AiInsightTask.NEXT_MEAL, result.reply.localDataTask)
        assertTrue(result.reply.issues.isEmpty())
    }

    @Test
    fun `未闭合的明确动作块不进入正文但仍能读取动作`() {
        val result = AiReplyParser.parse(
            """
            好的，先帮你记下水。
            ```diet-actions
            [{"type":"WATER","ml":250}]
            """.trimIndent(),
        ) as AiReplyParseResult.Success

        assertEquals("好的，先帮你记下水。", result.reply.text)
        assertEquals(1, result.reply.actions.size)
        assertEquals(250, (result.reply.actions.single() as AiReplyAction.Record).draft.let { (it as WaterDraft).ml })
    }

    @Test
    fun `普通代码块不被当动作删除`() {
        val raw = """
            可以用下面的结构：
            ```json
            {"foo":"bar"}
            ```
        """.trimIndent()
        val result = AiReplyParser.parse(raw) as AiReplyParseResult.Success

        assertEquals(raw, result.reply.text)
        assertTrue(result.reply.actions.isEmpty())
    }

    @Test
    fun `只有损坏的动作块时给出可读失败`() {
        val result = AiReplyParser.parse(
            """
            ```diet-actions
            [{"type":"WATER","ml":
            ```
            """.trimIndent(),
        )

        assertTrue(result is AiReplyParseResult.Failure)
    }

    @Test
    fun `唯一动作无效时保留正文且不声称已记录`() {
        val result = AiReplyParser.parse(
            """
            可以少量多次喝水。
            ```diet-actions
            [{"type":"WATER","ml":9999}]
            ```
            """.trimIndent(),
        ) as AiReplyParseResult.Success

        assertEquals("可以少量多次喝水。", result.reply.text)
        assertTrue(result.reply.actions.isEmpty())
        assertEquals(1, result.reply.issues.size)
    }

    @Test
    fun `旧整段 JSON 记录仍能显示说明并拆动作`() {
        val result = AiReplyParser.parse(
            """{"kind":"RECORD_DRAFTS","text":"先记下今天的饮水。","drafts":[{"type":"WATER","ml":250}]}""",
        ) as AiReplyParseResult.Success

        assertEquals("先记下今天的饮水。", result.reply.text)
        assertEquals(1, result.reply.actions.size)
        assertTrue(result.reply.actions.single() is AiReplyAction.Record)
    }

    @Test
    fun `菜品编码可由新解析器往返读取`() {
        val envelope = AiEnvelope(
            kind = AiResponseKind.DISH_ESTIMATE,
            text = "",
            dish = DishEstimateDraft(
                name = "番茄炒蛋",
                meal = "DINNER",
                servingLabel = "一盘",
                servingGrams = 300.0,
                components = listOf(
                    RecipeComponentDraft(
                        name = "番茄",
                        grams = 200.0,
                        estimatedKcalPer100g = 18.0,
                        estimatedProteinPer100g = 0.9,
                    ),
                ),
                kcalMin = 180.0,
                kcalMax = 240.0,
                proteinG = 14.0,
                assumptions = listOf("按家常少油估算"),
                confidence = "LOW",
                followUpQuestion = "用了多少油？",
            ),
        )

        val encoded = AiEnvelopeEncoder.encodeDishEstimate(envelope)
        val result = AiReplyParser.parse(encoded) as AiReplyParseResult.Success
        val dish = (result.reply.actions.single() as AiReplyAction.Dish).draft

        assertEquals(envelope.dish, dish)
        assertEquals("", result.reply.text)
    }
}

package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEnvelopeParserTest {
    @Test
    fun `解析普通回答`() {
        val result = AiEnvelopeParser.parse("""{"kind":"ANSWER","text":"最近节奏很稳。"}""")
        val envelope = (result as AiParseResult.Success).envelope
        assertEquals(AiResponseKind.ANSWER, envelope.kind)
        assertEquals("最近节奏很稳。", envelope.text)
    }

    @Test
    fun `普通回答兼容 content 字段`() {
        val envelope = (AiEnvelopeParser.parse("""{"kind":"ANSWER","content":"兼容别名。"}""") as AiParseResult.Success).envelope
        assertEquals("兼容别名。", envelope.text)
    }

    @Test
    fun `解析需要本机记录的结构化 key 与分析任务`() {
        val raw = """{"kind":"CLARIFICATION","key":"LOCAL_DATA_REQUIRED","task":"WEIGHT_TREND","text":"需要结合你的本机记录继续分析。","clarification":"要发送本机摘要吗？"}"""

        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope

        assertEquals(AiResponseKind.CLARIFICATION, envelope.kind)
        assertEquals("LOCAL_DATA_REQUIRED", envelope.clarificationKey)
        assertEquals(AiInsightTask.WEIGHT_TREND, envelope.clarificationTask)
        assertEquals("要发送本机摘要吗？", envelope.clarification)
    }

    @Test
    fun `解析围栏 JSON 中的饮食草稿`() {
        val raw = """
            ```json
            {"kind":"RECORD_DRAFTS","text":"识别到 1 条","drafts":[
              {"type":"FOOD","meal":"LUNCH","name":"炸酱面","grams":450,"kcal":620,"proteinG":24,"fatG":22,"carbsG":78}
            ]}
            ```
        """.trimIndent()
        val result = AiEnvelopeParser.parse(raw)
        assertTrue(result.toString(), result is AiParseResult.Success)
        val envelope = (result as AiParseResult.Success).envelope
        val food = envelope.drafts.single() as FoodDraft
        assertEquals("LUNCH", food.meal)
        assertEquals("炸酱面", food.name)
        assertEquals(620.0, food.kcal!!, 0.0)
    }

    @Test
    fun `饮食草稿的小写餐次在解析时归一化`() {
        val raw = """{"kind":"RECORD_DRAFTS","text":"识别到 1 条","drafts":[
          {"type":"FOOD","meal":"lunch","name":"炸酱面","grams":300,"kcal":680,"proteinG":22,"fatG":28,"carbsG":90}
        ]}"""
        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        assertEquals("LUNCH", (envelope.drafts.single() as FoodDraft).meal)
    }

    @Test
    fun `兼容模型别名日期与配料克数汇总`() {
        val raw = """{"kind":"RECORD_DRAFTS","text":"我帮你记了三条待确认记录","drafts":[
          {"type":"WEIGHT","valueKg":71,"date":"today"},
          {"type":"FOOD","meal":"LUNCH","name":"汉堡包","items":[
            {"name":"面包","amountGrams":90},{"name":"肉饼","amountGrams":100},{"name":"配菜","amountGrams":45}
          ],"kcal":550,"proteinG":25,"fatG":24,"carbsG":45},
          {"type":"WATER","date":"今天","ml":250}
        ]}"""
        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        val weight = envelope.drafts[0] as WeightDraft
        val food = envelope.drafts[1] as FoodDraft
        val water = envelope.drafts[2] as WaterDraft
        assertEquals(71.0, weight.kg, 0.0)
        assertEquals(null, weight.date)
        assertEquals(235.0, food.grams!!, 0.0)
        assertEquals(null, water.date)
    }

    @Test
    fun `兼容真机记录中的 items 营养与顶层克数`() {
        val raw = """{"kind":"RECORD_DRAFTS","text":"我按小半包估了这份泡面","drafts":[
          {"type":"FOOD","meal":"SNACK","items":[
            {"name":"泡面(含少量汤)","grams":150,"kcal":300,"proteinG":6,"fatG":12,"carbsG":40}
          ],"grams":150,"kcal":300,"proteinG":6,"fatG":12,"carbsG":40,"assumptions":["约半包"]}
        ]}"""
        val result = AiEnvelopeParser.parse(raw)
        assertTrue(result.toString(), result is AiParseResult.Success)
        val envelope = (result as AiParseResult.Success).envelope
        val food = envelope.drafts.single() as FoodDraft
        assertEquals("我按小半包估了这份泡面", envelope.text)
        assertEquals(150.0, food.grams!!, 0.0)
        assertEquals(300.0, food.kcal!!, 0.0)
    }

    @Test
    fun `解析体重与饮水草稿`() {
        val raw = """{"kind":"RECORD_DRAFTS","text":"识别到 2 条","drafts":[
          {"type":"WEIGHT","date":"2026-12-20","kg":62.1},
          {"type":"WATER","date":"2026-12-20","ml":250}
        ]}"""
        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        assertEquals(62.1, (envelope.drafts[0] as WeightDraft).kg, 0.0)
        assertEquals(250, (envelope.drafts[1] as WaterDraft).ml)
    }

    @Test
    fun `说明类型携带饮水草稿时仍生成确认卡并兼容字段别名`() {
        val raw = """{"kind":"ANSWER","text":"已识别到记录，请确认后记录","drafts":[
          {"type":"WATER_INTAKE","amountMl":250.0,"date":"昨天"}
        ]}"""

        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope

        assertEquals(AiResponseKind.RECORD_DRAFTS, envelope.kind)
        val water = envelope.drafts.single() as WaterDraft
        assertEquals(250, water.ml)
        assertEquals("昨天", water.date)
    }

    @Test
    fun `缺少类型时从 records 别名识别喝水草稿并支持字符串与升换算`() {
        val raw = """{"text":"","records":[
          {"type":"DRINK","amount":"250ml"},
          {"type":"WATER","amount":0.25,"unit":"L"}
        ]}"""

        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope

        assertEquals(AiResponseKind.RECORD_DRAFTS, envelope.kind)
        assertEquals("已识别到记录，请确认后记录", envelope.text)
        assertEquals(listOf(250, 250), envelope.drafts.map { (it as WaterDraft).ml })
    }

    @Test
    fun `AI估算食物兼容营养对象与常见字段别名`() {
        val raw = """{"kind":"RECORD_DRAFTS","text":"识别到一条","drafts":[
          {"type":"FOOD","meal":"dinner","name":"清蒸鱼","grams":130,
           "nutrition":{"calories":156,"protein":24.7,"fat":5.2,"carbohydrates":0.0}}
        ]}"""

        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        val food = envelope.drafts.single() as FoodDraft

        assertEquals(156.0, food.kcal!!, 0.0)
        assertEquals(24.7, food.proteinG!!, 0.0)
        assertEquals(5.2, food.fatG!!, 0.0)
        assertEquals(0.0, food.carbsG!!, 0.0)
    }

    @Test
    fun `解析菜品估算并保留假设`() {
        val raw = """{"kind":"DISH_ESTIMATE","text":"按标准碗估算","dish":{
          "name":"炸酱面","servingLabel":"1 标准碗","servingGrams":450,"totalGrams":450,
          "components":[
            {"name":"面条","grams":220,"matchedFoodId":"noodles"},
            {"name":"肉酱","grams":150},
            {"name":"黄瓜","grams":50}
          ],
          "kcalMin":540,"kcalMax":720,"proteinG":24,"fatG":22,"carbsG":78,
          "assumptions":["家常油量"],"confidence":"MEDIUM","followUpQuestion":null
        }}"""
        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        val dish = envelope.dish!!
        assertEquals("炸酱面", dish.name)
        assertEquals(3, dish.components.size)
        assertEquals("noodles", dish.components.first().matchedFoodId)
        assertEquals(540.0, dish.kcalMin!!, 0.0)
    }

    @Test
    fun `非 JSON 未知动作和缺失字段均拒绝`() {
        assertTrue(AiEnvelopeParser.parse("就是一句话") is AiParseResult.Failure)
        assertTrue(AiEnvelopeParser.parse("""{"kind":"DELETE_ALL","text":"x"}""") is AiParseResult.Failure)
        assertTrue(AiEnvelopeParser.parse("""{"kind":"RECORD_DRAFTS","drafts":[]}""") is AiParseResult.Failure)
        assertTrue(AiEnvelopeParser.parse("""{"kind":"DISH_ESTIMATE","text":"x","dish":{"name":"面"}}""") is AiParseResult.Failure)
    }

    @Test
    fun `负数越界和非有限数值拒绝`() {
        assertTrue(
            AiEnvelopeParser.parse(
                """{"kind":"RECORD_DRAFTS","text":"x","drafts":[{"type":"FOOD","name":"面","grams":-1}]}""",
            ) is AiParseResult.Failure,
        )
        assertTrue(
            AiEnvelopeParser.parse(
                """{"kind":"RECORD_DRAFTS","text":"x","drafts":[{"type":"WEIGHT","kg":999}]}""",
            ) is AiParseResult.Failure,
        )
        assertTrue(
            AiEnvelopeParser.parse(
                """{"kind":"DISH_ESTIMATE","text":"x","dish":{"name":"面","kcalMin":10,"kcalMax":5}}""",
            ) is AiParseResult.Failure,
        )
    }

    @Test
    fun `安全边界回答可辨识`() {
        val raw = """{"kind":"SAFETY_BOUNDARY","text":"这件事需要专业人士帮助。","safety":"MEDICAL"}"""
        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        assertEquals(AiResponseKind.SAFETY_BOUNDARY, envelope.kind)
        assertNotNull(envelope.safety)
    }

    @Test
    fun `范围外回复解析为独立类型`() {
        val raw = """{"kind":"OUT_OF_SCOPE","text":"只能聊饮食、体重和运动。","content":"ignored"}"""
        val envelope = (AiEnvelopeParser.parse(raw) as AiParseResult.Success).envelope
        assertEquals(AiResponseKind.OUT_OF_SCOPE, envelope.kind)
        assertEquals("只能聊饮食、体重和运动。", envelope.text)
    }

    @Test
    fun `超长食物名称配料名称和份量名称被拒绝`() {
        val longFood = """{"kind":"RECORD_DRAFTS","text":"x","drafts":[
          {"type":"FOOD","meal":"LUNCH","name":"${"面".repeat(201)}","grams":100,"kcal":140,"proteinG":5,"fatG":1,"carbsG":28}
        ]}"""
        assertTrue(AiEnvelopeParser.parse(longFood) is AiParseResult.Failure)

        val longLabel = """{"kind":"DISH_ESTIMATE","text":"x","dish":{
          "name":"面","servingLabel":"${"碗".repeat(101)}","servingGrams":200,"totalGrams":200,
          "components":[{"name":"面条","grams":100}],"kcalMin":100,"kcalMax":200
        }}"""
        assertTrue(AiEnvelopeParser.parse(longLabel) is AiParseResult.Failure)

        val longComponent = """{"kind":"DISH_ESTIMATE","text":"x","dish":{
          "name":"面","servingLabel":"1 碗","servingGrams":200,"totalGrams":200,
          "components":[{"name":"${"菜".repeat(201)}","grams":100}],"kcalMin":100,"kcalMax":200
        }}"""
        assertTrue(AiEnvelopeParser.parse(longComponent) is AiParseResult.Failure)
    }
}

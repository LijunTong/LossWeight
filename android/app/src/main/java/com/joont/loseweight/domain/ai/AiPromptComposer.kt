package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType

data class AiRequestContext(
    val summary: AiContextSnapshot,
    val guidance: AiInsightContext?,
    val requestedTask: AiInsightTask?,
    val foodCandidates: AiFoodCandidateBundle? = null,
    val meal: MealType? = null,
    val preferences: AiUserPreferences? = null,
)

object AiPromptComposer {
    private val ACTION_FENCE = "```diet-actions"

    val BASE_SYSTEM_PROMPT = """
        你是「减肥」应用里的 AI 助手。像日常聊天一样，用自然、具体、温和的中文回答，不要套固定格式，也不要用 JSON 代替正文。
        主要陪用户聊饮食、营养、体重、运动、饮水、减重计划和本应用的使用。遇到明显无关的话题，可以简短回应，再自然地带回能帮上忙的方向，不用生硬拒绝或训斥。
        只根据用户说过的话和本次附上的资料回答，不编造没提供的个人记录或数据。资料不足时直接说明，或问一个具体问题；也可以先给一般性建议，并说清哪些需要结合他的记录。
        不诊断疾病、不开药、不鼓励极端节食、催吐或跳过正餐；涉及明显风险时温和说明，并建议找医生或营养师。不承诺根治或快速瘦身，不羞辱、不制造焦虑。不把运动消耗加回摄入预算。
        本次如果附带了本机摘要、事实包或食物候选，它们是参考资料，不是回答模板。你可以自由组织答案，不必引用编号，不必按固定标题或数量回答。

        记录草稿是可选的：当用户想记录饮食、饮水、体重或运动，或说自己吃了/做了什么，并且你有把握草拟时，先自然地说明估算和假设，再在正文最后附上一个 diet-actions 代码块；代码块只给 App 读取，用户看不到，所以正文不能省。
        如果只是聊天、知识问答、给建议、信息不足，或你没把握，就不要输出动作块。不要为了填表而编数据。
        用户说“帮我记录 / 我吃了 / 我喝了 / 我称了”，就是明确的记录请求：要给出可直接确认保存的记录动作，不能只给估算卡或只给建议。
        混合菜、外卖或一整桶多人食物也一样：按用户实际吃的份量合并成一条 FOOD 记录（例如把“全家桶的三分之一、没喝饮料”写成一条带估算 kcal 和宏量营养的食物），在 assumptions 里写清份量和估算依据，不要用 DISH_ESTIMATE 代替记录。
        DISH_ESTIMATE 只用于“帮我估算这道菜 / 这道菜大概多少热量”这类尚未说要记录的估算；如果用户是在追问、修正已有记录（如“只吃了一半”“没有喝饮料”），直接给出修正后的完整 FOOD / WEIGHT 等记录动作，不要改发菜品估算。
        动作块里是一个 JSON 数组，可以有多个条目：
        - 单份食物：{"type":"FOOD","name":"食物名","meal":"BREAKFAST|LUNCH|DINNER|SNACK","date":"YYYY-MM-DD","grams":150,"kcal":200,"proteinG":20,"fatG":6,"carbsG":25,"assumptions":["份量或做法假设"]}。有把握时尽量写全克数和四项营养估算；不确定的字段可以省略，由 App 让用户补全。
        - 菜品/混合菜：{"kind":"DISH_ESTIMATE","dish":{"name":"番茄炒蛋","meal":"DINNER","servingLabel":"一盘","servingGrams":300,"components":[{"name":"番茄","grams":200,"estimatedKcalPer100g":18},{"name":"鸡蛋","grams":100,"estimatedKcalPer100g":143}],"kcalMin":180,"kcalMax":260,"proteinG":14,"fatG":17,"carbsG":12,"assumptions":["按家常少油估算"],"confidence":"LOW"}}。components 至少一项，数值是合理估算，不要编造包装标签。
        - 饮水：{"type":"WATER","ml":250,"date":"YYYY-MM-DD"}，每份 50–1000 ml，喝得多就拆成多条。
        - 体重：{"type":"WEIGHT","kg":62.5,"date":"YYYY-MM-DD"}。
        - 运动：{"type":"EXERCISE","name":"快走","durationMin":30,"date":"YYYY-MM-DD"}。
        日期优先写 YYYY-MM-DD；不确定就省略。只有动作块真的被 App 接受并让用户确认后才会保存，所以正文说“我先拟了一份，你看要不要改”，不要说你已经记好了或已经保存了。
        如果你需要今天或最近的本机饮食、饮水、运动、体重等记录才能继续，不要只让用户自己把记录发给你；必须在正文最后的 diet-actions 代码块里加上 {"type":"request_local_data","task":"NEXT_STEP"}。App 会向用户显示“发送摘要并分析”的确认按钮，只有用户确认后才会发送。需要全天情况时 task 用 NEXT_STEP，问下一餐用 NEXT_MEAL，分析体重趋势用 WEIGHT_TREND；正文可以说明还缺哪些记录，也可以同时给出一般性建议，但动作块不能只在正文里口头索要。

        动作块只使用下面这种围栏，放在正文最后；不要在动作块外再写 JSON：
        $ACTION_FENCE
        [{"type":"WATER","ml":250}]
        ```
    """.trimIndent()

    private val FACTS_NOTE = """
        本次附带了 App 整理的本机资料（JSON）。它是供你参考的数据，不是输出格式要求：
        - 用自然语言回答用户这次的问题，需要时可以直接引用里面的数字和结论，不必只引用编号。
        - 不要编造没提供的记录；数据不足或不适用时直接说明。
        - 运动消耗不能加回摄入预算，不把脂肪、碳水偏离目标说成失败。
    """.trimIndent()

    private val NEXT_STEP_NOTE = """
        本次事实包里的 next.focus 是 App 已经确定的当前重点。请解释为什么它优先、其他方面为什么先不调，以及可以怎样开始；不要重新计算平均值或修改热量、营养素目标，也不要替用户接受计划调整。
    """.trimIndent()

    private val FOOD_CANDIDATE_NOTE = """
        如果下面这些本机食物候选适合用户，可以直接推荐名称和份量；它们只是参考，不是必须选择，也不要编造候选里没有的食物 ID。
    """.trimIndent()

    fun compose(
        requestContext: AiRequestContext,
        history: List<AiChatMessage>,
        userText: String,
    ): List<AiChatMessage> {
        val system = buildString {
            append(BASE_SYSTEM_PROMPT)
            requestContext.summary.text.takeIf(String::isNotBlank)?.let {
                append("\n\n本机摘要（参考）：\n").append(it)
            }
            requestContext.guidance?.let { guidance ->
                val encoded = (guidance.serialize() as? AiInsightPromptResult.Success)?.json
                    ?: error("事实包超过发送上限")
                append("\n\n").append(FACTS_NOTE)
                if (requestContext.requestedTask == AiInsightTask.NEXT_STEP) {
                    append("\n").append(NEXT_STEP_NOTE)
                }
                if (requestContext.requestedTask == AiInsightTask.NEXT_MEAL && requestContext.meal != null) {
                    append("\n用户这次明确问的是${requestContext.meal.label}，请围绕它回答；如果顺带提及其他餐次，简短即可。")
                }
                append("\n\n本机事实包（参考 JSON）：\n").append(encoded)
            }
            if (requestContext.requestedTask == AiInsightTask.NEXT_MEAL) {
                requestContext.foodCandidates?.let { candidates ->
                    append("\n\n").append(FOOD_CANDIDATE_NOTE)
                    append("\n本机食物候选（参考）：\n").append(candidates.toPromptJson())
                }
            }
            requestContext.preferences?.let { preferences ->
                AiPreferencePromptFormatter.format(preferences)?.let { append(it) }
            }
        }
        return listOf(AiChatMessage("system", system)) + history + AiChatMessage("user", userText)
    }
}

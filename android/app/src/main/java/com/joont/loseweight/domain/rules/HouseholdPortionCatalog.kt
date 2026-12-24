package com.joont.loseweight.domain.rules

/** 一份按常见家用碗估算的份量。只列人工确认过份量映射的菜品，不对未配置菜品推算。 */
data class HouseholdPortion(val label: String, val grams: Double)

object HouseholdPortionCatalog {
    private val porridgeIds = setOf("ai_cn_080", "ai_cn_081", "ai_cn_082", "ai_cn_083")
    private val bowl350Ids = setOf(
        "ai_cn_051", "ai_cn_052", "ai_cn_053", "ai_cn_054", "ai_cn_055", "ai_cn_056",
        "ai_cn_058", "ai_cn_059", "ai_cn_060", "ai_cn_061", "ai_cn_062", "ai_cn_063",
        "ai_cn_064", "ai_cn_065", "ai_cn_066", "ai_cn_067", "ai_cn_068", "ai_cn_069",
        "ai_cn_070", "ai_cn_071", "ai_cn_072", "ai_cn_073", "ai_cn_099",
        "ai_west_095", "ai_west_097",
    )
    private val bowl300Ids = setOf("ai_cn_057")

    fun presetsFor(foodId: String): List<HouseholdPortion> = when (foodId) {
        in porridgeIds -> listOf(
            HouseholdPortion("半碗", 125.0),
            HouseholdPortion("小碗", 200.0),
            HouseholdPortion("一碗", 250.0),
            HouseholdPortion("大碗", 375.0),
        )
        in bowl350Ids -> listOf(
            HouseholdPortion("半碗", 175.0),
            HouseholdPortion("一碗", 350.0),
            HouseholdPortion("大碗", 525.0),
        )
        in bowl300Ids -> listOf(
            HouseholdPortion("半碗", 150.0),
            HouseholdPortion("一碗", 300.0),
            HouseholdPortion("大碗", 450.0),
        )
        else -> emptyList()
    }
}

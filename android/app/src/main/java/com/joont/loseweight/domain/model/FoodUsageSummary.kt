package com.joont.loseweight.domain.model

/** 食物跨全部历史的使用摘要；供添加食物排序使用，不承载饮食明细。 */
data class FoodUsageSummary(
    val foodId: String,
    val usageCount: Int,
    val lastUsedMillis: Long,
)

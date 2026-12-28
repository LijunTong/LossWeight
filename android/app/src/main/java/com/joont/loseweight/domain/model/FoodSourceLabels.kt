package com.joont.loseweight.domain.model

/** 饮食来源的持久化取值与展示口径；旧记录没有来源时保持未知，不追溯猜测。 */
object FoodSourceLabels {
    const val AI_ESTIMATE = "ai_estimate"
    const val USDA_FDC = "usda_fdc"
    const val RECIPE_ESTIMATE = "recipe_estimate"
    const val USER_INPUT = "user_input"
    const val PHOTO_LABEL = "photo_label"
    const val PHOTO_MANUAL = "photo_manual"

    private fun normalized(source: String?): String? = source?.trim()?.takeIf(String::isNotEmpty)

    fun isAiEstimate(source: String?): Boolean = normalized(source) == AI_ESTIMATE

    /** 旧记录没留来源时不补猜，也不在列表里写“未记录”。 */
    fun textOrNull(source: String?): String? = when (normalized(source)) {
        AI_ESTIMATE -> "AI 估算 · 仅供参考"
        USDA_FDC -> "USDA 数据 · 仅供参考"
        RECIPE_ESTIMATE -> "配方估算 · 仅供参考"
        PHOTO_LABEL -> "标签读数 · 拍图记录"
        PHOTO_MANUAL -> "照片草稿 · 手动补填"
        USER_INPUT -> "我的自定义食物"
        null -> null
        else -> "其他来源"
    }

    fun text(source: String?): String = textOrNull(source) ?: "来源未记录"
}

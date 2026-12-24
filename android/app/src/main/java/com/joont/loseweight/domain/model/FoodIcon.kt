package com.joont.loseweight.domain.model

/**
 * 食物图标类型。只用于识别和展示，不参与营养分类或筛选。
 * 新增或未知的值都回到「其他」，不根据名称猜测。
 */
enum class FoodIcon(val label: String) {
    RICE("米饭"),
    NOODLES("面条"),
    SOUP("汤粥"),
    SET_MEAL("套餐"),
    DIMSUM("点心"),
    BREAD("面包轻食"),
    FAST_FOOD("西式快餐"),
    DISH("菜肴"),
    VEGETABLE("蔬菜"),
    FRUIT("水果"),
    DESSERT("甜品"),
    DRINK("饮品"),
    OTHER("其他"),
    ;

    companion object {
        val DEFAULT = OTHER

        fun fromStored(raw: String?): FoodIcon = entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.joont.loseweight.domain.model.FoodIcon

class CustomFoodRulesTest {
    private fun draft(
        name: String = "自制番茄牛肉汤",
        kcal: String = "86.4",
        protein: String = "7.26",
        fat: String = "3.14",
        carbs: String = "5.55",
        label: String = "1 碗",
        grams: String = "250.0",
    ) = CustomFoodDraft(name, kcal, protein, fat, carbs, label, grams)

    @Test
    fun `合法输入整理空格并按约定精度取整`() {
        val result = CustomFoodRules.validate(
            draft(name = "  自制   番茄汤 ", kcal = "86.6", protein = "7.26", fat = "3.14", carbs = "5.55", label = " 一碗 ", grams = "250.04"),
        )
        assertTrue(result is CustomFoodValidation.Valid)
        assertEquals(
            CustomFoodValues(
                name = "自制 番茄汤", kcalPer100g = 87.0, proteinPer100g = 7.3,
                fatPer100g = 3.1, carbsPer100g = 5.6, portionLabel = "一碗", portionGrams = 250.0,
            ),
            (result as CustomFoodValidation.Valid).values,
        )
    }

    @Test
    fun `零热量零宏量与边界上限均可保存`() {
        val zero = CustomFoodRules.validate(draft(kcal = "0", protein = "0", fat = "0", carbs = "0", grams = "1"))
        assertTrue(zero is CustomFoodValidation.Valid)
        val upper = CustomFoodRules.validate(draft(kcal = "900", protein = "100", fat = "100", carbs = "100", grams = "2000"))
        assertTrue(upper is CustomFoodValidation.Valid)
    }

    @Test
    fun `名称为空或过长时拒绝`() {
        assertTrue(CustomFoodRules.validate(draft(name = "   ")) is CustomFoodValidation.Invalid)
        assertTrue(CustomFoodRules.validate(draft(name = "食".repeat(CustomFoodRules.MAX_NAME_LENGTH + 1))) is CustomFoodValidation.Invalid)
    }

    @Test
    fun `热量缺失非数越界时拒绝`() {
        listOf("", "abc", "NaN", "Infinity", "-1", "900.1").forEach { value ->
            assertTrue("热量=$value", CustomFoodRules.validate(draft(kcal = value)) is CustomFoodValidation.Invalid)
        }
    }

    @Test
    fun `宏量缺失非数或越界时拒绝`() {
        assertTrue(CustomFoodRules.validate(draft(protein = "")) is CustomFoodValidation.Invalid)
        assertTrue(CustomFoodRules.validate(draft(fat = "NaN")) is CustomFoodValidation.Invalid)
        assertTrue(CustomFoodRules.validate(draft(carbs = "-0.1")) is CustomFoodValidation.Invalid)
        assertTrue(CustomFoodRules.validate(draft(protein = "100.1")) is CustomFoodValidation.Invalid)
        assertTrue(CustomFoodRules.validate(draft(fat = "Infinity")) is CustomFoodValidation.Invalid)
    }

    @Test
    fun `份量名称与克数无效应拒绝`() {
        assertTrue(CustomFoodRules.validate(draft(label = " ")) is CustomFoodValidation.Invalid)
        assertTrue(CustomFoodRules.validate(draft(label = "碗".repeat(CustomFoodRules.MAX_PORTION_LABEL_LENGTH + 1))) is CustomFoodValidation.Invalid)
        listOf("", "NaN", "0.9", "2000.1", "很多").forEach { value ->
            assertTrue("份量=$value", CustomFoodRules.validate(draft(grams = value)) is CustomFoodValidation.Invalid)
        }
    }

    @Test
    fun `拒绝原因使用用户能照做的中文提示`() {
        val blankName = CustomFoodRules.validate(draft(name = ""))
        assertEquals("给这种食物起个名字吧。", (blankName as CustomFoodValidation.Invalid).message)
        val badKcal = CustomFoodRules.validate(draft(kcal = "950"))
        assertEquals("每 100 g 的热量需在 0–900 kcal 之间。", (badKcal as CustomFoodValidation.Invalid).message)
    }

    @Test
    fun `未选择图标时归为其他而用户选择的图标随保存结果保留`() {
        val defaults = CustomFoodRules.validate(draft()) as CustomFoodValidation.Valid
        assertEquals(FoodIcon.OTHER, defaults.values.icon)

        val chosen = CustomFoodRules.validate(draft().copy(icon = FoodIcon.NOODLES)) as CustomFoodValidation.Valid
        assertEquals(FoodIcon.NOODLES, chosen.values.icon)
    }
}

package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.ai.AiPhotoMealDraftFactory
import com.joont.loseweight.domain.photo.MeasureOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PhotoDraftEditTest {
    private val source = FoodDraft(
        date = "2026-12-25",
        meal = "DINNER",
        name = "雪碧",
        grams = 100.0,
        kcal = 35.6,
        proteinG = 0.0,
        fatG = 0.0,
        carbsG = 8.6,
        photoOrigin = MeasureOrigin.LABEL,
    )

    @Test
    fun `改克数时按原标签值缩放`() {
        val updated = applyPhotoDraftEdit(source, source.copy(grams = 200.0), source)

        assertEquals(71.2, updated.kcal!!, 0.0001)
        assertEquals(17.2, updated.carbsG!!, 0.0001)
    }

    @Test
    fun `清空克数后重新输入不会重复缩放`() {
        val scaled = applyPhotoDraftEdit(source, source.copy(grams = 200.0), source)
        val cleared = scaled.copy(grams = null)
        val updated = applyPhotoDraftEdit(cleared, cleared.copy(grams = 2.0), source)

        assertEquals(0.712, updated.kcal!!, 0.0001)
        assertEquals(0.172, updated.carbsG!!, 0.0001)
    }

    @Test
    fun `已缩放过的草稿再次改克数仍以当前值为基准`() {
        val scaled = source.copy(grams = 200.0, kcal = 71.2, carbsG = 17.2)
        val updated = applyPhotoDraftEdit(scaled, scaled.copy(grams = 100.0), source)

        assertEquals(35.6, updated.kcal!!, 0.0001)
        assertEquals(8.6, updated.carbsG!!, 0.0001)
    }

    @Test
    fun `缺少原始克数时不缩放`() {
        val updated = applyPhotoDraftEdit(source.copy(grams = null), source.copy(grams = 200.0), source.copy(grams = null))

        assertEquals(35.6, updated.kcal!!, 0.0001)
    }

    @Test
    fun `非照片草稿保持原样`() {
        val plain = source.copy(photoOrigin = null)
        val updated = applyPhotoDraftEdit(plain, plain.copy(grams = 200.0), null)

        assertEquals(35.6, updated.kcal!!, 0.0001)
        assertNull(updated.photoOrigin)
    }

    @Test
    fun `照片草稿改名后确认仍保留新名称`() {
        val renamed = source.copy(name = "自制沙拉")
        val updated = applyPhotoDraftEdit(renamed, renamed.copy(grams = 200.0), source)

        assertEquals("自制沙拉", updated.name)
        assertEquals(71.2, updated.kcal!!, 0.0001)
        assertEquals(MeasureOrigin.LABEL, updated.photoOrigin)
    }

    @Test
    fun `照片草稿名称为空占位或超长时不可确认`() {
        val today = LocalDate.of(2026, 12, 25)

        assertTrue(source.isReadyToApply(today))
        assertTrue(source.copy(name = "自制沙拉").isReadyToApply(today))
        assertFalse(source.copy(name = "").isReadyToApply(today))
        assertFalse(source.copy(name = "   ").isReadyToApply(today))
        assertFalse(source.copy(name = AiPhotoMealDraftFactory.UNCONFIRMED_NAME).isReadyToApply(today))
        assertFalse(source.copy(name = "a".repeat(201)).isReadyToApply(today))
        assertTrue(source.copy(name = "a".repeat(200)).isReadyToApply(today))
    }
}

package com.joont.loseweight.domain.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoNutritionPromptTest {
    @Test
    fun `userTextKeepsFullNoteWithoutTruncation`() {
        val note = "这是半袋，只算实际吃掉的部分。".repeat(30).trimEnd()
        assertTrue(note.length > 300)

        PhotoKind.entries.forEach { kind ->
            val prompt = PhotoNutritionPrompt.forKind(kind, note)
            assertTrue(prompt.endsWith(note))
            assertTrue(prompt.contains("只用来理解份量、吃掉的比例或食物名称"))
        }
    }

    @Test
    fun `blankUserTextKeepsBasePromptForBothKinds`() {
        PhotoKind.entries.forEach { kind ->
            val base = PhotoNutritionPrompt.forKind(kind)
            assertEquals(base, PhotoNutritionPrompt.forKind(kind, "   \n "))
            assertFalse(base.contains("用户补充说明"))
            assertTrue(base.contains(kind.name))
        }
    }
}

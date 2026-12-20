package com.joont.loseweight.data.ai

import com.joont.loseweight.data.local.WeightEntryEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiUndoJournalTest {
    private fun weight(id: String, kg: Double) = WeightEntryEntity(
        id = id,
        epochDay = 100,
        weightKg = kg,
        measuredAtMillis = 1,
        note = null,
        createdAtMillis = 1,
        updatedAtMillis = 1,
    )

    @Test
    fun `多体重草稿按写入逆序归还各自原值`() {
        val original = weight("same", 70.0)
        val first = weight("same", 71.0)
        val journal = UndoJournal(
            weights = listOf(
                AiWeightUndo("same", original),
                AiWeightUndo("same", first),
                AiWeightUndo("other", null),
            ),
        )

        val undos = journal.weightUndosForUndo()

        assertEquals(listOf("other", "same", "same"), undos.map { it.id })
        assertNull(undos.first().previousWeight)
        assertEquals(71.0, undos[1].previousWeight?.weightKg ?: 0.0, 0.0)
        assertEquals(70.0, undos[2].previousWeight?.weightKg ?: 0.0, 0.0)
    }

    @Test
    fun `旧版单体重撤销日志仍可解码和执行`() {
        val json = Json { encodeDefaults = false }
        val original = weight("legacy", 68.0)
        val raw = json.encodeToString(UndoJournal(weightId = "legacy", previousWeight = original))

        val decoded = json.decodeFromString<UndoJournal>(raw)

        assertEquals(listOf(AiWeightUndo("legacy", original)), decoded.weightUndosForUndo())
    }
}

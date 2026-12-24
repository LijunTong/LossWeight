package com.joont.loseweight.data.ai

import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodItemEntity

/**
 * 把 AI 估算记录挂到已保存的菜品上。
 * 只补 foodId，不改名称、克数或营养快照，避免入库时覆盖用户之后改过的记录。
 */
internal object AiMenuLinkRules {
    fun links(journal: UndoJournal, foods: List<FoodItemEntity>): Map<String, String> =
        buildMap {
            for (entry in journal.foodEntries) {
                if (entry.foodId != null) continue
                val food = foods.firstOrNull {
                    it.name.trim().equals(entry.nameSnapshot.trim(), ignoreCase = true)
                } ?: continue
                put(entry.id, food.id)
            }
        }

    fun applyLinks(journal: UndoJournal, links: Map<String, String>): UndoJournal {
        if (links.isEmpty()) return journal
        val updated = journal.foodEntries.map { entry ->
            val foodId = links[entry.id]
            if (entry.foodId == null && foodId != null) entry.copy(foodId = foodId) else entry
        }
        return if (updated == journal.foodEntries) journal else journal.copy(foodEntries = updated)
    }
}

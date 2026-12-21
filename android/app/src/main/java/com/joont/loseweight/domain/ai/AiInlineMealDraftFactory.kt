package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import java.time.LocalDate
import java.util.UUID

object AiInlineMealDraftFactory {
    fun create(
        bundle: AiFoodCandidateBundle,
        candidateId: String,
        today: LocalDate,
        meal: MealType,
    ): FoodDraft {
        val candidate = bundle.publicCandidates.firstOrNull { it.candidateId == candidateId }
            ?: throw IllegalArgumentException("候选食物不存在")
        val foodId = bundle.foodIdsByCandidateId[candidateId]
            ?: throw IllegalArgumentException("候选食物缺少本机映射")
        return FoodDraft(
            date = today.toString(),
            meal = meal.name,
            name = candidate.name,
            grams = candidate.grams,
            kcal = candidate.kcal.toDouble(),
            proteinG = candidate.proteinG,
            fatG = candidate.fatG,
            carbsG = candidate.carbsG,
            matchedFoodId = foodId,
            assumptions = listOf("根据本机食物候选准备，确认前不代表已经吃过。"),
        )
    }

    fun messageId(sourceMessageId: String, candidateId: String): String =
        "inline-" + UUID.nameUUIDFromBytes("$sourceMessageId:$candidateId".toByteArray()).toString()
}

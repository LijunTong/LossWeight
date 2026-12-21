package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.rules.NutritionCalculator
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

object AiFoodCandidateSelector {
    fun selectForTask(
        task: AiInsightTask,
        enabled: Boolean,
        rankedSources: List<AiFoodCandidateSource>,
        avoidedFoodIds: Set<String>,
    ): AiFoodCandidateBundle? {
        if (task != AiInsightTask.NEXT_MEAL || !enabled) return null
        return select(rankedSources, avoidedFoodIds)
    }

    fun select(
        rankedSources: List<AiFoodCandidateSource>,
        avoidedFoodIds: Set<String>,
    ): AiFoodCandidateBundle {
        val seen = mutableSetOf<String>()
        val ids = mutableMapOf<String, String>()
        val candidates = mutableListOf<AiFoodCandidate>()
        for (source in rankedSources) {
            if (candidates.size == 5) break
            if (source.foodId.isBlank() || source.foodId in avoidedFoodIds || !seen.add(source.foodId)) continue
            if (source.name.isBlank() || source.portionLabel.isBlank()) continue
            if (!NutritionCalculator.isValidGrams(source.defaultGrams)) continue
            if (!validMacro(source.kcalPer100g) || !validMacro(source.proteinPer100g) ||
                !validMacro(source.fatPer100g) || !validMacro(source.carbsPer100g)
            ) {
                continue
            }
            val nutrition = NutritionCalculator.forEntry(
                source.kcalPer100g,
                source.proteinPer100g,
                source.fatPer100g,
                source.carbsPer100g,
                source.defaultGrams,
            )
            val candidateId = "c${candidates.size + 1}"
            ids[candidateId] = source.foodId
            candidates += AiFoodCandidate(
                candidateId = candidateId,
                name = source.name.trim().take(80),
                portionLabel = source.portionLabel.trim().take(40),
                grams = source.defaultGrams,
                kcal = nutrition.kcal,
                proteinG = nutrition.proteinG,
                fatG = nutrition.fatG,
                carbsG = nutrition.carbsG,
            )
        }
        return AiFoodCandidateBundle(candidates, ids)
    }

    private fun validMacro(value: Double): Boolean = value.isFinite() && value >= 0.0
}

fun AiFoodCandidateBundle.toPromptJson(): String = buildJsonObject {
    putJsonArray("candidates") {
        publicCandidates.forEach { candidate ->
            addJsonObject {
                put("candidateId", candidate.candidateId)
                put("name", candidate.name)
                put("portionLabel", candidate.portionLabel)
                put("grams", candidate.grams)
                put("kcal", candidate.kcal)
                put("proteinG", candidate.proteinG)
                put("fatG", candidate.fatG)
                put("carbsG", candidate.carbsG)
            }
        }
    }
}.toString()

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
        preferences: AiUserPreferences? = null,
    ): AiFoodCandidateBundle? {
        if (task != AiInsightTask.NEXT_MEAL || !enabled) return null
        return select(rankedSources, avoidedFoodIds, preferences)
    }

    fun select(
        rankedSources: List<AiFoodCandidateSource>,
        avoidedFoodIds: Set<String>,
        preferences: AiUserPreferences? = null,
    ): AiFoodCandidateBundle {
        val seen = mutableSetOf<String>()
        val ids = mutableMapOf<String, String>()
        val candidates = mutableListOf<AiFoodCandidate>()
        val normalizedPreferences = preferences?.normalized()
        for (source in rankedSources) {
            if (candidates.size == 5) break
            if (source.foodId.isBlank() || source.foodId in avoidedFoodIds || !seen.add(source.foodId)) continue
            if (source.name.isBlank() || source.portionLabel.isBlank()) continue
            if (excludedByPreferences(source.name, normalizedPreferences)) continue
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

    private val strictAvoidAliases = mapOf(
        "花生" to listOf("花生"),
        "坚果" to listOf("坚果", "花生", "核桃", "杏仁", "腰果", "榛子", "开心果", "松子"),
        "乳制品" to listOf("奶", "芝士", "奶酪", "黄油", "酸奶", "乳清"),
        "鸡蛋" to listOf("鸡蛋", "蛋黄", "蛋饼", "蛋羹", "炒蛋", "煎蛋"),
        "海鲜" to listOf("海鲜", "虾", "蟹", "鱼", "贝", "蛤", "蚝", "鱿鱼", "章鱼"),
        "麸质" to listOf("面", "馒头", "面包", "饺", "饼", "麦", "糕"),
        "大豆" to listOf("大豆", "豆制品", "豆腐", "豆浆", "豆皮", "腐竹", "豆干", "毛豆"),
    )

    private fun excludedByPreferences(name: String, preferences: AiUserPreferences?): Boolean {
        if (preferences == null) return false
        val blockedNames = preferences.dietStrictAvoid.flatMap { strictAvoidAliases[it] ?: listOf(it) } +
            preferences.dietDislikes
        if (blockedNames.any { keyword -> keyword.isNotBlank() && name.contains(keyword, ignoreCase = true) }) {
            return true
        }
        return preferences.dietSpice == AiPreferenceOptions.SPICE_NONE && name.contains("辣")
    }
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

package com.joont.loseweight.domain.ai

class AiLocalFoodIndex(foods: List<LocalFoodSnapshot>) {
    private data class Candidate(val food: LocalFoodSnapshot, val normalized: String, val primary: Boolean)
    private val candidates = buildList {
        foods.forEach { food ->
            add(Candidate(food, AiLocalFoodMatcher.normalize(food.name), true))
            food.aliases.forEach { alias ->
                add(Candidate(food, AiLocalFoodMatcher.normalize(alias), false))
            }
        }
    }.filter { it.normalized.length >= 2 }

    fun match(draftName: String): LocalFoodSnapshot? {
        val target = AiLocalFoodMatcher.normalize(draftName)
        if (target.length < 2) return null
        data class Scored(val food: LocalFoodSnapshot, val score: Int)

        return candidates.asSequence()
            .mapNotNull { candidate ->
                val base = when {
                    candidate.normalized == target -> 10_000
                    target.contains(candidate.normalized) -> 5_000 + candidate.normalized.length * 10
                    candidate.normalized.contains(target) && target.length >= 2 -> 3_000 + target.length * 10
                    else -> 0
                }
                if (base > 0) Scored(candidate.food, base + if (candidate.primary) 10 else 0) else null
            }
            .maxByOrNull { it.score }
            ?.food
    }
}

object AiLocalFoodMatcher {
    private val bracketRegex = Regex("""\([^)]*\)""")
    private val leadingQuantityRegex = Regex(
        """^(?:一|两|三|半|小半|大|小|\d+(?:\.\d+)?)(?:碗|份|个|桶|杯|盘|包|袋|块|片|根|串|只|盒|瓶|勺)""",
    )
    private val qualifierRegex = Regex("""(?:含少量汤|少量汤|小半包|半包|常规份|大份|小份)""")
    private val separatorRegex = Regex("""[\s\-_/,，。.、:：]+""")

    fun match(draftName: String, foods: List<LocalFoodSnapshot>): LocalFoodSnapshot? =
        AiLocalFoodIndex(foods).match(draftName)

    internal fun normalize(raw: String): String {
        var value = raw.lowercase()
            .replace('（', '(')
            .replace('）', ')')
            .replace('【', '(')
            .replace('】', ')')
        while (bracketRegex.containsMatchIn(value)) value = bracketRegex.replace(value, "")
        value = value
            .replace(leadingQuantityRegex, "")
            .replace(qualifierRegex, "")
        return value.replace(separatorRegex, "")
    }
}

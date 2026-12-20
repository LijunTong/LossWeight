package com.joont.loseweight.domain.ai

object AiLocalFoodMatcher {
    fun match(draftName: String, foods: List<LocalFoodSnapshot>): LocalFoodSnapshot? {
        val target = normalize(draftName)
        if (target.length < 2) return null
        data class Scored(val food: LocalFoodSnapshot, val score: Int)

        return foods.asSequence()
            .flatMap { food ->
                sequence {
                    val names = listOf(food.name) + food.aliases
                    names.forEachIndexed { index, candidate ->
                        val normalized = normalize(candidate)
                        if (normalized.length < 2) return@forEachIndexed
                        val base = when {
                            normalized == target -> 10_000
                            target.contains(normalized) -> 5_000 + normalized.length * 10
                            normalized.contains(target) && target.length >= 2 -> 3_000 + target.length * 10
                            else -> 0
                        }
                        if (base > 0) yield(Scored(food, base + if (index == 0) 10 else 0))
                    }
                }
            }
            .maxByOrNull { it.score }
            ?.food
    }

    internal fun normalize(raw: String): String {
        var value = raw.lowercase()
            .replace('（', '(')
            .replace('）', ')')
            .replace('【', '(')
            .replace('】', ')')
        val bracket = Regex("""\([^)]*\)""")
        while (bracket.containsMatchIn(value)) value = bracket.replace(value, "")
        value = value
            .replace(Regex("""^(?:一|两|三|半|小半|大|小|\d+(?:\.\d+)?)(?:碗|份|个|桶|杯|盘|包|袋|块|片|根|串|只|盒|瓶|勺)"""), "")
            .replace(Regex("""(?:含少量汤|少量汤|小半包|半包|常规份|大份|小份)"""), "")
        return value.replace(Regex("""[\s\-_/,，。.、:：]+"""), "")
    }
}

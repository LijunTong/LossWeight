package com.joont.loseweight.domain.ai

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object AiEnvelopeEncoder {
    fun encodeRecordDrafts(envelope: AiEnvelope): String =
        buildJsonObject {
            put("kind", AiResponseKind.RECORD_DRAFTS.name)
            put("text", envelope.text)
            put("drafts", buildJsonArray {
                envelope.drafts.forEach { draft ->
                    add(buildJsonObject {
                        when (draft) {
                            is FoodDraft -> {
                                put("type", "FOOD")
                                put("name", draft.name)
                                draft.date?.let { put("date", it) }
                                draft.meal?.let { put("meal", it) }
                                draft.grams?.let { put("grams", it) }
                                draft.kcal?.let { put("kcal", it) }
                                draft.proteinG?.let { put("proteinG", it) }
                                draft.fatG?.let { put("fatG", it) }
                                draft.carbsG?.let { put("carbsG", it) }
                                draft.matchedFoodId?.let { put("matchedFoodId", it) }
                                put("assumptions", buildJsonArray { draft.assumptions.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                            }
                            is WeightDraft -> {
                                put("type", "WEIGHT")
                                draft.date?.let { put("date", it) }
                                put("kg", draft.kg)
                                draft.note?.let { put("note", it) }
                            }
                            is WaterDraft -> {
                                put("type", "WATER")
                                draft.date?.let { put("date", it) }
                                put("ml", draft.ml)
                            }
                            is ExerciseDraft -> {
                                put("type", "EXERCISE")
                                draft.date?.let { put("date", it) }
                                draft.typeId?.let { put("typeId", it) }
                                put("name", draft.name)
                                put("durationMin", draft.durationMin)
                                draft.intensity?.let { put("intensity", it) }
                                draft.manualKcal?.let { put("manualKcal", it) }
                                draft.note?.let { put("note", it) }
                            }
                        }
                    })
                }
            })
        }.toString()
}

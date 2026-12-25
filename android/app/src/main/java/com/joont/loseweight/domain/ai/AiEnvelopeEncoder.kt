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
                                draft.photoOrigin?.let { put("photoOrigin", it.name) }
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

    fun encodeDishEstimate(envelope: AiEnvelope): String =
        buildJsonObject {
            put("kind", AiResponseKind.DISH_ESTIMATE.name)
            put("text", envelope.text)
            envelope.dish?.let { draft ->
                put("dish", buildJsonObject {
                    put("name", draft.name)
                    draft.meal?.let { put("meal", it) }
                    draft.servingLabel?.let { put("servingLabel", it) }
                    draft.servingGrams?.let { put("servingGrams", it) }
                    draft.totalGrams?.let { put("totalGrams", it) }
                    put("components", buildJsonArray {
                        draft.components.forEach { component ->
                            add(buildJsonObject {
                                put("name", component.name)
                                component.grams?.let { put("grams", it) }
                                component.matchedFoodId?.let { put("matchedFoodId", it) }
                                component.estimatedKcalPer100g?.let { put("estimatedKcalPer100g", it) }
                                component.estimatedProteinPer100g?.let { put("estimatedProteinPer100g", it) }
                                component.estimatedFatPer100g?.let { put("estimatedFatPer100g", it) }
                                component.estimatedCarbsPer100g?.let { put("estimatedCarbsPer100g", it) }
                            })
                        }
                    })
                    draft.kcalMin?.let { put("kcalMin", it) }
                    draft.kcalMax?.let { put("kcalMax", it) }
                    draft.proteinG?.let { put("proteinG", it) }
                    draft.fatG?.let { put("fatG", it) }
                    draft.carbsG?.let { put("carbsG", it) }
                    put("assumptions", buildJsonArray { draft.assumptions.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                    put("confidence", draft.confidence)
                    draft.followUpQuestion?.let { put("followUpQuestion", it) }
                })
            }
        }.toString()

    fun encodePhoto(envelope: AiEnvelope): String =
        buildJsonObject {
            put("kind", AiResponseKind.PHOTO_NUTRITION.name)
            put("text", envelope.text)
            envelope.photo?.let { payload ->
                put(
                    "photo",
                    kotlinx.serialization.json.Json.parseToJsonElement(
                        com.joont.loseweight.domain.photo.PhotoNutritionEvaluator.encode(payload),
                    ),
                )
            }
        }.toString()
}

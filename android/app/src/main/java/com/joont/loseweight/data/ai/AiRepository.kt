package com.joont.loseweight.data.ai

import androidx.room.withTransaction
import com.joont.loseweight.data.HealthRepository
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.backup.HEALTH_DATA_EPOCH_KEY
import com.joont.loseweight.data.local.AiMessageEntity
import com.joont.loseweight.data.local.AiFoodAvoidanceEntity
import com.joont.loseweight.data.local.AiInsightFeedbackEntity
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodItemEntity
import com.joont.loseweight.data.local.FoodPortionEntity
import com.joont.loseweight.data.local.MetaEntity
import com.joont.loseweight.data.local.RecipeComponentEntity
import com.joont.loseweight.data.local.WaterEntryEntity
import com.joont.loseweight.data.local.WeightEntryEntity
import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiCompletionResult
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiEnvelopeEncoder
import com.joont.loseweight.domain.ai.AiEnvelopeParser
import com.joont.loseweight.domain.ai.AiInlineMealDraftFactory
import com.joont.loseweight.domain.ai.AiInsightSlot
import com.joont.loseweight.domain.ai.AiImageInput
import com.joont.loseweight.domain.ai.AiDraftDateRules
import com.joont.loseweight.domain.ai.AiLocalFoodIndex
import com.joont.loseweight.domain.ai.AiModelCatalog
import com.joont.loseweight.domain.ai.AiMenuItemRules
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiParseResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderConfig
import com.joont.loseweight.domain.ai.AiProviderPreset
import com.joont.loseweight.domain.ai.AiPromptComposer
import com.joont.loseweight.domain.ai.AiRecordDraft
import com.joont.loseweight.domain.ai.AiStreamEvent
import com.joont.loseweight.domain.ai.AiUserPreferences
import com.joont.loseweight.domain.ai.DishResolution
import com.joont.loseweight.domain.ai.DishResolutionResult
import com.joont.loseweight.domain.ai.ExerciseDraft
import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.ai.LocalFoodSnapshot
import com.joont.loseweight.domain.ai.NutritionSource
import com.joont.loseweight.domain.ai.WaterDraft
import com.joont.loseweight.domain.ai.WeightDraft
import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.FoodSourceLabels
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoFailure
import com.joont.loseweight.domain.photo.PhotoNutritionEvaluator
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.PhotoNutritionPrompt
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.rules.ExerciseCalculator
import com.joont.loseweight.domain.rules.NutritionCalculator
import com.joont.loseweight.domain.rules.StoredRecordLimits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface AiApplyResult {
    data class Applied(val entryIds: List<String>) : AiApplyResult
    data object AlreadyApplied : AiApplyResult
    data class Rejected(val message: String) : AiApplyResult
}

sealed interface AiPhotoResult {
    data class Recognized(val payload: PhotoNutritionPayload) : AiPhotoResult
    data class Failed(
        val errorKind: AiProvider.ErrorKind? = null,
        val failure: PhotoFailure? = null,
    ) : AiPhotoResult
}

sealed interface AiMenuSaveResult {
    data class Added(val added: Int, val existing: Int, val alreadyAdded: Boolean = false) : AiMenuSaveResult
    data class Rejected(val message: String) : AiMenuSaveResult
}

data class AiConfigSnapshot(
    val providerId: String,
    val baseUrl: String,
    val model: String,
    val modelCatalog: AiModelCatalog,
    val contextScope: String,
    val foodCandidatesEnabled: Boolean,
    val preferencesEnabled: Boolean,
    val preferences: AiUserPreferences,
    val hasKey: Boolean,
    val consentFingerprint: String,
)

@Serializable
internal data class AiWeightUndo(
    val id: String,
    val previousWeight: WeightEntryEntity? = null,
    val appliedWeight: WeightEntryEntity? = null,
)

@Serializable
internal data class UndoJournal(
    val version: Int = 0,
    val dataEpoch: String? = null,
    val foodIds: List<String> = emptyList(),
    val waterIds: List<String> = emptyList(),
    val exerciseIds: List<String> = emptyList(),
    val foodEntries: List<FoodEntryEntity> = emptyList(),
    val waterEntries: List<WaterEntryEntity> = emptyList(),
    val exerciseEntries: List<ExerciseEntryEntity> = emptyList(),
    val weights: List<AiWeightUndo> = emptyList(),
    val weightId: String? = null,
    val previousWeight: WeightEntryEntity? = null,
    val menuFoodIds: List<String> = emptyList(),
    val menuLinked: Boolean = false,
)

internal fun UndoJournal.weightUndosForUndo(): List<AiWeightUndo> {
    val recorded = weights.ifEmpty {
        listOfNotNull(weightId?.let { AiWeightUndo(it, previousWeight) })
    }
    return recorded.asReversed()
}

class AiRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val keyVault: AiKeyVault,
    private val provider: AiProvider,
    private val photoPreviewStore: AiPhotoPreviewStore,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun messages(conversationId: String): Flow<List<AiMessageEntity>> =
        db.aiMessageDao().observeRecentConversation(conversationId, CONVERSATION_PAGE_SIZE)
            .onEach { repairLinkedFoodRecords(it) }

    val insightFeedback: Flow<List<AiInsightFeedbackEntity>> =
        db.aiInsightFeedbackDao().observeAll()

    suspend fun messagesBefore(
        conversationId: String,
        createdAtMillis: Long,
        id: String,
        limit: Int = CONVERSATION_PAGE_SIZE,
    ): List<AiMessageEntity> =
        db.aiMessageDao().getConversationBefore(conversationId, createdAtMillis, id, limit).asReversed()
            .let { repairLinkedFoodRecords(it) }

    suspend fun hasMessagesBefore(conversationId: String, createdAtMillis: Long, id: String): Boolean =
        db.aiMessageDao().hasConversationBefore(conversationId, createdAtMillis, id)

    suspend fun messageById(id: String): AiMessageEntity? = db.aiMessageDao().getById(id)

    suspend fun config(): AiConfigSnapshot = withContext(Dispatchers.IO) {
        val prefs = settings.current()
        AiConfigSnapshot(
            providerId = prefs.aiProvider,
            baseUrl = prefs.aiBaseUrl,
            model = prefs.aiModel,
            modelCatalog = AiModelCatalogStore.decode(prefs.aiModelCatalogJson),
            contextScope = prefs.aiContextScope,
            foodCandidatesEnabled = prefs.aiFoodCandidatesEnabled,
            preferencesEnabled = prefs.aiPreferencesEnabled,
            preferences = AiUserPreferences.decode(prefs.aiPreferencesJson),
            hasKey = keyVault.hasKey(),
            consentFingerprint = prefs.aiConsentFingerprint,
        )
    }

    suspend fun conversationId(): String = settings.current().aiConversationId

    suspend fun hasKey(): Boolean = withContext(Dispatchers.IO) { keyVault.hasKey() }

    suspend fun saveKey(value: String) = withContext(Dispatchers.IO) { keyVault.saveKey(value) }

    suspend fun savePhotoPreview(messageId: String, jpegBytes: ByteArray): Boolean =
        withContext(Dispatchers.IO) { photoPreviewStore.save(messageId, jpegBytes) }

    suspend fun photoPreviews(messageIds: Collection<String>): Map<String, ByteArray> =
        withContext(Dispatchers.IO) { photoPreviewStore.load(messageIds) }

    private suspend fun readKey(): String? = withContext(Dispatchers.IO) { keyVault.readKey() }

    suspend fun saveConfiguration(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        consentFingerprint: String,
    ) = settings.saveAiConfiguration(providerId, baseUrl, model, contextScope, consentFingerprint)

    suspend fun saveModelCatalog(catalog: AiModelCatalog) =
        settings.saveAiModelCatalog(AiModelCatalogStore.encode(catalog))

    suspend fun saveFoodCandidatesEnabled(enabled: Boolean) =
        settings.saveAiFoodCandidatesEnabled(enabled)

    suspend fun saveContextScope(value: String) =
        withContext(Dispatchers.IO) { settings.saveAiContextScope(value) }

    suspend fun savePreferences(preferences: AiUserPreferences, enabled: Boolean) =
        withContext(Dispatchers.IO) { settings.saveAiPreferences(preferences, enabled) }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        text: String,
        structuredJson: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): AiMessageEntity {
        val message = AiMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = role,
            text = text,
            structuredJson = structuredJson,
            createdAtMillis = nowMillis,
        )
        db.aiMessageDao().upsert(message)
        return message
    }

    suspend fun appendInlineMealDraft(sourceMessageId: String, draft: FoodDraft): String? {
        val sourceConversationId = db.aiMessageDao().getById(sourceMessageId)?.conversationId
            ?: return "原消息已不存在"
        val foodId = draft.matchedFoodId ?: return "这份食物缺少本机来源"
        val food = db.foodDao().getItem(foodId)
        if (food == null || food.isArchived) return "这份食物已不在本机食物库"
        if (!NutritionCalculator.isValidGrams(draft.grams ?: 0.0)) return "这份草稿的份量无效"
        val id = AiInlineMealDraftFactory.messageId(sourceMessageId, foodId)
        if (db.aiMessageDao().getById(id) != null) return null
        val envelope = AiEnvelope(
            kind = com.joont.loseweight.domain.ai.AiResponseKind.RECORD_DRAFTS,
            text = INLINE_DRAFT_BANNER,
            drafts = listOf(draft),
        )
        db.aiMessageDao().upsert(
            AiMessageEntity(
                id = id,
                conversationId = sourceConversationId,
                role = "assistant",
                text = INLINE_DRAFT_BANNER,
                structuredJson = AiEnvelopeEncoder.encodeRecordDrafts(envelope),
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
        return null
    }

    suspend fun appendPhotoMealDraft(sourceMessageId: String, draft: FoodDraft): String? {
        if (draft.photoOrigin == null) return "这不是照片识别草稿"
        val source = db.aiMessageDao().getById(sourceMessageId) ?: return "原消息已不存在"
        val id = photoDraftMessageId(sourceMessageId)
        if (db.aiMessageDao().getById(id) != null) return null
        val envelope = AiEnvelope(
            kind = com.joont.loseweight.domain.ai.AiResponseKind.RECORD_DRAFTS,
            text = INLINE_DRAFT_BANNER,
            drafts = listOf(draft),
        )
        db.aiMessageDao().upsert(
            AiMessageEntity(
                id = id,
                conversationId = source.conversationId,
                role = "assistant",
                text = INLINE_DRAFT_BANNER,
                structuredJson = AiEnvelopeEncoder.encodeRecordDrafts(envelope),
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
        return null
    }

    suspend fun recordDraftPrepared(
        messageId: String,
        slot: AiInsightSlot,
        nowMillis: Long = System.currentTimeMillis(),
    ) = db.withTransaction {
        val dao = db.aiInsightFeedbackDao()
        val existing = dao.get(messageId, slot.name)
        dao.upsert(
            (existing ?: AiInsightFeedbackEntity(messageId, slot.name)).copy(
                draftPreparedAtMillis = nowMillis,
            ),
        )
    }

    suspend fun rateInsight(
        messageId: String,
        slot: AiInsightSlot,
        rating: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val sanitized = AiInsightFeedbackRules.sanitizeRating(rating) ?: return false
        db.withTransaction {
            val dao = db.aiInsightFeedbackDao()
            val existing = dao.get(messageId, slot.name)
            dao.upsert(
                (existing ?: AiInsightFeedbackEntity(messageId, slot.name)).copy(
                    rating = sanitized,
                    ratedAtMillis = nowMillis,
                ),
            )
        }
        return true
    }

    suspend fun avoidFood(
        foodId: String,
        sourceMessageId: String?,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (!AiInsightFeedbackRules.shouldPersistAvoidance(true) || foodId.isBlank()) return
        db.aiFoodAvoidanceDao().upsert(
            AiFoodAvoidanceEntity(foodId, nowMillis, sourceMessageId),
        )
    }

    suspend fun clearFoodAvoidance() = db.aiFoodAvoidanceDao().clearAll()

    suspend fun avoidedFoodIds(): Set<String> = db.aiFoodAvoidanceDao().getAllFoodIds().toSet()

    suspend fun clearMessages() {
        val currentConversationId = conversationId()
        val messageIds = mutableListOf<String>()
        db.withTransaction {
            db.aiMessageDao().getConversation(currentConversationId).forEach { message ->
                messageIds += message.id
                db.aiInsightFeedbackDao().deleteForMessage(message.id)
            }
            db.aiMessageDao().clearConversation(currentConversationId)
        }
        withContext(Dispatchers.IO) { messageIds.forEach { photoPreviewStore.delete(it) } }
    }

    suspend fun deleteMessage(messageId: String): Boolean {
        val deleted = db.withTransaction {
            if (db.aiMessageDao().getById(messageId) == null) return@withTransaction false
            db.aiInsightFeedbackDao().deleteForMessage(messageId)
            db.aiMessageDao().deleteById(messageId) > 0
        }
        if (deleted) withContext(Dispatchers.IO) { photoPreviewStore.delete(messageId) }
        return deleted
    }

    suspend fun complete(
        messages: List<AiChatMessage>,
    ): AiCompletionResult {
        val prefs = settings.current()
        val key = readKey() ?: return AiCompletionResult.Failure(AiProvider.ErrorKind.AUTH)
        return provider.complete(providerConfig(prefs.aiBaseUrl, prefs.aiProvider, prefs.aiModel, key), messages)
    }

    fun stream(messages: List<AiChatMessage>): Flow<AiStreamEvent> = flow {
        val prefs = settings.current()
        val key = readKey()
        if (key == null) {
            emit(AiStreamEvent.Failure(AiProvider.ErrorKind.AUTH))
            return@flow
        }
        emitAll(provider.stream(providerConfig(prefs.aiBaseUrl, prefs.aiProvider, prefs.aiModel, key), messages))
    }

    /** 仅发送当前照片、识别提示和所选模型；不携带聊天历史或健康摘要。 */
    suspend fun recognizePhoto(
        kind: PhotoKind,
        mimeType: String,
        base64: String,
        userText: String = "",
    ): AiPhotoResult {
        val prefs = settings.current()
        val key = readKey() ?: return AiPhotoResult.Failed(AiProvider.ErrorKind.AUTH)
        if (prefs.aiBaseUrl.isBlank() || prefs.aiModel.isBlank()) {
            return AiPhotoResult.Failed(AiProvider.ErrorKind.CONFIG)
        }
        val response = provider.completeWithImage(
            providerConfig(prefs.aiBaseUrl, prefs.aiProvider, prefs.aiModel, key),
            PhotoNutritionPrompt.forKind(kind, userText),
            AiImageInput(mimeType, base64),
        )
        return when (response) {
            is AiCompletionResult.Success -> when (
                val parsed = PhotoNutritionEvaluator.parseModelResponse(response.content, kind)
            ) {
                is com.joont.loseweight.domain.photo.PhotoParseResult.Success -> AiPhotoResult.Recognized(parsed.payload)
                is com.joont.loseweight.domain.photo.PhotoParseResult.Failure -> AiPhotoResult.Failed(failure = parsed.reason)
            }
            is AiCompletionResult.Failure -> AiPhotoResult.Failed(errorKind = response.kind)
        }
    }

    suspend fun loadModels(
        providerId: String,
        baseUrl: String,
        model: String,
        key: String?,
    ): AiModelsResult {
        val apiKey = key?.takeIf(String::isNotBlank) ?: readKey()
            ?: return AiModelsResult.Failure(AiProvider.ErrorKind.CONFIG)
        return provider.listModels(providerConfig(baseUrl, providerId, model, apiKey))
    }

    suspend fun testConnection(
        providerId: String,
        baseUrl: String,
        model: String,
        key: String?,
    ): AiConnectionTestResult {
        val apiKey = key?.takeIf(String::isNotBlank) ?: readKey()
            ?: return AiConnectionTestResult.Failure(AiProvider.ErrorKind.CONFIG)
        return provider.test(providerConfig(baseUrl, providerId, model, apiKey))
    }

    private suspend fun providerConfig(
        baseUrl: String,
        providerId: String,
        model: String,
        key: String,
    ): AiProviderConfig {
        val preset = AiProviderPreset.fromId(providerId)
        val usesPresetEndpoint = preset != null &&
            preset != AiProviderPreset.CUSTOM &&
            baseUrl.trimEnd('/') == preset.baseUrl.trimEnd('/')
        return AiProviderConfig(
            baseUrl = baseUrl,
            model = model,
            apiKey = key,
            modelsBaseUrl = preset?.modelsBaseUrl?.takeIf { usesPresetEndpoint },
            sessionId = if (usesPresetEndpoint && preset?.requiresSessionHeader == true) settings.aiSessionId() else null,
        )
    }

    suspend fun applyDraft(messageId: String, envelope: AiEnvelope, today: LocalDate): AiApplyResult {
        if (envelope.kind != com.joont.loseweight.domain.ai.AiResponseKind.RECORD_DRAFTS || envelope.drafts.isEmpty()) {
            return AiApplyResult.Rejected("没有可记录的草稿")
        }
        return db.withTransaction {
            val message = db.aiMessageDao().getById(messageId) ?: return@withTransaction AiApplyResult.Rejected("草稿已不存在")
            if (message.appliedAtMillis != null) return@withTransaction AiApplyResult.AlreadyApplied
            val localFoods = db.foodDao().getAllAvailableItems().map { it.toAiSnapshot() }
            val localIndex = AiLocalFoodIndex(localFoods)
            val foodIds = mutableListOf<String>()
            val waterIds = mutableListOf<String>()
            val exerciseIds = mutableListOf<String>()
            val foodEntries = mutableListOf<FoodEntryEntity>()
            val waterEntries = mutableListOf<WaterEntryEntity>()
            val exerciseEntries = mutableListOf<ExerciseEntryEntity>()
            var exerciseWeight: Double? = null
            var exerciseWeightLoaded = false
            val weightUndos = mutableListOf<AiWeightUndo>()
            val resolvedDrafts = mutableListOf<AiRecordDraft>()
            val now = System.currentTimeMillis()
            for (draft in envelope.drafts) {
                when (draft) {
                    is FoodDraft -> {
                        val day = parseDay(draft.date, today) ?: return@withTransaction AiApplyResult.Rejected("食物日期无效")
                        val meal = MealType.fromAiValue(draft.meal)?.name
                            ?: return@withTransaction AiApplyResult.Rejected("食物餐次无效")
                        val grams = draft.grams ?: return@withTransaction AiApplyResult.Rejected("食物克数缺失")
                        if (!NutritionCalculator.isValidGrams(grams)) return@withTransaction AiApplyResult.Rejected("食物克数超出范围")
                        val local = if (draft.photoOrigin != null) {
                            null
                        } else {
                            draft.matchedFoodId?.let { id -> localFoods.firstOrNull { it.id == id } }
                                ?: localIndex.match(draft.name)
                        }
                        val name = local?.name ?: draft.name.trim()
                        if (!StoredRecordLimits.isValidFoodName(name)) {
                            return@withTransaction AiApplyResult.Rejected("食物名称过长或为空")
                        }
                        val nutrition = if (local != null) {
                            NutritionCalculator.forEntry(
                                local.kcalPer100g, local.proteinPer100g, local.fatPer100g, local.carbsPer100g, grams,
                            )
                        } else {
                            val kcal = draft.kcal ?: return@withTransaction AiApplyResult.Rejected("未匹配食物缺少热量")
                            val protein = draft.proteinG ?: return@withTransaction AiApplyResult.Rejected("未匹配食物缺少蛋白质")
                            val fat = draft.fatG ?: return@withTransaction AiApplyResult.Rejected("未匹配食物缺少脂肪")
                            val carbs = draft.carbsG ?: return@withTransaction AiApplyResult.Rejected("未匹配食物缺少碳水")
                            if (listOf(kcal, protein, fat, carbs).any { !it.isFinite() || it < 0.0 }) {
                                return@withTransaction AiApplyResult.Rejected("食物营养值无效")
                            }
                            com.joont.loseweight.domain.model.NutritionSnapshot(
                                kcal = kcal.roundToInt(), proteinG = protein, fatG = fat, carbsG = carbs,
                            )
                        }
                        if (!StoredRecordLimits.isValidEntryNutrition(nutrition.kcal, nutrition.proteinG, nutrition.fatG, nutrition.carbsG)) {
                            return@withTransaction AiApplyResult.Rejected("食物营养值超出可记录范围")
                        }
                        val id = UUID.randomUUID().toString()
                        foodEntries +=
                            FoodEntryEntity(
                                id, day.toEpochDay(), meal, local?.id, name, grams,
                                nutrition.kcal, nutrition.proteinG, nutrition.fatG, nutrition.carbsG,
                                null, "AI 记录", now, now, now,
                                source = when {
                                    draft.photoOrigin == MeasureOrigin.LABEL -> FoodSourceLabels.PHOTO_LABEL
                                    draft.photoOrigin == MeasureOrigin.USER_INPUT -> FoodSourceLabels.PHOTO_MANUAL
                                    local != null -> db.foodDao().getItem(local.id)?.source
                                    else -> FoodSourceLabels.AI_ESTIMATE
                                },
                            )
                        foodIds += id
                        resolvedDrafts += draft.copy(date = day.toString())
                    }
                    is WaterDraft -> {
                        val day = parseDay(draft.date, today) ?: return@withTransaction AiApplyResult.Rejected("饮水日期无效")
                        if (draft.ml !in 50..1000) return@withTransaction AiApplyResult.Rejected("饮水量超出范围")
                        val id = UUID.randomUUID().toString()
                        waterEntries += WaterEntryEntity(id, day.toEpochDay(), draft.ml, now)
                        waterIds += id
                        resolvedDrafts += draft.copy(date = day.toString())
                    }
                    is WeightDraft -> {
                        val day = parseDay(draft.date, today) ?: return@withTransaction AiApplyResult.Rejected("体重日期无效")
                        if (!draft.kg.isFinite() || draft.kg !in 20.0..300.0) return@withTransaction AiApplyResult.Rejected("体重超出范围")
                        val existing = db.weightDao().getByDay(day.toEpochDay())
                        val id = existing?.id ?: UUID.randomUUID().toString()
                        val rounded = NutritionCalculator.round1(draft.kg)
                        val applied = WeightEntryEntity(
                            id, day.toEpochDay(), rounded, now, draft.note?.take(200),
                            existing?.createdAtMillis ?: now, now,
                        )
                        db.weightDao().upsert(applied)
                        weightUndos += AiWeightUndo(id, existing, applied)
                        resolvedDrafts += draft.copy(date = day.toString())
                    }
                    is ExerciseDraft -> {
                        val day = parseDay(draft.date, today) ?: return@withTransaction AiApplyResult.Rejected("运动日期无效")
                        if (draft.durationMin !in StoredRecordLimits.EXERCISE_DURATION_MIN) {
                            return@withTransaction AiApplyResult.Rejected("运动时长超出范围")
                        }
                        val type = draft.typeId?.let { db.exerciseDao().getType(it) }
                            ?: db.exerciseDao().findTypeByName(draft.name)
                            ?: return@withTransaction AiApplyResult.Rejected("未找到运动类型")
                        if (!StoredRecordLimits.isValidFoodName(type.name)) {
                            return@withTransaction AiApplyResult.Rejected("运动名称过长或为空")
                        }
                        if (!exerciseWeightLoaded) {
                            exerciseWeight = db.weightDao().getLatest()?.weightKg ?: db.profileDao().get()?.startWeightKg
                            exerciseWeightLoaded = true
                        }
                        val weight = exerciseWeight
                        val manual = draft.manualKcal
                        if (manual != null && manual !in StoredRecordLimits.EXERCISE_KCAL) {
                            return@withTransaction AiApplyResult.Rejected("运动消耗超出范围")
                        }
                        if (manual == null && weight == null) return@withTransaction AiApplyResult.Rejected("运动缺少体重或手动消耗")
                        val kcal = manual ?: ExerciseCalculator.estimateKcal(type.met, weight ?: 0.0, draft.durationMin)
                        if (kcal !in StoredRecordLimits.EXERCISE_KCAL) {
                            return@withTransaction AiApplyResult.Rejected("运动消耗超出可记录范围")
                        }
                        val id = UUID.randomUUID().toString()
                        exerciseEntries +=
                            ExerciseEntryEntity(
                                id, day.toEpochDay(), type.id, type.name, draft.durationMin,
                                draft.intensity?.uppercase()?.takeIf { it in ExerciseIntensity.entries.map(ExerciseIntensity::name) }
                                    ?: ExerciseIntensity.MODERATE.name,
                                if (manual != null) 0.0 else type.met,
                                if (manual != null) 0.0 else weight ?: 0.0,
                                kcal, type.id == "strength", draft.note?.take(200), now, now, now,
                            )
                        exerciseIds += id
                        resolvedDrafts += draft.copy(date = day.toString())
                    }
                }
            }
            if (foodEntries.isNotEmpty()) db.foodEntryDao().upsertAll(foodEntries)
            if (waterEntries.isNotEmpty()) db.bodyMetricDao().insertWaterAll(waterEntries)
            if (exerciseEntries.isNotEmpty()) db.exerciseDao().upsertAll(exerciseEntries)
            val journal = UndoJournal(
                version = 2,
                dataEpoch = ensureDataEpoch(),
                foodIds = foodIds,
                waterIds = waterIds,
                exerciseIds = exerciseIds,
                foodEntries = foodEntries,
                waterEntries = waterEntries,
                exerciseEntries = exerciseEntries,
                weights = weightUndos,
            )
            val ids = foodIds + waterIds + exerciseIds + weightUndos.map { it.id }
            if (db.aiMessageDao().markApplied(messageId, now, json.encodeToString(journal)) != 1) {
                return@withTransaction AiApplyResult.AlreadyApplied
            }
            db.aiMessageDao().upsert(
                message.copy(
                    structuredJson = AiEnvelopeEncoder.encodeRecordDrafts(envelope.copy(drafts = resolvedDrafts)),
                    appliedAtMillis = now,
                    appliedEntryIdsJson = json.encodeToString(journal),
                ),
            )
            AiApplyResult.Applied(ids)
        }
    }

    suspend fun undoDraft(messageId: String): String? = db.withTransaction {
        val message = db.aiMessageDao().getById(messageId) ?: return@withTransaction "没有找到这份 AI 记录"
        val journal = message.appliedEntryIdsJson?.let { runCatching { json.decodeFromString<UndoJournal>(it) }.getOrNull() }
            ?: return@withTransaction "这份记录没有可撤销内容"
        if (journal.version < 2 || journal.dataEpoch == null || journal.dataEpoch != currentDataEpoch()) {
            return@withTransaction "数据已恢复或这份记录来自旧版本，无法自动撤销。请到记录页手动核对。"
        }
        val modified = "这份记录之后被修改过，已停止撤销。请到记录页手动调整。"
        for (expected in journal.foodEntries) {
            val current = db.foodEntryDao().getById(expected.id)
            if (current != null && current != expected) return@withTransaction modified
        }
        for (expected in journal.waterEntries) {
            val current = db.bodyMetricDao().getWaterById(expected.id)
            if (current != null && current != expected) return@withTransaction modified
        }
        for (expected in journal.exerciseEntries) {
            val current = db.exerciseDao().getById(expected.id)
            if (current != null && current != expected) return@withTransaction modified
        }
        val weightUndos = mutableListOf<AiWeightUndo>()
        for (undo in journal.weightUndosForUndo()) {
            val applied = undo.appliedWeight ?: return@withTransaction modified
            val current = db.weightDao().getByDay(applied.epochDay)
            if (current == null) continue
            if (current != applied) return@withTransaction modified
            weightUndos += undo
        }
        if (journal.foodIds.isNotEmpty()) db.foodEntryDao().deleteByIds(journal.foodIds)
        if (journal.waterIds.isNotEmpty()) db.bodyMetricDao().deleteWaterByIds(journal.waterIds)
        if (journal.exerciseIds.isNotEmpty()) db.exerciseDao().deleteByIds(journal.exerciseIds)
        weightUndos.forEach { undo ->
            val previous = undo.previousWeight
            if (previous != null) db.weightDao().upsert(previous)
            else db.weightDao().deleteById(undo.appliedWeight?.id ?: undo.id)
        }
        if (journal.menuFoodIds.isNotEmpty()) db.foodDao().deleteItems(journal.menuFoodIds)
        db.aiMessageDao().upsert(message.copy(appliedAtMillis = null, appliedEntryIdsJson = null))
        null
    }

    fun menuAddedFor(appliedEntryIdsJson: String?): Boolean =
        decodeJournal(appliedEntryIdsJson)?.menuLinked == true

    private suspend fun linkFoodEntries(
        journal: UndoJournal,
        foods: List<FoodItemEntity>,
    ): UndoJournal {
        val links = AiMenuLinkRules.links(journal, foods)
        if (links.isEmpty()) return journal
        val applied = links.filter { (entryId, foodId) ->
            db.foodEntryDao().linkFood(entryId, foodId) == 1
        }
        return AiMenuLinkRules.applyLinks(journal, applied)
    }

    /**
     * 旧版本只保存了菜品，没有回填原记录的 foodId。
     * 打开对话页时补上已有对应菜品的记录，只更新仍为空的关联和撤销日志。
     */
    private suspend fun repairLinkedFoodRecords(rows: List<AiMessageEntity>): List<AiMessageEntity> =
        db.withTransaction {
            val needsRepair = rows.any { message ->
                val journal = decodeJournal(message.appliedEntryIdsJson)
                journal?.menuLinked == true && journal.foodEntries.any { it.foodId == null }
            }
            if (!needsRepair) return@withTransaction rows
            val foods = db.foodDao().getAllAvailableItems()
            rows.map { message ->
                val journal = decodeJournal(message.appliedEntryIdsJson)
                if (journal?.menuLinked != true) return@map message
                val repaired = linkFoodEntries(journal, foods)
                if (repaired == journal) return@map message
                message.copy(appliedEntryIdsJson = json.encodeToString(repaired)).also {
                    db.aiMessageDao().upsert(it)
                }
            }
        }

    suspend fun saveCustomDish(resolution: DishResolution): String? = db.withTransaction {
        val name = resolution.dishName.trim()
        if (name.isBlank()) return@withTransaction "菜品名称为空"
        if (name.length > StoredRecordLimits.MAX_FOOD_NAME) {
            return@withTransaction "菜品名称过长（最多 ${StoredRecordLimits.MAX_FOOD_NAME} 字）"
        }
        val servingLabel = resolution.servingLabel?.trim()?.takeIf(String::isNotEmpty) ?: "1 份"
        if (servingLabel.length > StoredRecordLimits.MAX_PORTION_LABEL) {
            return@withTransaction "份量名称过长（最多 ${StoredRecordLimits.MAX_PORTION_LABEL} 字）"
        }
        val per100g = resolution.per100g
        if (!StoredRecordLimits.isValidStoredFoodNutrition(per100g.kcal.toDouble(), per100g.proteinG, per100g.fatG, per100g.carbsG)) {
            return@withTransaction "菜品营养估算超出可保存范围"
        }
        if (!resolution.servingGrams.isFinite() || resolution.servingGrams !in StoredRecordLimits.DISH_SERVING_GRAMS) {
            return@withTransaction "菜品份量无效（每份需在 1–2000 g 之间）"
        }
        if (resolution.components.isEmpty()) return@withTransaction "缺少菜品组成"
        if (resolution.components.any { !StoredRecordLimits.isValidFoodName(it.name) }) {
            return@withTransaction "配料名称无效或过长"
        }
        if (resolution.components.any { !it.grams.isFinite() || it.grams !in StoredRecordLimits.RECIPE_COMPONENT_GRAMS }) {
            return@withTransaction "配料克数超出可保存范围"
        }
        if (resolution.components.any { (it.foodId?.length ?: 0) > 100 }) {
            return@withTransaction "配料来源无效"
        }
        val existing = db.foodDao().findAvailableByName(name)
        if (existing != null) {
            return@withTransaction if (isSameSavedDish(existing, resolution, servingLabel)) {
                null
            } else {
                "已有同名菜品「$name」，请换个名称或直接使用已有菜品"
            }
        }
        val now = System.currentTimeMillis()
        val dishId = "ai_dish_${UUID.randomUUID()}"
        db.foodDao().upsertItems(
            listOf(
                FoodItemEntity(
                    dishId, name, "", "DISH",
                    per100g.kcal.toDouble(), per100g.proteinG, per100g.fatG, per100g.carbsG,
                    false, false, "ai_estimate", "ai-recipe-v1", now, now,
                ),
            ),
        )
        db.foodDao().upsertPortions(
            listOf(
                FoodPortionEntity(
                    "${dishId}_portion", dishId,
                    servingLabel, resolution.servingGrams,
                    0, true,
                ),
            ),
        )
        db.recipeComponentDao().clearForDish(dishId)
        db.recipeComponentDao().upsertAll(
            resolution.components.mapIndexed { index, component ->
                RecipeComponentEntity(
                    "${dishId}_component_$index", dishId, component.foodId, component.name, component.grams,
                    component.source.name, "ai-recipe-v1", index,
                )
            },
        )
        null
    }

    suspend fun saveRecordedFoodsToMenu(messageId: String, envelope: AiEnvelope): AiMenuSaveResult = db.withTransaction {
        if (envelope.kind != com.joont.loseweight.domain.ai.AiResponseKind.RECORD_DRAFTS) {
            return@withTransaction AiMenuSaveResult.Rejected("没有可加入菜单的食物")
        }
        val message = db.aiMessageDao().getById(messageId) ?: return@withTransaction AiMenuSaveResult.Rejected("这条记录已不存在")
        if (message.appliedAtMillis == null) return@withTransaction AiMenuSaveResult.Rejected("请先确认记录")
        val journal = decodeJournal(message.appliedEntryIdsJson) ?: UndoJournal()
        if (journal.version < 2 || journal.dataEpoch == null || journal.dataEpoch != currentDataEpoch()) {
            return@withTransaction AiMenuSaveResult.Rejected("这份记录已过期，请重新确认后再试。")
        }
        if (journal.menuLinked) {
            val repaired = linkFoodEntries(journal, db.foodDao().getAllAvailableItems())
            if (repaired != journal) {
                db.aiMessageDao().upsert(
                    message.copy(appliedEntryIdsJson = json.encodeToString(repaired)),
                )
            }
            return@withTransaction AiMenuSaveResult.Added(0, 0, alreadyAdded = true)
        }
        val foods = envelope.drafts.filterIsInstance<FoodDraft>().filter { it.matchedFoodId.isNullOrBlank() }
        if (foods.isEmpty()) return@withTransaction AiMenuSaveResult.Rejected("没有可加入菜单的食物")
        var added = 0
        var existing = 0
        val createdIds = mutableListOf<String>()
        val linkedFoods = mutableListOf<FoodItemEntity>()
        val now = System.currentTimeMillis()
        for (draft in foods) {
            val values = AiMenuItemRules.fromDraft(draft)
                ?: return@withTransaction AiMenuSaveResult.Rejected("这条记录缺少有效克数或营养信息，或超出可保存范围")
            val saved = db.foodDao().findAvailableByName(values.name)
            if (saved != null) {
                existing++
                linkedFoods += saved
                continue
            }
            val foodId = "ai_food_${UUID.randomUUID()}"
            val created = FoodItemEntity(
                foodId, values.name, "", "DISH",
                values.kcalPer100g, values.proteinPer100g, values.fatPer100g, values.carbsPer100g,
                false, false,
                when (draft.photoOrigin) {
                    MeasureOrigin.LABEL -> FoodSourceLabels.PHOTO_LABEL
                    MeasureOrigin.USER_INPUT -> FoodSourceLabels.PHOTO_MANUAL
                    else -> FoodSourceLabels.AI_ESTIMATE
                },
                "ai-record-v1", now, now,
            )
            db.foodDao().upsertItems(listOf(created))
            linkedFoods += created
            db.foodDao().upsertPortions(
                listOf(
                    FoodPortionEntity(
                        "${foodId}_portion", foodId, "1 份",
                        values.portionGrams, 0, true,
                    ),
                ),
            )
            added++
            createdIds += foodId
        }
        val linkedJournal = linkFoodEntries(
            journal.copy(menuFoodIds = journal.menuFoodIds + createdIds, menuLinked = true),
            linkedFoods,
        )
        db.aiMessageDao().upsert(
            message.copy(
                appliedEntryIdsJson = json.encodeToString(linkedJournal),
            ),
        )
        AiMenuSaveResult.Added(added, existing)
    }

    private suspend fun isSameSavedDish(
        existing: FoodItemEntity,
        resolution: DishResolution,
        servingLabel: String,
    ): Boolean {
        if (existing.source != "ai_estimate" || existing.sourceVersion != "ai-recipe-v1") return false
        val per100g = resolution.per100g
        if (
            existing.kcalPer100g != per100g.kcal.toDouble() ||
            existing.proteinPer100g != per100g.proteinG ||
            existing.fatPer100g != per100g.fatG ||
            existing.carbsPer100g != per100g.carbsG
        ) {
            return false
        }
        val portion = db.foodDao().portionsFor(existing.id).firstOrNull { it.isDefault } ?: return false
        if (portion.label != servingLabel || abs(portion.grams - resolution.servingGrams) > 0.001) return false
        val stored = db.recipeComponentDao().getForDish(existing.id)
        if (stored.size != resolution.components.size) return false
        return stored.zip(resolution.components).all { (saved, incoming) ->
            saved.nameSnapshot == incoming.name &&
                saved.grams == incoming.grams &&
                saved.ingredientFoodId == incoming.foodId &&
                saved.source == incoming.source.name
        }
    }

    private fun parseDay(value: String?, today: LocalDate): LocalDate? =
        AiDraftDateRules.parse(value, today)

    private fun decodeJournal(raw: String?): UndoJournal? =
        raw?.let { runCatching { json.decodeFromString<UndoJournal>(it) }.getOrNull() }

    private suspend fun currentDataEpoch(): String? =
        db.metaDao().get(HEALTH_DATA_EPOCH_KEY)?.takeIf { it.isNotBlank() }

    private suspend fun ensureDataEpoch(): String {
        currentDataEpoch()?.let { return it }
        val created = UUID.randomUUID().toString()
        db.metaDao().put(MetaEntity(HEALTH_DATA_EPOCH_KEY, created))
        return created
    }

    private fun FoodItemEntity.toAiSnapshot(): LocalFoodSnapshot {
        return LocalFoodSnapshot(
            id = id,
            name = name,
            kcalPer100g = kcalPer100g,
            proteinPer100g = proteinPer100g,
            fatPer100g = fatPer100g,
            carbsPer100g = carbsPer100g,
            aliases = aliases.split("|").map(String::trim).filter(String::isNotBlank),
        )
    }

    companion object {
        const val CONVERSATION_ID = "default"
        const val CONVERSATION_PAGE_SIZE = 40
        const val INLINE_DRAFT_BANNER = "这是建议草稿，不代表已经吃过；确认后才会写入"
        fun photoDraftMessageId(sourceMessageId: String): String =
            "photo-draft-${UUID.nameUUIDFromBytes("$sourceMessageId:photo-meal-draft".toByteArray(Charsets.UTF_8))}"
        val SYSTEM_PROMPT: String get() = AiPromptComposer.BASE_SYSTEM_PROMPT
    }
}

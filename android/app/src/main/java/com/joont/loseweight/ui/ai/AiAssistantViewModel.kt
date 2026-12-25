package com.joont.loseweight.ui.ai

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joont.loseweight.data.ai.AiApplyResult
import com.joont.loseweight.data.ai.AiMenuSaveResult
import com.joont.loseweight.data.ai.AiPhotoResult
import com.joont.loseweight.data.ai.AiRepository
import com.joont.loseweight.data.diagnostics.DiagnosticLogArea
import com.joont.loseweight.data.diagnostics.DiagnosticLogCode
import com.joont.loseweight.data.diagnostics.DiagnosticLogLevel
import com.joont.loseweight.data.diagnostics.DiagnosticLogStage
import com.joont.loseweight.data.diagnostics.DiagnosticLogStore
import com.joont.loseweight.data.local.AiMessageEntity
import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiContextBuilder
import com.joont.loseweight.domain.ai.AiContextSnapshot
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiEnvelopeEncoder
import com.joont.loseweight.domain.ai.AiEnvelopeParser
import com.joont.loseweight.domain.ai.AiHealthContextInput
import com.joont.loseweight.domain.ai.AiInsightContext
import com.joont.loseweight.domain.ai.AiInsightContextInput
import com.joont.loseweight.domain.ai.AiInsightContextBuilder
import com.joont.loseweight.domain.ai.AiInsightResponseResult
import com.joont.loseweight.domain.ai.AiInsightSlot
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiFoodCandidateBundle
import com.joont.loseweight.domain.ai.AiFoodCandidateSelector
import com.joont.loseweight.domain.ai.AiFoodCandidateSource
import com.joont.loseweight.domain.ai.AiInlineMealDraftFactory
import com.joont.loseweight.domain.ai.AiLocalDataRequestDetector
import com.joont.loseweight.domain.ai.AiModelCatalog
import com.joont.loseweight.domain.ai.AiModelCatalogRules
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiParseResult
import com.joont.loseweight.domain.ai.AiPhotoMealDraftFactory
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderPreset
import com.joont.loseweight.domain.ai.AiPromptComposer
import com.joont.loseweight.domain.ai.AiReplyParseResult
import com.joont.loseweight.domain.ai.AiReplyParser
import com.joont.loseweight.domain.ai.AiRequestPlanner
import com.joont.loseweight.domain.ai.AiRequestContext
import com.joont.loseweight.domain.ai.AiResponseKind
import com.joont.loseweight.domain.ai.AiSafeDisplayText
import com.joont.loseweight.domain.ai.AiStreamEvent
import com.joont.loseweight.domain.ai.AiStreamingTextExtractor
import com.joont.loseweight.domain.ai.AiStoredDecodeResult
import com.joont.loseweight.domain.ai.AiStoredEnvelopeCodec
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiUserPreferences
import com.joont.loseweight.domain.ai.DishResolution
import com.joont.loseweight.domain.ai.DishResolutionResult
import com.joont.loseweight.domain.ai.DishNutritionResolver
import com.joont.loseweight.domain.photo.PhotoFailure
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.PhotoStatus
import com.joont.loseweight.domain.ai.LocalFoodSnapshot
import com.joont.loseweight.domain.ai.AiRecordDraft
import com.joont.loseweight.domain.rules.MealSuggestionRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

data class AiChatEntry(
    val id: String,
    val role: String,
    val text: String,
    val createdAtMillis: Long,
    val rawContent: String? = null,
    val envelope: AiEnvelope? = null,
    val evidence: List<AiEvidenceFact> = emptyList(),
    val foodCandidates: AiFoodCandidateBundle? = null,
    val applied: Boolean = false,
    val menuAdded: Boolean = false,
)

data class AiUiState(
    val providerId: String = AiProviderPreset.CUSTOM.id,
    val baseUrl: String = "",
    val model: String = "",
    val contextScope: String = AiContextScope.DETAILED.name,
    val foodCandidatesEnabled: Boolean = false,
    val preferencesEnabled: Boolean = true,
    val userPreferences: AiUserPreferences = AiUserPreferences.Empty,
    val hasKey: Boolean = false,
    val consentFingerprint: String = "",
    val modelCatalog: AiModelCatalog = AiModelCatalog(),
    val loadingModels: Boolean = false,
    val testing: Boolean = false,
    val modelTestMessage: String? = null,
    val messages: List<AiChatEntry> = emptyList(),
    /** 只保留本次进程内成功识别的聊天缩略图；不做磁盘持久化。 */
    val photoPreviews: Map<String, ImageBitmap> = emptyMap(),
    val hasEarlierMessages: Boolean = false,
    val loadingEarlierMessages: Boolean = false,
    val input: String = "",
    val sending: Boolean = false,
    val streamingReply: String = "",
    val streamingCreatedAtMillis: Long? = null,
    val insightLoading: Boolean = false,
    val applyingDraftId: String? = null,
    val undoingDraftId: String? = null,
    val savingDish: Boolean = false,
    val savingMenuFor: String? = null,
    val preparingDraftFor: String? = null,
    val error: String? = null,
    val settingsError: String? = null,
    val canRetry: Boolean = false,
    val validationFailed: Boolean = false,
    val insightRatings: Map<String, String> = emptyMap(),
    val avoidedFoodIds: Set<String> = emptySet(),
    val lastActionMessage: String? = null,
    val pendingLocalAnalysis: PendingLocalAnalysisRequest? = null,
)

data class PendingLocalAnalysisRequest(
    val prompt: String,
    val task: AiInsightTask,
    val userMessageId: String,
    val clarificationMessageId: String,
)

internal fun pendingLocalAnalysisRequest(
    processed: AiInsightResponseResult.Plain,
    requestedTask: AiInsightTask?,
    recoveredAsRecord: Boolean,
    prompt: String,
    userMessageId: String,
    clarificationMessageId: String,
): PendingLocalAnalysisRequest? {
    if (requestedTask != null || recoveredAsRecord || !processed.requiresLocalData) return null
    return PendingLocalAnalysisRequest(
        prompt = prompt,
        task = processed.clarificationTask ?: AiRequestPlanner.taskForLocalAnalysis(prompt),
        userMessageId = userMessageId,
        clarificationMessageId = clarificationMessageId,
    )
}

/**
 * 模型只在正文里口头索要本机记录时，补上与 request_local_data 动作等价的确认请求。
 */
internal fun localAnalysisRequestFromText(
    displayedReply: String,
    prompt: String,
    userMessageId: String,
    clarificationMessageId: String,
): PendingLocalAnalysisRequest? {
    if (!AiLocalDataRequestDetector.requestsLocalRecords(displayedReply)) return null
    return PendingLocalAnalysisRequest(
        prompt = prompt,
        task = AiRequestPlanner.taskForLocalAnalysis(prompt),
        userMessageId = userMessageId,
        clarificationMessageId = clarificationMessageId,
    )
}

/**
 * 旧回复没有动作块，但最后一条用户消息之后的一组助手回复仍在索要本机记录。
 */
internal fun pendingLocalAnalysisFromHistory(messages: List<AiChatEntry>): PendingLocalAnalysisRequest? {
    val lastUserIndex = messages.indexOfLast { it.role == "user" }
    if (lastUserIndex < 0) return null
    val user = messages[lastUserIndex]
    val replies = messages.subList(lastUserIndex + 1, messages.size)
    if (replies.isEmpty() || replies.any { it.role != "assistant" }) return null
    return localAnalysisRequestFromText(
        displayedReply = replies.joinToString("\n") { it.text },
        prompt = user.text,
        userMessageId = user.id,
        clarificationMessageId = replies.first().id,
    )
}

class AiAssistantViewModel(
    private val repository: AiRepository,
    private val diagnostics: DiagnosticLogStore,
) : ViewModel() {
    private data class CachedEntry(val signature: String, val entry: AiChatEntry)
    private data class RetryRequest(
        val text: String,
        val userMessageId: String,
        val requestedTask: AiInsightTask? = null,
    )

    private data class PreparedConfiguration(
        val providerId: String,
        val baseUrl: String,
        val model: String,
        val contextScope: String,
        val key: String?,
        val fingerprint: String,
        val receiverChanged: Boolean,
    )

    private val _state = MutableStateFlow(AiUiState())
    val state: StateFlow<AiUiState> = _state
    private var sendJob: Job? = null
    private var photoJob: Job? = null
    private var messagesJob: Job? = null
    private var retryRequest: RetryRequest? = null
    private var conversationId: String = "default"
    private val entryCache = mutableMapOf<String, CachedEntry>()

    private fun log(
        level: DiagnosticLogLevel,
        code: DiagnosticLogCode,
        stage: DiagnosticLogStage,
        detail: String? = null,
        error: Throwable? = null,
    ) {
        viewModelScope.launch {
            diagnostics.record(level, DiagnosticLogArea.AI, code, stage, detail, error)
        }
    }

    private fun logInsightDiagnostic(
        code: String?,
        detail: String?,
    ) {
        val diagnosticCode = code?.let { raw ->
            DiagnosticLogCode.entries.firstOrNull { it.name == raw }
        } ?: return
        val stage = if (diagnosticCode == DiagnosticLogCode.AI_RESPONSE_PARSE_FAILED) {
            DiagnosticLogStage.RESPONSE_PARSE
        } else {
            DiagnosticLogStage.RESPONSE_VALIDATE
        }
        val level = if (diagnosticCode == DiagnosticLogCode.AI_RESPONSE_VALIDATION_DEGRADED) {
            DiagnosticLogLevel.WARN
        } else {
            DiagnosticLogLevel.ERROR
        }
        log(level, diagnosticCode, stage, detail)
    }

    init {
        viewModelScope.launch {
            val config = repository.config()
            val loadedConversationId = repository.conversationId()
            _state.update {
                it.copy(
                    providerId = if (config.providerId == AiProviderPreset.CUSTOM.id && config.baseUrl.isNotBlank()) {
                        AiProviderPreset.fromBaseUrl(config.baseUrl).id
                    } else {
                        AiProviderPreset.fromId(config.providerId)?.id ?: AiProviderPreset.CUSTOM.id
                    },
                    baseUrl = config.baseUrl,
                    model = config.model,
                    modelCatalog = config.modelCatalog,
                    contextScope = config.contextScope,
                    foodCandidatesEnabled = config.foodCandidatesEnabled,
                    preferencesEnabled = config.preferencesEnabled,
                    userPreferences = config.preferences,
                    hasKey = config.hasKey,
                    consentFingerprint = config.consentFingerprint,
                )
            }
            startObservingConversation(loadedConversationId)
        }
        viewModelScope.launch {
            repository.insightFeedback.collect { rows ->
                _state.update { current ->
                    current.copy(
                        insightRatings = rows.mapNotNull { row ->
                            row.rating?.let { adviceFeedbackKey(row.messageId, row.slot) to it }
                        }.toMap(),
                    )
                }
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(avoidedFoodIds = repository.avoidedFoodIds()) }
        }
    }

    private fun startObservingConversation(id: String) {
        if (conversationId == id && messagesJob?.isActive == true) return
        conversationId = id
        messagesJob?.cancel()
        entryCache.clear()
        retryRequest = null
        _state.update {
            it.copy(
                messages = emptyList(),
                photoPreviews = emptyMap(),
                hasEarlierMessages = false,
                loadingEarlierMessages = false,
                pendingLocalAnalysis = null,
            )
        }
        messagesJob = viewModelScope.launch {
            var historyRequestChecked = false
            repository.messages(id).collect { entities ->
                if (entities.isEmpty()) {
                    historyRequestChecked = true
                    entryCache.clear()
                    _state.update {
                        it.copy(
                            messages = emptyList(),
                            photoPreviews = emptyMap(),
                            hasEarlierMessages = false,
                            loadingEarlierMessages = false,
                        )
                    }
                } else {
                    val recent = decodeEntries(entities)
                    val merged = mergeRecentConversationPage(_state.value.messages, recent)
                    val oldest = merged.first()
                    val hasEarlier = repository.hasMessagesBefore(id, oldest.createdAtMillis, oldest.id)
                    val historyRequest = if (!historyRequestChecked) {
                        historyRequestChecked = true
                        pendingLocalAnalysisFromHistory(merged)
                    } else {
                        null
                    }
                    _state.update {
                        it.copy(
                            messages = merged,
                            hasEarlierMessages = hasEarlier,
                            loadingEarlierMessages = false,
                            pendingLocalAnalysis = it.pendingLocalAnalysis ?: historyRequest,
                        )
                    }
                    restorePhotoPreviews(recent, id)
                }
            }
        }
    }

    private suspend fun restorePhotoPreviews(entries: List<AiChatEntry>, expectedConversationId: String) {
        val known = _state.value.photoPreviews
        val missing = entries.asSequence()
            .filter { it.role == "user" && it.id !in known }
            .map { it.id }
            .distinct()
            .toList()
        if (missing.isEmpty()) return
        val loaded = repository.photoPreviews(missing)
        if (loaded.isEmpty()) return
        val decoded = withContext(Dispatchers.Default) {
            loaded.mapNotNull { (messageId, bytes) ->
                decodeChatPhotoPreviewJpeg(bytes)?.let { messageId to it }
            }
        }
        if (conversationId != expectedConversationId) return
        _state.update { current ->
            if (conversationId != expectedConversationId) return@update current
            val visibleIds = current.messages.asSequence().map { it.id }.toHashSet()
            val additions = decoded.filter { (messageId, _) -> messageId in visibleIds && messageId !in current.photoPreviews }
            if (additions.isEmpty()) {
                current
            } else {
                current.copy(photoPreviews = current.photoPreviews + additions.toMap())
            }
        }
    }

    private fun decodeEntries(entities: List<AiMessageEntity>): List<AiChatEntry> = entities.map(::decodeEntry)

    private fun decodeEntry(entity: AiMessageEntity): AiChatEntry {
        val signature = listOf(
            entity.role,
            entity.text,
            entity.structuredJson.orEmpty(),
            entity.appliedAtMillis?.toString().orEmpty(),
            entity.appliedEntryIdsJson.orEmpty(),
        ).joinToString("|")
        val cached = entryCache[entity.id]
        if (cached?.signature == signature) return cached.entry
        val stored = entity.structuredJson?.let(AiEnvelopeParser::parseStored)
        val envelope = (stored as? AiStoredDecodeResult.Success)?.stored?.envelope ?: entity.structuredJson?.let { raw ->
            (AiEnvelopeParser.parse(raw) as? AiParseResult.Success)?.envelope
        }
        val entry = AiChatEntry(
            id = entity.id,
            role = entity.role,
            text = if (entity.role == "assistant") {
                if (envelope != null) {
                    assistantDisplayText(entity.text, envelope.text)
                } else {
                    AiSafeDisplayText.fromRaw(entity.text)
                }
            } else {
                entity.text
            },
            createdAtMillis = entity.createdAtMillis,
            rawContent = entity.structuredJson,
            envelope = envelope,
            evidence = (stored as? AiStoredDecodeResult.Success)?.stored?.evidence.orEmpty(),
            foodCandidates = (stored as? AiStoredDecodeResult.Success)?.stored?.foodCandidates,
            applied = entity.appliedAtMillis != null,
            menuAdded = repository.menuAddedFor(entity.appliedEntryIdsJson),
        )
        entryCache[entity.id] = CachedEntry(signature, entry)
        return entry
    }

    private suspend fun refreshEntry(id: String) {
        val refreshed = repository.messageById(id)?.let(::decodeEntry) ?: return
        _state.update { state ->
            state.copy(messages = state.messages.map { if (it.id == id) refreshed else it })
        }
    }

    fun updateInput(value: String) {
        retryRequest = null
        _state.update {
            it.copy(
                input = value,
                error = null,
                canRetry = false,
                validationFailed = false,
                pendingLocalAnalysis = null,
            )
        }
    }

    fun saveConfiguration(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        key: String? = null,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            if (persistConfiguration(providerId, baseUrl, model, contextScope, key)) onSaved()
        }
    }

    fun refreshModels(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        key: String? = null,
    ) {
        if (_state.value.loadingModels) return
        val prepared = prepareConfiguration(providerId, baseUrl, model, contextScope, key) ?: return
        _state.update { it.copy(loadingModels = true, error = null, modelTestMessage = null) }
        viewModelScope.launch {
            when (
                val result = repository.loadModels(
                    prepared.providerId,
                    prepared.baseUrl,
                    prepared.model,
                    prepared.key,
                )
            ) {
                is AiModelsResult.Success -> {
                    if (!commitConfiguration(prepared)) {
                        _state.update { it.copy(loadingModels = false) }
                        return@launch
                    }
                    val merged = AiModelCatalogRules.merge(result.models, _state.value.modelCatalog)
                    repository.saveModelCatalog(merged)
                    val selected = preferredModel(_state.value.model, merged.visible.map { it.id })
                    if (selected.isNotBlank() && selected != _state.value.model) {
                        persistConfiguration(prepared.providerId, prepared.baseUrl, selected, prepared.contextScope, null)
                    }
                    _state.update {
                        it.copy(
                            loadingModels = false,
                            modelCatalog = merged,
                            model = selected.ifBlank { it.model },
                            error = null,
                        )
                    }
                }
                is AiModelsResult.Failure -> {
                    log(
                        DiagnosticLogLevel.ERROR,
                        DiagnosticLogCode.AI_MODELS_LOAD_FAILED,
                        DiagnosticLogStage.MODEL_LIST,
                        result.kind.name,
                    )
                    _state.update { it.copy(loadingModels = false, error = aiErrorMessageFor(result.kind)) }
                }
            }
        }
    }

    fun testConnection(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        key: String? = null,
    ) {
        if (_state.value.testing) return
        val prepared = prepareConfiguration(providerId, baseUrl, model, contextScope, key) ?: return
        _state.update { it.copy(testing = true, error = null, modelTestMessage = null) }
        viewModelScope.launch {
            when (
                val result = repository.testConnection(
                    prepared.providerId,
                    prepared.baseUrl,
                    prepared.model,
                    prepared.key,
                )
            ) {
                is AiConnectionTestResult.Success -> _state.update {
                    it.copy(testing = false, modelTestMessage = "连接成功 · ${result.model}")
                }
                is AiConnectionTestResult.Failure -> {
                    log(
                        DiagnosticLogLevel.ERROR,
                        DiagnosticLogCode.AI_CONNECTION_TEST_FAILED,
                        DiagnosticLogStage.CONNECTION_TEST,
                        result.kind.name,
                    )
                    _state.update { it.copy(testing = false, error = aiErrorMessageFor(result.kind)) }
                }
            }
        }
    }

    private suspend fun persistConfiguration(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        key: String?,
    ): Boolean {
        val prepared = prepareConfiguration(providerId, baseUrl, model, contextScope, key) ?: return false
        return commitConfiguration(prepared)
    }

    private fun prepareConfiguration(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        key: String?,
    ): PreparedConfiguration? {
        val normalizedProvider = AiProviderPreset.fromId(providerId)?.id ?: AiProviderPreset.CUSTOM.id
        val normalizedBaseUrl = baseUrl.trim().trimEnd('/')
        val normalizedModel = model.trim()
        if (normalizedBaseUrl.isBlank() || !normalizedBaseUrl.startsWith("https://")) {
            _state.update { it.copy(error = "服务地址需要以 https:// 开头") }
            return null
        }
        val previous = _state.value
        val receiverChanged = normalizedProvider != previous.providerId ||
            normalizedBaseUrl != previous.baseUrl.trimEnd('/')
        val inputKey = key?.takeIf(String::isNotBlank)
        if (receiverChanged && inputKey == null) {
            val message = if (previous.hasKey) "更换服务商或服务地址后，请重新输入 API Key" else "请先输入 API Key"
            _state.update { it.copy(error = message) }
            return null
        }
        val fingerprint = "$normalizedProvider|$normalizedBaseUrl|$normalizedModel"
        return PreparedConfiguration(
            providerId = normalizedProvider,
            baseUrl = normalizedBaseUrl,
            model = normalizedModel,
            contextScope = contextScope,
            key = inputKey,
            fingerprint = fingerprint,
            receiverChanged = receiverChanged,
        )
    }

    private suspend fun commitConfiguration(prepared: PreparedConfiguration): Boolean {
        if (prepared.key != null) {
            try {
                repository.saveKey(prepared.key)
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_KEY_SAVE_FAILED,
                    DiagnosticLogStage.KEY_SAVE,
                    error = error,
                )
                _state.update { state -> state.copy(error = "API Key 保存失败，请重试") }
                return false
            }
        }
        repository.saveConfiguration(
            providerId = prepared.providerId,
            baseUrl = prepared.baseUrl,
            model = prepared.model,
            contextScope = prepared.contextScope,
            consentFingerprint = prepared.fingerprint,
        )
        val newConversationId = repository.conversationId()
        retryRequest = null
        _state.update {
            it.copy(
                providerId = prepared.providerId,
                baseUrl = prepared.baseUrl,
                model = prepared.model,
                contextScope = prepared.contextScope,
                hasKey = repository.hasKey(),
                consentFingerprint = prepared.fingerprint,
                modelCatalog = if (prepared.receiverChanged) AiModelCatalog() else it.modelCatalog,
                error = null,
                canRetry = false,
                modelTestMessage = null,
            )
        }
        if (newConversationId != conversationId) startObservingConversation(newConversationId)
        return true
    }

    fun saveFoodCandidatesEnabled(enabled: Boolean) {
        val previous = _state.value.foodCandidatesEnabled
        viewModelScope.launch {
            try {
                repository.saveFoodCandidatesEnabled(enabled)
                _state.update { it.copy(foodCandidatesEnabled = enabled, settingsError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        foodCandidatesEnabled = previous,
                        settingsError = "设置没有保存成功，请重试",
                    )
                }
            }
        }
    }

    fun saveContextScope(value: String) {
        val scope = AiContextScope.entries.firstOrNull { it.name == value }?.name ?: AiContextScope.DETAILED.name
        viewModelScope.launch {
            try {
                repository.saveContextScope(scope)
                _state.update { it.copy(contextScope = scope, settingsError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(settingsError = "设置没有保存成功，请重试") }
            }
        }
    }

    fun savePreferences(preferences: AiUserPreferences, enabled: Boolean, onSaved: () -> Unit = {}) {
        val normalized = preferences.normalized()
        viewModelScope.launch {
            try {
                repository.savePreferences(normalized, enabled)
                _state.update {
                    it.copy(
                        userPreferences = normalized,
                        preferencesEnabled = enabled,
                        settingsError = null,
                    )
                }
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(settingsError = "偏好没有保存成功，请重试") }
            }
        }
    }

    fun rateInsight(messageId: String, slot: AiInsightSlot, rating: String) {
        viewModelScope.launch { repository.rateInsight(messageId, slot, rating) }
    }

    fun avoidInsightFood(entry: AiChatEntry, candidateId: String) {
        val foodId = entry.foodCandidates?.foodIdsByCandidateId?.get(candidateId) ?: run {
            _state.update { it.copy(error = "这份食物候选已失效，请重新询问") }
            return
        }
        if (foodId in _state.value.avoidedFoodIds) return
        _state.update {
            it.copy(
                avoidedFoodIds = it.avoidedFoodIds + foodId,
                error = null,
                lastActionMessage = null,
            )
        }
        viewModelScope.launch {
            try {
                repository.avoidFood(foodId, entry.id)
                _state.update {
                    it.copy(lastActionMessage = "以后不会再推荐这个食物，可在设置里重置偏好")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_FOOD_AVOIDANCE_FAILED,
                    DiagnosticLogStage.FOOD_AVOIDANCE,
                    error = error,
                )
                _state.update {
                    it.copy(
                        avoidedFoodIds = it.avoidedFoodIds - foodId,
                        error = "避让没有保存成功，请重试",
                    )
                }
            }
        }
    }

    fun clearAdvicePreferences() {
        _state.update { it.copy(avoidedFoodIds = emptySet()) }
        viewModelScope.launch { repository.clearFoodAvoidance() }
    }

    fun clearChat() {
        sendJob?.cancel()
        photoJob?.cancel()
        retryRequest = null
        entryCache.clear()
        _state.update {
            it.copy(
                messages = emptyList(),
                photoPreviews = emptyMap(),
                hasEarlierMessages = false,
                loadingEarlierMessages = false,
                sending = false,
                streamingReply = "",
                streamingCreatedAtMillis = null,
                insightLoading = false,
                error = null,
                canRetry = false,
                validationFailed = false,
                insightRatings = emptyMap(),
                lastActionMessage = null,
                pendingLocalAnalysis = null,
            )
        }
        viewModelScope.launch { repository.clearMessages() }
    }

    fun deleteMessage(entry: AiChatEntry) {
        val state = _state.value
        if (state.applyingDraftId == entry.id || state.undoingDraftId == entry.id) {
            _state.update { it.copy(lastActionMessage = "正在处理这条记录，请稍后再删除") }
            return
        }
        entryCache.remove(entry.id)
        viewModelScope.launch {
            try {
                if (!repository.deleteMessage(entry.id)) {
                    _state.update { it.copy(error = "这条聊天记录已不存在") }
                    return@launch
                }
                if (retryRequest?.userMessageId == entry.id) retryRequest = null
                _state.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.id == entry.id },
                        photoPreviews = current.photoPreviews - entry.id,
                        pendingLocalAnalysis = current.pendingLocalAnalysis?.takeUnless {
                            it.userMessageId == entry.id || it.clarificationMessageId == entry.id
                        },
                        lastActionMessage = if (entry.applied) {
                            "已删除聊天消息；健康记录未删除"
                        } else {
                            "已删除聊天记录"
                        },
                        error = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_CHAT_MESSAGE_DELETE_FAILED,
                    DiagnosticLogStage.CHAT_HISTORY,
                    error = error,
                )
                _state.update { it.copy(error = "删除聊天记录失败，请重试") }
            }
        }
    }

    fun resetAfterLocalDataCleared() {
        sendJob?.cancel()
        photoJob?.cancel()
        retryRequest = null
        entryCache.clear()
        _state.value = AiUiState()
    }

    fun loadEarlierMessages() {
        val state = _state.value
        if (state.loadingEarlierMessages || !state.hasEarlierMessages) return
        val cursor = state.messages.firstOrNull() ?: return
        val requestedConversationId = conversationId
        _state.update { it.copy(loadingEarlierMessages = true) }
        viewModelScope.launch {
            try {
                val older = decodeEntries(
                    repository.messagesBefore(requestedConversationId, cursor.createdAtMillis, cursor.id),
                )
                val merged = mergeEarlierConversationPage(_state.value.messages, older)
                val oldest = merged.firstOrNull()
                val hasEarlier = oldest != null &&
                    repository.hasMessagesBefore(requestedConversationId, oldest.createdAtMillis, oldest.id)
                if (conversationId != requestedConversationId) return@launch
                _state.update {
                    it.copy(
                        messages = merged,
                        hasEarlierMessages = hasEarlier,
                        loadingEarlierMessages = false,
                    )
                }
                restorePhotoPreviews(older, requestedConversationId)
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_CHAT_HISTORY_LOAD_FAILED,
                    DiagnosticLogStage.CHAT_HISTORY,
                    error = error,
                )
                if (conversationId != requestedConversationId) return@launch
                _state.update {
                    it.copy(
                        loadingEarlierMessages = false,
                        error = "更早的聊天记录加载失败，请重试",
                    )
                }
            }
        }
    }

    fun loadChatModels() {
        val state = _state.value
        refreshModels(state.providerId, state.baseUrl, state.model, state.contextScope)
    }

    fun selectChatModel(model: String) {
        if (model.isBlank()) return
        val state = _state.value
        viewModelScope.launch {
            persistConfiguration(state.providerId, state.baseUrl, model, state.contextScope, null)
        }
    }

    fun renameModel(modelId: String, displayName: String) {
        val updated = AiModelCatalogRules.rename(_state.value.modelCatalog, modelId, displayName)
        _state.update { it.copy(modelCatalog = updated) }
        viewModelScope.launch { repository.saveModelCatalog(updated) }
    }

    fun setModelVisible(modelId: String, visible: Boolean) {
        val state = _state.value
        val updated = AiModelCatalogRules.setVisible(state.modelCatalog, modelId, visible)
        if (updated == state.modelCatalog) return
        val selected = if (!visible && state.model == modelId) updated.visible.firstOrNull()?.id.orEmpty() else state.model
        _state.update { it.copy(modelCatalog = updated, model = selected) }
        viewModelScope.launch {
            repository.saveModelCatalog(updated)
            if (selected != state.model) {
                persistConfiguration(state.providerId, state.baseUrl, selected, state.contextScope, null)
            }
        }
    }

    fun cancelStreaming() {
        sendJob?.cancel()
        photoJob?.cancel()
    }

    /**
     * 聊天内的拍照入口：只把当前照片、识别提示和所选模型发给服务商，
     * 成功后将结果按 v4 存储信封落库；不创建饮食记录，也不读取聊天历史。
     */
    fun recognizePhoto(
        kind: PhotoKind,
        mimeType: String,
        base64: String,
        userText: String = "",
        preview: ImageBitmap? = null,
        onFinished: (String?) -> Unit,
    ) {
        val state = _state.value
        if (state.sending) {
            onFinished("正在处理上一条消息，请稍候再试")
            return
        }
        if (!state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
            onFinished("请先完成 AI 服务配置")
            return
        }
        _state.update {
            it.copy(sending = true, streamingReply = "", error = null, canRetry = false, lastActionMessage = null)
        }
        photoJob = viewModelScope.launch {
            var outcome: String? = null
            var userMessageId: String? = null
            var keepUserMessage = false
            var previewStorageFailed = false
            val requestConversationId = conversationId
            try {
                val cleanText = userText.trim()
                val userMessage = repository.appendMessage(
                    requestConversationId,
                    "user",
                    photoUserText(kind, cleanText),
                )
                userMessageId = userMessage.id
                if (preview != null && conversationId == requestConversationId) {
                    _state.update { current ->
                        current.copy(photoPreviews = current.photoPreviews + (userMessage.id to preview))
                    }
                }
                if (preview != null) {
                    val jpeg = withContext(Dispatchers.Default) { encodeChatPhotoPreviewJpeg(preview) }
                    if (jpeg == null || !repository.savePhotoPreview(userMessage.id, jpeg)) {
                        previewStorageFailed = true
                    }
                }
                when (val result = repository.recognizePhoto(kind, mimeType, base64, cleanText)) {
                    is AiPhotoResult.Recognized -> {
                        val payload = result.payload
                        val reply = photoReplyText(payload)
                        val envelope = AiEnvelope(
                            kind = AiResponseKind.PHOTO_NUTRITION,
                            text = reply,
                            photo = payload,
                        )
                        repository.appendMessage(
                            conversationId = requestConversationId,
                            role = "assistant",
                            text = reply,
                            structuredJson = AiStoredEnvelopeCodec.encodePhoto(envelope),
                        )
                        keepUserMessage = true
                    }
                    is AiPhotoResult.Failed -> outcome = photoFailureText(result)
                }
            } catch (cancelled: CancellationException) {
                outcome = "已停止识别"
                throw cancelled
            } catch (_: Exception) {
                outcome = "这次识别没有完成，请稍后重试"
            } finally {
                if (!keepUserMessage && userMessageId != null) {
                    withContext(NonCancellable) {
                        repository.deleteMessage(userMessageId)
                        _state.update { current ->
                            current.copy(photoPreviews = current.photoPreviews - userMessageId)
                        }
                    }
                }
                _state.update { it.copy(sending = false, streamingReply = "") }
                onFinished(
                    if (keepUserMessage && previewStorageFailed) {
                        if (outcome == null) {
                            "照片已发送，但预览没能保存到聊天记录；重启后可能看不到这张图"
                        } else {
                            "$outcome；照片预览没能保存，重启后可能看不到这张图"
                        }
                    } else {
                        outcome
                    },
                )
            }
        }
    }

    fun dismissBanner() {
        retryRequest = null
        _state.update { it.copy(error = null, canRetry = false, lastActionMessage = null) }
    }

    fun consumeLastActionMessage() = _state.update { it.copy(lastActionMessage = null) }

    fun send(
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput? = null,
    ) {
        val state = _state.value
        val text = state.input.trim()
        if (text.isBlank() || state.sending) return
        if (!state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
            _state.update { it.copy(error = "请先完成 AI 服务配置", canRetry = false) }
            return
        }
        val requestConversationId = conversationId
        beginSend(
            text = text,
            contextInput = contextInput,
            insightInput = insightInput,
            history = aiRequestHistory(state.messages),
            existingUserMessageId = null,
            requestedTask = null,
            conversationId = requestConversationId,
            clearInput = true,
        )
    }

    fun sendInsightTask(
        task: AiInsightTask,
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput,
        promptText: String? = null,
    ) {
        val state = _state.value
        if (state.sending) return
        if (!state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
            _state.update { it.copy(error = "请先完成 AI 服务配置", canRetry = false) }
            return
        }
        beginSend(
            text = promptText?.trim()?.takeIf(String::isNotBlank) ?: insightTaskPrompt(task),
            contextInput = contextInput,
            insightInput = insightInput,
            history = aiRequestHistory(state.messages),
            existingUserMessageId = null,
            requestedTask = task,
            conversationId = conversationId,
            clearInput = true,
        )
    }

    fun confirmPendingLocalAnalysis(
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput,
    ) {
        val state = _state.value
        val pending = state.pendingLocalAnalysis ?: return
        val history = aiRequestHistory(
            state.messages,
            excludedIds = setOf(pending.userMessageId, pending.clarificationMessageId),
        )
        beginSend(
            text = pending.prompt,
            contextInput = contextInput,
            insightInput = insightInput,
            history = history,
            existingUserMessageId = pending.userMessageId,
            requestedTask = pending.task,
            conversationId = conversationId,
            clearInput = false,
        )
    }

    fun dismissPendingLocalAnalysis() {
        _state.update { it.copy(pendingLocalAnalysis = null) }
    }

    fun retryLastSend(
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput? = null,
    ) {
        val request = retryRequest ?: return
        val state = _state.value
        if (state.sending) return
        if (!state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
            retryRequest = null
            _state.update { it.copy(error = "请先完成 AI 服务配置", canRetry = false) }
            return
        }
        val requestConversationId = conversationId
        beginSend(
            text = request.text,
            contextInput = contextInput,
            insightInput = insightInput,
            history = aiRequestHistory(state.messages, excludedIds = setOf(request.userMessageId)),
            existingUserMessageId = request.userMessageId,
            requestedTask = request.requestedTask,
            conversationId = requestConversationId,
            clearInput = true,
        )
    }

    fun sendNutritionRetry(
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput? = null,
    ) {
        if (_state.value.sending) return
        updateInput("请重新估算刚才食物的完整营养值，必须包含 kcal、proteinG、fatG、carbsG 四项，不能省略。")
        send(contextInput, insightInput)
    }

    private fun beginSend(
        text: String,
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput?,
        history: List<AiChatMessage>,
        existingUserMessageId: String?,
        requestedTask: AiInsightTask?,
        conversationId: String,
        clearInput: Boolean,
    ) {
        retryRequest = null
        _state.update {
            it.copy(
                input = if (clearInput) "" else it.input,
                sending = true,
                streamingReply = "",
                streamingCreatedAtMillis = System.currentTimeMillis(),
                insightLoading = false,
                error = null,
                canRetry = false,
                lastActionMessage = null,
                pendingLocalAnalysis = null,
            )
        }
        sendJob = launchStreaming(
            text = text,
            contextInput = contextInput,
            insightInput = insightInput,
            history = history,
            existingUserMessageId = existingUserMessageId,
            requestedTask = requestedTask,
            conversationId = conversationId,
        )
    }

    private fun launchStreaming(
        text: String,
        contextInput: AiHealthContextInput,
        insightInput: AiInsightContextInput?,
        history: List<AiChatMessage>,
        existingUserMessageId: String?,
        requestedTask: AiInsightTask?,
        conversationId: String,
    ): Job = viewModelScope.launch {
        var userMessageId = existingUserMessageId
        var pendingLocalAnalysis: PendingLocalAnalysisRequest? = null
        var effectiveTask: AiInsightTask? = null
        try {
            if (userMessageId == null) userMessageId = repository.appendMessage(conversationId, "user", text).id
            val scope = if (_state.value.contextScope == AiContextScope.DETAILED.name) {
                AiContextScope.DETAILED
            } else {
                AiContextScope.STANDARD
            }
            val requestPlan = AiRequestPlanner.plan(text, requestedTask)
            effectiveTask = requestedTask ?: requestPlan.guidanceTask
            val askedMeal = MealSuggestionRules.questionMeal(text)
            val requestedMeal = if (effectiveTask == AiInsightTask.NEXT_MEAL) {
                askedMeal ?: MealSuggestionRules.mealForHour(LocalTime.now().hour)
            } else {
                null
            }
            val guidance = effectiveTask?.let { task ->
                AiInsightContextBuilder.build(
                    insightInput ?: AiInsightContextInput(),
                    task,
                    LocalDate.now(),
                )
            }
            val snapshot = if (requestPlan.includeHealthSummary) {
                AiContextBuilder.build(
                    contextInput,
                    if (scope == AiContextScope.DETAILED) AiContextScope.DETAILED else AiContextScope.STANDARD,
                )
            } else {
                AiContextSnapshot("", emptyList())
            }
            val candidates = if (
                _state.value.foodCandidatesEnabled &&
                effectiveTask == AiInsightTask.NEXT_MEAL
            ) {
                insightInput?.foodCandidatesByMeal?.get(requestedMeal) ?: insightInput?.foodCandidates
            } else {
                null
            }
            val effectivePreferences = _state.value.let { current ->
                current.userPreferences.takeIf { current.preferencesEnabled && it.hasAnyContent }
            }
            val messages = AiPromptComposer.compose(
                AiRequestContext(snapshot, guidance, effectiveTask, candidates, askedMeal, effectivePreferences),
                history,
                text,
            )
            _state.update { it.copy(insightLoading = false) }
            val extractor = AiStreamingTextExtractor()
            var completedContent: String? = null
            var failure: AiProvider.ErrorKind? = null
            repository.stream(messages).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        val visibleDelta = extractor.accept(event.text)
                        if (visibleDelta.isNotEmpty()) {
                            _state.update { it.copy(streamingReply = it.streamingReply + visibleDelta) }
                        }
                    }
                    is AiStreamEvent.Completed -> completedContent = event.content
                    is AiStreamEvent.Failure -> failure = event.kind
                }
            }
            failure?.let { kind ->
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_PROVIDER_FAILED,
                    DiagnosticLogStage.PROVIDER_STREAM,
                    kind.name,
                )
            }
            val content = completedContent
            if (content != null) {
                val parsed = AiReplyParser.parse(content, effectiveTask)
                val reply = (parsed as? AiReplyParseResult.Success)?.reply
                val parts = reply?.let(::aiReplyParts).orEmpty()
                val assistantNow = System.currentTimeMillis() + 1
                val firstAssistantId = if (parts.isEmpty()) {
                    repository.appendMessage(
                        conversationId = conversationId,
                        role = "assistant",
                        text = "这次回答没能完整显示，请再问我一次。",
                        structuredJson = null,
                        nowMillis = assistantNow,
                    ).id
                } else {
                    var firstId: String? = null
                    parts.forEachIndexed { index, part ->
                        val replyCandidates = candidates?.takeIf {
                            index == 0 && it.publicCandidates.isNotEmpty() && part.envelope?.kind != AiResponseKind.INSIGHT
                        }
                        val structuredJson = when {
                            replyCandidates != null && part.envelope == null && part.text.isNotBlank() ->
                                AiStoredEnvelopeCodec.encodeWithCandidates(
                                    AiEnvelope(AiResponseKind.ANSWER, part.text),
                                    replyCandidates,
                                )
                            replyCandidates != null && part.envelope != null &&
                                part.envelope.kind != AiResponseKind.INSIGHT ->
                                AiStoredEnvelopeCodec.encodeWithCandidates(part.envelope, replyCandidates)
                            else -> part.envelope?.let { envelope ->
                                when (envelope.kind) {
                                    AiResponseKind.RECORD_DRAFTS -> AiEnvelopeEncoder.encodeRecordDrafts(envelope)
                                    AiResponseKind.DISH_ESTIMATE -> AiEnvelopeEncoder.encodeDishEstimate(envelope)
                                    else -> null
                                }
                            }
                        }
                        val saved = repository.appendMessage(
                            conversationId = conversationId,
                            role = "assistant",
                            text = part.text,
                            structuredJson = structuredJson,
                            nowMillis = assistantNow + index,
                        )
                        if (firstId == null) firstId = saved.id
                    }
                    firstId
                }
                if (effectiveTask == null && firstAssistantId != null) {
                    val localTask = reply?.localDataTask
                    pendingLocalAnalysis = if (localTask != null) {
                        PendingLocalAnalysisRequest(
                            prompt = text,
                            task = localTask,
                            userMessageId = userMessageId,
                            clarificationMessageId = firstAssistantId,
                        )
                    } else {
                        localAnalysisRequestFromText(
                            displayedReply = parts.joinToString("\n") { it.text },
                            prompt = text,
                            userMessageId = userMessageId,
                            clarificationMessageId = firstAssistantId,
                        )
                    }
                }
                val validationFailed = parts.isEmpty()
                retryRequest = null
                _state.update {
                    it.copy(
                        sending = false,
                        streamingReply = "",
                        streamingCreatedAtMillis = null,
                        insightLoading = false,
                        error = null,
                        canRetry = false,
                        validationFailed = validationFailed,
                        pendingLocalAnalysis = pendingLocalAnalysis,
                    )
                }
            } else {
                val partial = _state.value.streamingReply
                val kind = failure ?: AiProvider.ErrorKind.UNKNOWN
                val messageId = userMessageId
                retryRequest = if (aiErrorCanRetry(kind)) RetryRequest(text, messageId, effectiveTask) else null
                val canRetry = retryRequest != null
                _state.update {
                    it.copy(
                        sending = false,
                        streamingReply = "",
                        streamingCreatedAtMillis = null,
                        insightLoading = false,
                        input = if (partial.isBlank()) text else "",
                        error = aiErrorMessageFor(kind),
                        canRetry = canRetry,
                    )
                }
            }
        } catch (e: CancellationException) {
            retryRequest = null
            _state.update {
                it.copy(
                    sending = false,
                    streamingReply = "",
                    streamingCreatedAtMillis = null,
                    insightLoading = false,
                    lastActionMessage = "已停止生成",
                    error = null,
                    canRetry = false,
                )
            }
            throw e
        } catch (error: Exception) {
            log(
                DiagnosticLogLevel.ERROR,
                DiagnosticLogCode.AI_PROVIDER_FAILED,
                DiagnosticLogStage.PROVIDER_STREAM,
                error = error,
            )
            val messageId = userMessageId
            val canRetry = messageId != null
            retryRequest = messageId?.let { RetryRequest(text, it, effectiveTask) }
            _state.update {
                it.copy(
                    sending = false,
                    streamingReply = "",
                    streamingCreatedAtMillis = null,
                    insightLoading = false,
                    input = text,
                    error = aiErrorMessageFor(AiProvider.ErrorKind.UNKNOWN),
                    canRetry = canRetry,
                )
            }
        } finally {
            sendJob = null
        }
    }

    fun confirmDraft(entry: AiChatEntry, today: LocalDate, edited: AiEnvelope? = null) {
        val envelope = edited ?: entry.envelope ?: return
        if (envelope.kind != AiResponseKind.RECORD_DRAFTS) return
        if (hasActiveMutation(_state.value)) return
        _state.update { it.copy(applyingDraftId = entry.id, error = null) }
        viewModelScope.launch {
            try {
                when (val result = repository.applyDraft(entry.id, envelope, today)) {
                    is AiApplyResult.Applied -> {
                        refreshEntry(entry.id)
                        _state.update { it.copy(lastActionMessage = "已记录 ${result.entryIds.size} 条", error = null) }
                    }
                    AiApplyResult.AlreadyApplied -> _state.update { it.copy(error = "这份草稿已经记录过") }
                    is AiApplyResult.Rejected -> {
                        log(
                            DiagnosticLogLevel.WARN,
                            DiagnosticLogCode.AI_RECORD_APPLY_FAILED,
                            DiagnosticLogStage.RECORD_APPLY,
                            result.message,
                        )
                        _state.update { it.copy(error = result.message) }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_RECORD_APPLY_FAILED,
                    DiagnosticLogStage.RECORD_APPLY,
                    error = error,
                )
                _state.update { it.copy(error = "记录失败，请重试") }
            } finally {
                _state.update { it.copy(applyingDraftId = null) }
            }
        }
    }

    fun undoDraft(entry: AiChatEntry) {
        if (hasActiveMutation(_state.value)) return
        _state.update { it.copy(undoingDraftId = entry.id, error = null) }
        viewModelScope.launch {
            try {
                val error = repository.undoDraft(entry.id)
                if (error != null) {
                    log(
                        DiagnosticLogLevel.WARN,
                        DiagnosticLogCode.AI_RECORD_UNDO_FAILED,
                        DiagnosticLogStage.RECORD_UNDO,
                        error,
                    )
                }
                if (error == null) refreshEntry(entry.id)
                _state.update { it.copy(lastActionMessage = if (error == null) "已撤销本次 AI 记录" else null, error = error) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_RECORD_UNDO_FAILED,
                    DiagnosticLogStage.RECORD_UNDO,
                    error = error,
                )
                _state.update { it.copy(error = "撤销失败，请重试") }
            } finally {
                _state.update { it.copy(undoingDraftId = null) }
            }
        }
    }

    fun saveRecordedFoodsToMenu(entryId: String, envelope: AiEnvelope) {
        if (hasActiveMutation(_state.value)) return
        _state.update { it.copy(savingMenuFor = entryId, error = null, lastActionMessage = null) }
        viewModelScope.launch {
            try {
                when (val result = repository.saveRecordedFoodsToMenu(entryId, envelope)) {
                    is AiMenuSaveResult.Added -> {
                        refreshEntry(entryId)
                        _state.update {
                            it.copy(
                                lastActionMessage = when {
                                    result.alreadyAdded -> "已在你的菜品里"
                                    result.added > 0 && result.existing > 0 -> "已加入 ${result.added} 个，另有 ${result.existing} 个已在菜单"
                                    result.added > 0 -> "已加入 ${result.added} 个到我的菜品"
                                    else -> "已在你的菜品里"
                                },
                                error = null,
                            )
                        }
                    }
                    is AiMenuSaveResult.Rejected -> {
                        log(
                            DiagnosticLogLevel.WARN,
                            DiagnosticLogCode.AI_MENU_SAVE_FAILED,
                            DiagnosticLogStage.MENU_SAVE,
                            result.message,
                        )
                        _state.update { it.copy(error = result.message) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_MENU_SAVE_FAILED,
                    DiagnosticLogStage.MENU_SAVE,
                    error = error,
                )
                _state.update { it.copy(error = "保存失败，请重试") }
            } finally {
                _state.update { it.copy(savingMenuFor = null) }
            }
        }
    }

    fun prepareInlineDraft(entry: AiChatEntry, candidateId: String, today: LocalDate) {
        if (_state.value.preparingDraftFor != null) return
        val bundle = entry.foodCandidates
        if (bundle == null || bundle.publicCandidates.none { it.candidateId == candidateId }) {
            _state.update { it.copy(error = "这份食物候选已失效，请重新询问") }
            return
        }
        _state.update { it.copy(preparingDraftFor = entry.id, error = null, lastActionMessage = null) }
        viewModelScope.launch {
            try {
                val question = _state.value.messages.let { messages ->
                    val index = messages.indexOfFirst { it.id == entry.id }
                    if (index > 0) messages.take(index) else emptyList()
                }.lastOrNull { it.role == "user" }?.text
                val meal = question?.let(MealSuggestionRules::questionMeal)
                    ?: MealSuggestionRules.mealForHour(LocalTime.now().hour)
                val draft = AiInlineMealDraftFactory.create(
                    bundle,
                    candidateId,
                    today,
                    meal,
                )
                val error = repository.appendInlineMealDraft(entry.id, draft)
                if (error != null) {
                    log(
                        DiagnosticLogLevel.WARN,
                        DiagnosticLogCode.AI_DRAFT_PREPARE_FAILED,
                        DiagnosticLogStage.DRAFT_PREPARE,
                        error,
                    )
                }
                _state.update {
                    it.copy(
                        error = error,
                        lastActionMessage = if (error == null) "草稿已准备好，确认后才会写入" else null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_DRAFT_PREPARE_FAILED,
                    DiagnosticLogStage.DRAFT_PREPARE,
                    error = error,
                )
                _state.update { it.copy(error = "草稿准备失败，请重试", lastActionMessage = null) }
            } finally {
                _state.update { it.copy(preparingDraftFor = null) }
            }
        }
    }

    fun preparePhotoDraft(entry: AiChatEntry, today: LocalDate) {
        if (_state.value.preparingDraftFor != null) return
        val payload = entry.envelope?.photo
        if (payload == null) {
            _state.update { it.copy(error = "这份照片识别结果已失效，请重新拍照识别") }
            return
        }
        _state.update { it.copy(preparingDraftFor = entry.id, error = null, lastActionMessage = null) }
        viewModelScope.launch {
            try {
                val question = _state.value.messages.let { messages ->
                    val index = messages.indexOfFirst { it.id == entry.id }
                    if (index > 0) messages.take(index) else emptyList()
                }.lastOrNull { it.role == "user" }?.text
                val meal = question?.let(MealSuggestionRules::questionMeal)
                    ?: MealSuggestionRules.mealForHour(LocalTime.now().hour)
                val draft = AiPhotoMealDraftFactory.draftFrom(payload, today, meal)
                val error = repository.appendPhotoMealDraft(entry.id, draft)
                if (error != null) {
                    log(
                        DiagnosticLogLevel.WARN,
                        DiagnosticLogCode.AI_DRAFT_PREPARE_FAILED,
                        DiagnosticLogStage.DRAFT_PREPARE,
                        error,
                    )
                }
                _state.update {
                    it.copy(
                        error = error,
                        lastActionMessage = if (error == null) "照片识别草稿已准备好，确认后才会写入" else null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_DRAFT_PREPARE_FAILED,
                    DiagnosticLogStage.DRAFT_PREPARE,
                    error = error,
                )
                _state.update { it.copy(error = "草稿准备失败，请重试", lastActionMessage = null) }
            } finally {
                _state.update { it.copy(preparingDraftFor = null) }
            }
        }
    }

    fun saveDish(resolution: DishResolution, onSaved: () -> Unit = {}) {
        if (hasActiveMutation(_state.value)) return
        _state.update { it.copy(savingDish = true, error = null, lastActionMessage = null) }
        viewModelScope.launch {
            try {
                val error = repository.saveCustomDish(resolution)
                if (error == null) {
                    _state.update { it.copy(lastActionMessage = "已保存为我的菜品", error = null) }
                    onSaved()
                } else {
                    log(
                        DiagnosticLogLevel.WARN,
                        DiagnosticLogCode.AI_DISH_SAVE_FAILED,
                        DiagnosticLogStage.DISH_SAVE,
                        error,
                    )
                    _state.update { it.copy(error = error) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogCode.AI_DISH_SAVE_FAILED,
                    DiagnosticLogStage.DISH_SAVE,
                    error = error,
                )
                _state.update { it.copy(error = "保存失败，请重试") }
            } finally {
                _state.update { it.copy(savingDish = false) }
            }
        }
    }

    private fun hasActiveMutation(state: AiUiState): Boolean =
        state.applyingDraftId != null || state.undoingDraftId != null ||
            state.savingDish || state.savingMenuFor != null || state.preparingDraftFor != null

    fun resolveDish(entry: AiChatEntry, foods: List<LocalFoodSnapshot>, existing: LocalFoodSnapshot? = null): DishResolution? {
        val dish = entry.envelope?.dish ?: return null
        return (DishNutritionResolver.resolve(dish, foods, existing) as? DishResolutionResult.Success)?.resolution
    }

    private fun insightTaskPrompt(task: AiInsightTask): String = when (task) {
        AiInsightTask.PERIOD_SUMMARY -> "总结这阶段"
        AiInsightTask.WEIGHT_TREND -> "看看体重趋势"
        AiInsightTask.STAGE_REVIEW_SUMMARY -> "总结阶段回顾"
        AiInsightTask.NEXT_MEAL -> "${MealSuggestionRules.mealForHour(LocalTime.now().hour).label}吃什么"
        AiInsightTask.NEXT_STEP -> "接下来怎么调"
        AiInsightTask.GENERAL_ADVICE -> "请结合我的本机记录给出建议"
    }

    class Factory(
        private val repository: AiRepository,
        private val diagnostics: DiagnosticLogStore,
    ) : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AiAssistantViewModel(repository, diagnostics) as T
    }
}

internal fun preferredModel(current: String, models: List<String>): String =
    current.trim().takeIf { it in models } ?: models.firstOrNull().orEmpty()

internal fun foodCandidateBundleFor(
    task: AiInsightTask,
    enabled: Boolean,
    rankedSources: List<AiFoodCandidateSource>,
    avoidedFoodIds: Set<String>,
    preferences: AiUserPreferences? = null,
): AiFoodCandidateBundle? =
    AiFoodCandidateSelector.selectForTask(task, enabled, rankedSources, avoidedFoodIds, preferences)

internal fun adviceFeedbackKey(messageId: String, slot: String): String = "$messageId|$slot"

private fun photoUserText(kind: PhotoKind, note: String): String {
    val head = if (kind == PhotoKind.NUTRITION_LABEL) "拍了一张配料表" else "拍了一张食物照片"
    return if (note.isBlank()) head else "$head\n$note"
}

private fun photoReplyText(payload: PhotoNutritionPayload): String {
    val isLabel = payload.reading?.kind == PhotoKind.NUTRITION_LABEL || payload.kind == PhotoKind.NUTRITION_LABEL
    return when (payload.status) {
        PhotoStatus.NEEDS_RETAKE -> "这张图没法可靠识别，换一张更清楚的照片试试。"
        PhotoStatus.NEEDS_CLARIFICATION -> "有些信息没看清，先列出能确认的部分。"
        PhotoStatus.NEEDS_REVIEW -> "已按图片尽力识别，请核对下方标出的项目。"
        PhotoStatus.ANALYZED ->
            if (isLabel) "已读取这张配料表，数值来自标签。" else "已估算这一份。这是区间参考，不是精确值。"
    }
}

private fun photoFailureText(result: AiPhotoResult.Failed): String {
    val errorKind = result.errorKind
    if (errorKind != null) {
        return when (errorKind) {
            AiProvider.ErrorKind.BAD_REQUEST -> "当前模型可能不支持图片输入，请切换到支持视觉的模型后重试。"
            AiProvider.ErrorKind.MODEL_UNAVAILABLE,
            AiProvider.ErrorKind.NOT_FOUND,
            -> "当前模型不可用，请切换模型后重试。"
            AiProvider.ErrorKind.AUTH -> "API Key 未被服务商接受，请更新 Key 后重试。"
            AiProvider.ErrorKind.CONFIG -> "服务配置不完整，请检查 AI 服务设置后重试。"
            AiProvider.ErrorKind.NETWORK -> "无法连接 AI 服务，请检查网络后重试。"
            AiProvider.ErrorKind.RATE_LIMIT -> "服务商暂时限流，请稍后再试。"
            else -> aiErrorMessageFor(errorKind)
        }
    }
    return when (result.failure) {
        PhotoFailure.WRONG_KIND -> "这张照片和所选类型对不上，请重新选择“拍配料表”或“拍实物”。"
        PhotoFailure.NOT_JSON,
        PhotoFailure.INVALID_JSON,
        -> "模型没有按约定格式返回识别结果，可以重试或换一个支持图片的模型。"
        PhotoFailure.MISSING_FIELDS -> "模型返回的识别信息不完整，可以重试或换一张更清楚的图片。"
        null -> "这次没有拿到识别结果，请稍后重试。"
    }
}

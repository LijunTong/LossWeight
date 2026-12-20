package com.joont.loseweight.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joont.loseweight.data.ai.AiApplyResult
import com.joont.loseweight.data.ai.AiMenuSaveResult
import com.joont.loseweight.data.ai.AiRepository
import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiContextBuilder
import com.joont.loseweight.domain.ai.AiContextSnapshot
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiEnvelopeParser
import com.joont.loseweight.domain.ai.AiHealthContextInput
import com.joont.loseweight.domain.ai.AiModelCatalog
import com.joont.loseweight.domain.ai.AiModelCatalogRules
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiParseResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderPreset
import com.joont.loseweight.domain.ai.AiResponseKind
import com.joont.loseweight.domain.ai.AiScopeGuard
import com.joont.loseweight.domain.ai.AiSafeDisplayText
import com.joont.loseweight.domain.ai.AiStreamEvent
import com.joont.loseweight.domain.ai.AiStreamingTextExtractor
import com.joont.loseweight.domain.ai.DishResolution
import com.joont.loseweight.domain.ai.DishResolutionResult
import com.joont.loseweight.domain.ai.DishNutritionResolver
import com.joont.loseweight.domain.ai.LocalFoodSnapshot
import com.joont.loseweight.domain.ai.AiRecordDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class AiChatEntry(
    val id: String,
    val role: String,
    val text: String,
    val rawContent: String? = null,
    val envelope: AiEnvelope? = null,
    val applied: Boolean = false,
    val menuAdded: Boolean = false,
)

data class AiUiState(
    val providerId: String = AiProviderPreset.CUSTOM.id,
    val baseUrl: String = "",
    val model: String = "",
    val contextScope: String = AiContextScope.STANDARD.name,
    val hasKey: Boolean = false,
    val consentFingerprint: String = "",
    val modelCatalog: AiModelCatalog = AiModelCatalog(),
    val loadingModels: Boolean = false,
    val testing: Boolean = false,
    val modelTestMessage: String? = null,
    val messages: List<AiChatEntry> = emptyList(),
    val input: String = "",
    val sending: Boolean = false,
    val streamingReply: String = "",
    val applyingDraftId: String? = null,
    val undoingDraftId: String? = null,
    val error: String? = null,
    val lastActionMessage: String? = null,
)

class AiAssistantViewModel(private val repository: AiRepository) : ViewModel() {
    private data class CachedEntry(val signature: String, val entry: AiChatEntry)

    private val _state = MutableStateFlow(AiUiState())
    val state: StateFlow<AiUiState> = _state
    private var sendJob: Job? = null
    private val entryCache = mutableMapOf<String, CachedEntry>()

    init {
        viewModelScope.launch {
            val config = repository.config()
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
                    hasKey = config.hasKey,
                    consentFingerprint = config.consentFingerprint,
                )
            }
        }
        viewModelScope.launch {
            repository.messages.collect { entities ->
                val liveIds = entities.map { it.id }.toSet()
                entryCache.keys.retainAll(liveIds)
                _state.update {
                    it.copy(
                        messages = entities.map { entity ->
                            val signature = listOf(
                                entity.role,
                                entity.text,
                                entity.structuredJson.orEmpty(),
                                entity.appliedAtMillis?.toString().orEmpty(),
                                entity.appliedEntryIdsJson.orEmpty(),
                            ).joinToString("|")
                            val cached = entryCache[entity.id]
                            if (cached?.signature == signature) {
                                cached.entry
                            } else {
                                val envelope = entity.structuredJson?.let { raw ->
                                    (AiEnvelopeParser.parse(raw) as? AiParseResult.Success)?.envelope
                                }
                                val entry = AiChatEntry(
                                    id = entity.id,
                                    role = entity.role,
                                    text = if (entity.role == "assistant") {
                                        envelope?.text?.takeIf(String::isNotBlank)
                                            ?: AiSafeDisplayText.fromRaw(entity.text)
                                    } else {
                                        entity.text
                                    },
                                    rawContent = entity.structuredJson,
                                    envelope = envelope,
                                    applied = entity.appliedAtMillis != null,
                                    menuAdded = repository.menuAddedFor(entity.appliedEntryIdsJson),
                                )
                                entryCache[entity.id] = CachedEntry(signature, entry)
                                entry
                            }
                        },
                    )
                }
            }
        }
    }

    fun updateInput(value: String) = _state.update { it.copy(input = value, error = null) }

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
        _state.update { it.copy(loadingModels = true, error = null, modelTestMessage = null) }
        viewModelScope.launch {
            if (!persistConfiguration(providerId, baseUrl, model, contextScope, key)) {
                _state.update { it.copy(loadingModels = false) }
                return@launch
            }
            when (val result = repository.loadModels()) {
                is AiModelsResult.Success -> {
                    val merged = AiModelCatalogRules.merge(result.models, _state.value.modelCatalog)
                    repository.saveModelCatalog(merged)
                    val selected = preferredModel(_state.value.model, merged.visible.map { it.id })
                    if (selected.isNotBlank()) {
                        persistConfiguration(providerId, baseUrl, selected, contextScope, null)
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
                is AiModelsResult.Failure -> _state.update {
                    it.copy(loadingModels = false, error = messageFor(result.kind))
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
        _state.update { it.copy(testing = true, error = null, modelTestMessage = null) }
        viewModelScope.launch {
            if (!persistConfiguration(providerId, baseUrl, model, contextScope, key)) {
                _state.update { it.copy(testing = false) }
                return@launch
            }
            when (val result = repository.testConnection()) {
                is AiConnectionTestResult.Success -> _state.update {
                    it.copy(testing = false, modelTestMessage = "连接成功 · ${result.model}")
                }
                is AiConnectionTestResult.Failure -> _state.update {
                    it.copy(testing = false, error = messageFor(result.kind))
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
        val normalizedProvider = AiProviderPreset.fromId(providerId)?.id ?: AiProviderPreset.CUSTOM.id
        val normalizedBaseUrl = baseUrl.trim().trimEnd('/')
        val normalizedModel = model.trim()
        if (normalizedBaseUrl.isBlank() || !normalizedBaseUrl.startsWith("https://")) {
            _state.update { it.copy(error = "服务地址需要以 https:// 开头") }
            return false
        }
        val previous = _state.value
        val receiverChanged = normalizedProvider != previous.providerId ||
            normalizedBaseUrl != previous.baseUrl.trimEnd('/')
        if (receiverChanged && key.isNullOrBlank()) {
            val message = if (previous.hasKey) "更换服务商或服务地址后，请重新输入 API Key" else "请先输入 API Key"
            _state.update { it.copy(error = message) }
            return false
        }
        if (!key.isNullOrBlank()) {
            runCatching { repository.saveKey(key) }.onFailure {
                _state.update { state -> state.copy(error = "API Key 保存失败，请重试") }
                return false
            }
        }
        val fingerprint = "$normalizedProvider|$normalizedBaseUrl|$normalizedModel"
        repository.saveConfiguration(
            providerId = normalizedProvider,
            baseUrl = normalizedBaseUrl,
            model = normalizedModel,
            contextScope = contextScope,
            consentFingerprint = fingerprint,
        )
        _state.update {
            it.copy(
                providerId = normalizedProvider,
                baseUrl = normalizedBaseUrl,
                model = normalizedModel,
                contextScope = contextScope,
                hasKey = repository.hasKey(),
                consentFingerprint = fingerprint,
                modelCatalog = if (receiverChanged) AiModelCatalog() else it.modelCatalog,
                error = null,
                modelTestMessage = null,
            )
        }
        return true
    }

    fun clearKey() {
        repository.clearKey()
        _state.update { it.copy(hasKey = false, modelCatalog = AiModelCatalog(), modelTestMessage = null) }
    }

    fun clearChat() {
        sendJob?.cancel()
        _state.update { it.copy(sending = false, streamingReply = "", error = null, lastActionMessage = null) }
        viewModelScope.launch { repository.clearMessages() }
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
    }

    fun dismissBanner() = _state.update { it.copy(error = null, lastActionMessage = null) }

    fun consumeLastActionMessage() = _state.update { it.copy(lastActionMessage = null) }

    fun send(contextInput: AiHealthContextInput) {
        val state = _state.value
        val text = state.input.trim()
        if (text.isBlank() || state.sending) return
        if (!state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
            _state.update { it.copy(error = "请先完成 AI 服务配置") }
            return
        }
        AiScopeGuard.rejectionFor(text)?.let { rejection ->
            _state.update { it.copy(input = "", error = null, lastActionMessage = null) }
            viewModelScope.launch {
                val now = System.currentTimeMillis()
                repository.appendMessage("user", text, nowMillis = now)
                repository.appendMessage("assistant", rejection, nowMillis = now + 1)
            }
            return
        }
        _state.update {
            it.copy(input = "", sending = true, streamingReply = "", error = null, lastActionMessage = null)
        }
        sendJob = viewModelScope.launch {
            try {
                repository.appendMessage("user", text)
                val scope = if (state.contextScope == AiContextScope.DETAILED.name) AiContextScope.DETAILED else AiContextScope.STANDARD
                val snapshot = AiContextBuilder.build(contextInput, scope)
                val history = state.messages.takeLast(6).map {
                    AiChatMessage(if (it.role == "assistant") "assistant" else "user", it.rawContent ?: it.text)
                }
                val messages = listOf(
                    AiChatMessage("system", AiRepository.SYSTEM_PROMPT + "\n本机摘要：\n" + snapshot.text.ifBlank { "未提供" }),
                ) + history + AiChatMessage("user", text)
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
                val content = completedContent
                if (content != null) {
                    val parsed = AiEnvelopeParser.parse(content)
                    val success = parsed as? AiParseResult.Success
                    val display = success?.envelope?.text?.let(AiSafeDisplayText::fromRaw)
                        ?: AiSafeDisplayText.fromRaw(content)
                    repository.appendMessage(
                        role = "assistant",
                        text = display,
                        structuredJson = content.takeIf { success != null },
                    )
                    _state.update { it.copy(sending = false, streamingReply = "", error = null) }
                } else {
                    val partial = _state.value.streamingReply
                    if (partial.isNotBlank()) repository.appendMessage("assistant", partial)
                    _state.update {
                        it.copy(
                            sending = false,
                            streamingReply = "",
                            input = if (partial.isBlank()) text else "",
                            error = messageFor(failure ?: AiProvider.ErrorKind.INVALID_RESPONSE),
                        )
                    }
                }
            } catch (e: CancellationException) {
                _state.update {
                    it.copy(sending = false, streamingReply = "", lastActionMessage = "已停止生成", error = null)
                }
                throw e
            } finally {
                sendJob = null
            }
        }
    }

    fun confirmDraft(entry: AiChatEntry, today: LocalDate, edited: AiEnvelope? = null) {
        val envelope = edited ?: entry.envelope ?: return
        if (envelope.kind != AiResponseKind.RECORD_DRAFTS) return
        if (_state.value.applyingDraftId != null || _state.value.undoingDraftId != null) return
        _state.update { it.copy(applyingDraftId = entry.id, error = null) }
        viewModelScope.launch {
            try {
                when (val result = repository.applyDraft(entry.id, envelope, today)) {
                    is AiApplyResult.Applied -> _state.update { it.copy(lastActionMessage = "已记录 ${result.entryIds.size} 条", error = null) }
                    AiApplyResult.AlreadyApplied -> _state.update { it.copy(error = "这份草稿已经记录过") }
                    is AiApplyResult.Rejected -> _state.update { it.copy(error = result.message) }
                }
            } finally {
                _state.update { it.copy(applyingDraftId = null) }
            }
        }
    }

    fun undoDraft(entry: AiChatEntry) {
        if (_state.value.applyingDraftId != null || _state.value.undoingDraftId != null) return
        _state.update { it.copy(undoingDraftId = entry.id, error = null) }
        viewModelScope.launch {
            try {
                val error = repository.undoDraft(entry.id)
                _state.update { it.copy(lastActionMessage = if (error == null) "已撤销本次 AI 记录" else null, error = error) }
            } finally {
                _state.update { it.copy(undoingDraftId = null) }
            }
        }
    }

    fun saveRecordedFoodsToMenu(entryId: String, envelope: AiEnvelope) {
        viewModelScope.launch {
            when (val result = repository.saveRecordedFoodsToMenu(entryId, envelope)) {
                is AiMenuSaveResult.Added -> _state.update {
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
                is AiMenuSaveResult.Rejected -> _state.update { it.copy(error = result.message) }
            }
        }
    }

    fun saveDish(resolution: DishResolution, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val error = repository.saveCustomDish(resolution)
            if (error == null) {
                _state.update { it.copy(lastActionMessage = "已保存为我的菜品") }
                onSaved()
            } else {
                _state.update { it.copy(error = error) }
            }
        }
    }

    fun resolveDish(entry: AiChatEntry, foods: List<LocalFoodSnapshot>, existing: LocalFoodSnapshot? = null): DishResolution? {
        val dish = entry.envelope?.dish ?: return null
        return (DishNutritionResolver.resolve(dish, foods, existing) as? DishResolutionResult.Success)?.resolution
    }

    private fun messageFor(kind: AiProvider.ErrorKind): String = when (kind) {
        AiProvider.ErrorKind.CONFIG -> "服务配置不完整，请检查服务地址和 API Key"
        AiProvider.ErrorKind.AUTH -> "API Key 未被服务商接受，请更新 Key"
        AiProvider.ErrorKind.RATE_LIMIT -> "服务商暂时限流，请稍后再试"
        AiProvider.ErrorKind.NOT_FOUND -> "没有找到当前模型或接口"
        AiProvider.ErrorKind.NETWORK -> "无法连接 AI 服务，请检查网络"
        AiProvider.ErrorKind.SERVER -> "AI 服务暂时不可用"
        AiProvider.ErrorKind.INVALID_RESPONSE -> "AI 返回格式无法识别"
        AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED -> "这个 Key 没有可用的 OpenCode Go 订阅，或当前模型不在订阅范围内"
    }

    class Factory(private val repository: AiRepository) : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AiAssistantViewModel(repository) as T
    }
}

internal fun preferredModel(current: String, models: List<String>): String =
    current.trim().takeIf { it in models } ?: models.firstOrNull().orEmpty()

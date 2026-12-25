package com.joont.loseweight.ui.ai

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.joont.loseweight.data.local.FoodWithPortions
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiDraftDateRules
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiHealthContextInput
import com.joont.loseweight.domain.ai.AiInsightContextInput
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiInsightPlanFacts
import com.joont.loseweight.domain.ai.AiInsightTodayFacts
import com.joont.loseweight.domain.ai.AiMarkdownFormatter
import com.joont.loseweight.domain.ai.AiPhotoMealDraftFactory
import com.joont.loseweight.domain.ai.AiFoodCandidateSelector
import com.joont.loseweight.domain.ai.AiFoodCandidateSource
import com.joont.loseweight.domain.ai.AiLocalFoodIndex
import com.joont.loseweight.domain.ai.AiModelCatalog
import com.joont.loseweight.domain.ai.AiModelOption
import com.joont.loseweight.domain.ai.AiPreferenceOptions
import com.joont.loseweight.domain.ai.AiProviderPreset
import com.joont.loseweight.domain.ai.AiRecordDraft
import com.joont.loseweight.domain.ai.AiResponseKind
import com.joont.loseweight.domain.ai.AiUserPreferences
import com.joont.loseweight.domain.ai.DishEstimateDraft
import com.joont.loseweight.domain.ai.DishNutritionResolver
import com.joont.loseweight.domain.ai.DishResolution
import com.joont.loseweight.domain.ai.ExerciseDraft
import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.ai.LocalFoodSnapshot
import com.joont.loseweight.domain.ai.NextStepDecisionEngine
import com.joont.loseweight.domain.ai.NextStepExerciseFacts
import com.joont.loseweight.domain.ai.WaterDraft
import com.joont.loseweight.domain.ai.WeightDraft
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.NumericRange
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.rules.MealSuggestionRules
import com.joont.loseweight.domain.rules.NutritionCalculator
import com.joont.loseweight.domain.rules.StoredRecordLimits
import com.joont.loseweight.domain.rules.WeightReading
import com.joont.loseweight.domain.review.NutritionAssessmentEvaluator
import com.joont.loseweight.domain.review.NutritionAssessmentInput
import com.joont.loseweight.domain.review.NutritionAssessmentMealLog
import com.joont.loseweight.ui.AppBackStack
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.ActionButton
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.CompactButton
import com.joont.loseweight.ui.CompactField
import com.joont.loseweight.ui.CompactSwitch
import com.joont.loseweight.ui.DangerCompactButton
import com.joont.loseweight.ui.DetailPageHeader
import com.joont.loseweight.ui.IconActionButton
import com.joont.loseweight.ui.IconCircleButton
import com.joont.loseweight.ui.PageSectionHeader
import com.joont.loseweight.ui.PrimaryButton
import com.joont.loseweight.ui.QingheField
import com.joont.loseweight.ui.SecondaryButton
import com.joont.loseweight.ui.SegmentedSelector
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.SnackbarMessageEffect
import com.joont.loseweight.ui.UserAvatar
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AmberInk
import com.joont.loseweight.ui.theme.Bg
import com.joont.loseweight.ui.theme.BrandSurface
import com.joont.loseweight.ui.theme.Dimens
import com.joont.loseweight.ui.theme.DisplayFont
import com.joont.loseweight.ui.theme.Danger
import com.joont.loseweight.ui.theme.Faint
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.OnBrand
import com.joont.loseweight.ui.theme.Paper
import com.joont.loseweight.ui.theme.Success
import com.joont.loseweight.ui.theme.SurfaceSoft
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

private enum class AiPage {
    CHAT,
    SETTINGS,
    PREFERENCES,
    SERVICES,
}

@Composable
fun AiAssistantScreen(
    s: com.joont.loseweight.ui.AppUiState,
    vm: AiAssistantViewModel,
    focusComposerOnOpen: Boolean,
    onFocusComposerHandled: () -> Unit,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var pages by remember { mutableStateOf(AppBackStack(listOf(AiPage.CHAT))) }
    val pageStates = rememberSaveableStateHolder()
    var apiKeyDraft by remember { mutableStateOf("") }
    val page = pages.current
    val servicesVisible = shouldShowAiSetup(
        hasKey = state.hasKey,
        hasBaseUrl = state.baseUrl.isNotBlank(),
        hasModel = state.model.isNotBlank(),
        editingServices = page == AiPage.SERVICES,
    )
    BackHandler {
        if (page == AiPage.CHAT) {
            if (servicesVisible) apiKeyDraft = ""
            onBack()
        } else {
            if (page == AiPage.SERVICES) apiKeyDraft = ""
            pages = pages.pop()
        }
    }
    pageStates.SaveableStateProvider(if (servicesVisible) AiPage.SERVICES.name else page.name) {
        when {
            servicesVisible -> AiSetupContent(
                state,
                vm,
                apiKeyDraft = apiKeyDraft,
                onApiKeyDraftChange = { apiKeyDraft = it },
                onBack = {
                    apiKeyDraft = ""
                    if (pages.canGoBack) pages = pages.pop() else onBack()
                },
                onSaved = {
                    apiKeyDraft = ""
                    if (pages.current == AiPage.SERVICES) pages = pages.pop()
                },
                onCancel = {
                    apiKeyDraft = ""
                    if (pages.canGoBack) pages = pages.pop() else onBack()
                },
            )
            page == AiPage.SETTINGS -> AiSettingsContent(
                state,
                vm,
                onBack = { pages = pages.pop() },
                onOpenPreferences = { pages = pages.push(AiPage.PREFERENCES) },
            )
            page == AiPage.PREFERENCES -> AiPreferencesContent(
                state,
                vm,
                onBack = { pages = pages.pop() },
            )
            else -> AiChatContent(
                s,
                state,
                vm,
                onBack,
                onEditConfig = { pages = pages.push(AiPage.SERVICES) },
                onOpenSettings = { pages = pages.push(AiPage.SETTINGS) },
                focusComposerOnOpen = focusComposerOnOpen,
                onFocusComposerHandled = onFocusComposerHandled,
            )
        }
    }
}

@Composable
private fun AiSetupContent(
    state: AiUiState,
    vm: AiAssistantViewModel,
    apiKeyDraft: String,
    onApiKeyDraftChange: (String) -> Unit,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
) {
    val initialProvider = remember(state.providerId, state.baseUrl) {
        AiProviderPreset.fromId(state.providerId) ?: AiProviderPreset.fromBaseUrl(state.baseUrl)
    }
    var providerId by rememberSaveable(state.providerId) { mutableStateOf(initialProvider.id) }
    val provider = AiProviderPreset.fromId(providerId) ?: AiProviderPreset.CUSTOM
    var baseUrl by rememberSaveable(state.baseUrl, initialProvider.id) {
        mutableStateOf(state.baseUrl.ifBlank { initialProvider.baseUrl })
    }
    var model by rememberSaveable(state.model) { mutableStateOf(state.model) }
    var configureStarted by rememberSaveable(state.hasKey) { mutableStateOf(state.hasKey) }
    var providerChosen by rememberSaveable(state.hasKey) { mutableStateOf(state.hasKey) }
    val key = apiKeyDraft
    var keyVisible by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var providerMenu by remember { mutableStateOf(false) }
    var editingModel by remember { mutableStateOf<AiModelOption?>(null) }
    var modelCatalogExpanded by rememberSaveable { mutableStateOf(false) }
    var wasLoadingModels by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val receiverChanged = providerId != state.providerId ||
        baseUrl.trim().trimEnd('/') != state.baseUrl.trimEnd('/')
    val hasUsableKey = key.isNotBlank() || (state.hasKey && !receiverChanged)
    val availableCatalog = if (receiverChanged) AiModelCatalog() else state.modelCatalog
    val availableModels = availableCatalog.visible
    LaunchedEffect(state.loadingModels) {
        val loading = state.loadingModels
        if (
            expandModelCatalogAfterFetch(
                wasLoading = wasLoadingModels,
                isLoading = loading,
                hasError = state.error != null,
                optionCount = availableCatalog.options.size,
            )
        ) {
            modelCatalogExpanded = true
        }
        wasLoadingModels = loading
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        DetailPageHeader("AI 服务", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (!configureStarted && !state.hasKey) {
                Spacer(Modifier.height(8.dp))
                Text("AI 是可选功能", color = Ink, style = AppText.Title)
                Spacer(Modifier.height(8.dp))
                Text(
                    "不配置 AI 也能完整记录饮食、体重和运动，并查看趋势与今日建议。只有你主动发消息或测试连接时，才由手机直接发送给你选择的服务商，不经过应用自建服务器。",
                    color = InkSoft,
                    style = AppText.Body,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton("去配置 AI 服务", { configureStarted = true })
                Spacer(Modifier.height(8.dp))
                SecondaryButton("暂不使用，继续手动记录", onCancel)
            } else if (!providerChosen) {
                Spacer(Modifier.height(8.dp))
                Text("选择你的 AI 服务商", color = Ink, style = AppText.Title)
                Spacer(Modifier.height(6.dp))
                Text(
                    "先选你已有账号或 API Key 的服务商。选择后会显示对应的 Key 和模型配置；不想配置也可以随时返回手动记录。",
                    color = Muted,
                    style = AppText.Body,
                )
                Spacer(Modifier.height(12.dp))
                AiProviderPreset.selectable.forEach { option ->
                    SecondaryButton(
                        text = option.displayName,
                        onClick = {
                            providerId = option.id
                            providerChosen = true
                            keyVisible = false
                            if (option != AiProviderPreset.CUSTOM) baseUrl = option.baseUrl
                            model = ""
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text("不确定选哪个？可以先用「自定义」并填写服务商提供的兼容地址。", color = Muted, style = AppText.Caption)
            } else {
            Box(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        QingheField(
                            value = provider.displayName,
                            onValueChange = {},
                            label = "服务商",
                            modifier = Modifier.fillMaxWidth(),
                            trailingContent = {
                                AppIcon(AppGlyph.CHEVRON_DOWN, Muted, Modifier.size(18.dp), 1.8.dp)
                            },
                        )
                        Box(
                            Modifier.matchParentSize().clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { providerMenu = true }
                                .semantics { contentDescription = "选择服务商，当前 ${provider.displayName}" },
                        )
                    }
                    provider.keyUrl?.let { keyUrl ->
                        IconActionButton(
                            AppGlyph.OPEN_EXTERNAL,
                            "打开 ${provider.displayName.substringBefore("（")} 获取 Key",
                            { uriHandler.openUri(keyUrl) },
                        )
                    }
                }
                DropdownMenu(
                    expanded = providerMenu,
                    onDismissRequest = { providerMenu = false },
                    containerColor = Paper,
                ) {
                    AiProviderPreset.selectable.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    option.displayName,
                                    color = if (option == provider) Amber else Ink,
                                    style = AppText.Body,
                                    fontWeight = if (option == provider) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                if (providerId != option.id) {
                                    providerId = option.id
                                    keyVisible = false
                                    baseUrl = if (option == AiProviderPreset.CUSTOM) {
                                        if (provider == AiProviderPreset.CUSTOM) baseUrl else ""
                                    } else {
                                        option.baseUrl
                                    }
                                    model = ""
                                }
                                providerMenu = false
                            },
                        )
                    }
                }
            }
            if (provider == AiProviderPreset.CUSTOM) {
                Spacer(Modifier.height(8.dp))
                QingheField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = "服务地址",
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "填写服务商提供的 OpenAI 兼容地址，例如 https://api.example.com/v1",
                    keyboardType = KeyboardType.Uri,
                )
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    "服务地址使用 ${provider.displayName} 预设，无需手填。",
                    color = Muted,
                    style = AppText.Caption,
                )
            }
            Spacer(Modifier.height(8.dp))
            QingheField(
                value = key,
                onValueChange = onApiKeyDraftChange,
                label = "API Key",
                modifier = Modifier.fillMaxWidth(),
                placeholder = when {
                    receiverChanged && state.hasKey -> "请为新服务地址输入 Key"
                    state.hasKey -> "已保存；留空保持不变"
                    else -> "粘贴 API Key"
                },
                keyboardType = KeyboardType.Password,
                visualTransformation = if (keyVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingContent = {
                    Box(
                        Modifier.size(48.dp).clickable(role = Role.Button) { keyVisible = !keyVisible }
                            .semantics {
                                contentDescription = if (keyVisible) "隐藏 API Key" else "显示 API Key"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (keyVisible) "隐藏" else "显示",
                            color = Amber,
                            style = AppText.Label,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                helperText = if (receiverChanged && state.hasKey) "旧 Key 不会发送到新地址。" else null,
            )
            Spacer(Modifier.height(8.dp))
            AiModelDropdownField(
                value = model,
                onValueChange = { model = it },
                models = availableModels,
                expanded = menu,
                onExpandedChange = { menu = it },
                onSelect = { selected ->
                    model = selected
                    menu = false
                    vm.saveConfiguration(
                        providerId,
                        baseUrl,
                        selected,
                        state.contextScope,
                        key.takeIf(String::isNotBlank),
                    )
                },
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = if (state.loadingModels) "正在获取…" else "获取模型列表",
                    onClick = {
                        vm.refreshModels(
                            providerId,
                            baseUrl,
                            model,
                            state.contextScope,
                            key.takeIf(String::isNotBlank),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !state.loadingModels && baseUrl.startsWith("https://") && hasUsableKey,
                )
                SecondaryButton(
                    text = if (state.testing) "正在测试…" else "测试连接",
                    onClick = {
                        vm.testConnection(
                            providerId,
                            baseUrl,
                            model,
                            state.contextScope,
                            key.takeIf(String::isNotBlank),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    enabled = model.isNotBlank() && hasUsableKey && !state.testing,
                )
            }
            state.modelTestMessage?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(message, color = Success, style = AppText.Body, fontWeight = FontWeight.Medium)
            }
            state.error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(message, color = Danger, style = AppText.Body)
            }
            if (availableCatalog.options.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "模型管理 · 已显示 ${availableCatalog.visible.size}/${availableCatalog.options.size}",
                        color = InkSoft,
                        style = AppText.Label,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconActionButton(
                        glyph = AppGlyph.CHEVRON_DOWN,
                        label = if (modelCatalogExpanded) "收起模型管理" else "展开模型管理",
                        onClick = { modelCatalogExpanded = !modelCatalogExpanded },
                        modifier = Modifier.rotate(if (modelCatalogExpanded) 180f else 0f),
                    )
                }
                if (modelCatalogExpanded) {
                    Spacer(Modifier.height(4.dp))
                    Text("勾选的模型会显示在聊天切换列表，至少保留一个。", color = Muted, style = AppText.Caption)
                    Spacer(Modifier.height(6.dp))
                    SoftCard(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        availableCatalog.options.forEachIndexed { index, option ->
                            val shown = !option.hidden
                            val canToggle = !shown || availableCatalog.visible.size > 1
                            AiManagedModelRow(
                                option = option,
                                shown = shown,
                                current = option.id == model,
                                toggleEnabled = canToggle,
                                onToggleShow = { vm.setModelVisible(option.id, !shown) },
                                onEdit = { editingModel = option },
                            )
                            if (index != availableCatalog.options.lastIndex) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                if (state.hasKey) "保存配置" else "保存并开始使用",
                {
                    vm.saveConfiguration(
                        providerId,
                        baseUrl,
                        model,
                        state.contextScope,
                        key.takeIf(String::isNotBlank),
                        onSaved = onSaved,
                    )
                },
                enabled = baseUrl.startsWith("https://") && model.isNotBlank() && hasUsableKey,
            )
            if (!state.hasKey) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton("暂不使用，继续手动记录", onCancel)
            }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    editingModel?.let { option ->
        AiModelRenameDialog(
            option = option,
            onDismiss = { editingModel = null },
            onSave = { name ->
                vm.renameModel(option.id, name)
                editingModel = null
            },
        )
    }
}

@Composable
private fun AiSettingsContent(
    state: AiUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
    onOpenPreferences: () -> Unit,
) {
    var confirmFoodCandidates by remember { mutableStateOf(false) }
    var confirmResetAdvicePreferences by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        DetailPageHeader(stringResource(R.string.ai_settings_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            state.settingsError?.let { message ->
                Text(message, color = Danger, style = AppText.Body)
                Spacer(Modifier.height(10.dp))
            }
            PageSectionHeader(stringResource(R.string.ai_settings_health_section))
            SoftCard(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column {
                    Text(
                        stringResource(R.string.ai_settings_context_title),
                        color = Ink,
                        style = AppText.Body,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    SegmentedSelector(
                        options = listOf(AiContextScope.STANDARD.name, AiContextScope.DETAILED.name),
                        selected = state.contextScope,
                        onSelect = { scope -> vm.saveContextScope(scope) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { scope ->
                            stringResource(
                                if (scope == AiContextScope.STANDARD.name) {
                                    R.string.ai_settings_context_standard
                                } else {
                                    R.string.ai_settings_context_detailed
                                },
                            )
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.ai_settings_context_hint),
                        color = Muted,
                        style = AppText.Caption,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.ai_settings_food_title),
                                color = Ink,
                                style = AppText.Body,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.ai_settings_food_hint),
                                color = Muted,
                                style = AppText.Caption,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        CompactSwitch(state.foodCandidatesEnabled) { checked ->
                            if (checked) {
                                confirmFoodCandidates = true
                            } else {
                                vm.saveFoodCandidatesEnabled(false)
                            }
                        }
                    }
                    if (state.avoidedFoodIds.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                        AiSettingsLinkRow(
                            title = stringResource(R.string.ai_settings_avoided, state.avoidedFoodIds.size),
                            subtitle = null,
                            trailingText = stringResource(R.string.ai_settings_reset_avoidance),
                            onClick = { confirmResetAdvicePreferences = true },
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            PageSectionHeader(stringResource(R.string.ai_settings_preferences_section))
            SoftCard(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            ) {
                AiSettingsLinkRow(
                    title = stringResource(R.string.ai_settings_preferences_title),
                    subtitle = stringResource(R.string.ai_settings_preferences_summary),
                    glyph = AppGlyph.HABITS,
                    onClick = onOpenPreferences,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.ai_settings_privacy_hint),
                color = Muted,
                style = AppText.Caption,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
    if (confirmFoodCandidates) {
        AlertDialog(
            onDismissRequest = { confirmFoodCandidates = false },
            containerColor = Paper,
            title = {
                Text(
                    stringResource(R.string.ai_settings_food_confirm_title),
                    color = Ink,
                    style = AppText.Emphasis,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    stringResource(R.string.ai_settings_food_confirm_body),
                    color = InkSoft,
                    style = AppText.Body,
                )
            },
            confirmButton = {
                CompactButton(
                    stringResource(R.string.ai_settings_confirm_enable),
                    {
                        confirmFoodCandidates = false
                        vm.saveFoodCandidatesEnabled(true)
                    },
                    filled = true,
                )
            },
            dismissButton = {
                CompactButton(stringResource(R.string.ai_settings_not_now), { confirmFoodCandidates = false })
            },
        )
    }
    if (confirmResetAdvicePreferences) {
        AlertDialog(
            onDismissRequest = { confirmResetAdvicePreferences = false },
            containerColor = Paper,
            title = {
                Text(
                    stringResource(R.string.ai_settings_reset_title),
                    color = Ink,
                    style = AppText.Emphasis,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    stringResource(R.string.ai_settings_reset_body),
                    color = InkSoft,
                    style = AppText.Body,
                )
            },
            confirmButton = {
                CompactButton(
                    stringResource(R.string.ai_settings_reset_confirm),
                    {
                        confirmResetAdvicePreferences = false
                        vm.clearAdvicePreferences()
                    },
                    filled = true,
                )
            },
            dismissButton = {
                CompactButton(
                    stringResource(R.string.ai_settings_cancel),
                    { confirmResetAdvicePreferences = false },
                )
            },
        )
    }
}

@Composable
private fun AiSettingsLinkRow(
    title: String,
    subtitle: String?,
    trailingText: String? = null,
    glyph: AppGlyph? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            AppIcon(glyph, Amber, Modifier.size(18.dp), 1.8.dp)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, style = AppText.Body, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = Muted, style = AppText.Caption)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailingText != null) {
            Text(
                trailingText,
                color = Amber,
                style = AppText.Label,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(Modifier.width(3.dp))
        }
        AppIcon(AppGlyph.CHEVRON_RIGHT, Faint, Modifier.size(14.dp), 2.dp)
    }
}

@Composable
private fun AiPreferencesContent(
    state: AiUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
) {
    var draft by remember(state.userPreferences) { mutableStateOf(state.userPreferences) }
    val durationOptions = listOf(10, 15, 20, 30, 45, 60).map {
        it to stringResource(R.string.ai_preferences_duration_minutes, it)
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        DetailPageHeader(stringResource(R.string.ai_preferences_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            state.settingsError?.let { message ->
                Text(message, color = Danger, style = AppText.Body)
                Spacer(Modifier.height(10.dp))
            }
            Text(
                stringResource(R.string.ai_preferences_intro),
                color = InkSoft,
                style = AppText.Body,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.ai_preferences_clear_hint),
                color = Muted,
                style = AppText.Caption,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.ai_preferences_food_section),
                color = Ink,
                fontFamily = DisplayFont,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            PreferenceSection(stringResource(R.string.ai_preferences_spice)) {
                PreferenceChips(
                    options = AiPreferenceOptions.spiceLevels,
                    selected = draft.dietSpice.takeIf(String::isNotBlank)?.let(::setOf).orEmpty(),
                    onToggle = { draft = draft.copy(dietSpice = toggleSingleChoice(draft.dietSpice, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_strict_avoid)) {
                PreferenceChips(
                    options = AiPreferenceOptions.dietStrictAvoid,
                    selected = draft.dietStrictAvoid,
                    onToggle = { draft = draft.copy(dietStrictAvoid = toggleMultiChoice(draft.dietStrictAvoid, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_dislikes)) {
                PreferenceChips(
                    options = AiPreferenceOptions.dietDislikes,
                    selected = draft.dietDislikes,
                    onToggle = { draft = draft.copy(dietDislikes = toggleMultiChoice(draft.dietDislikes, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_flavors)) {
                PreferenceChips(
                    options = AiPreferenceOptions.dietFlavors,
                    selected = draft.dietFlavors,
                    onToggle = { draft = draft.copy(dietFlavors = toggleMultiChoice(draft.dietFlavors, it)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            QingheField(
                value = draft.dietNote,
                onValueChange = { draft = draft.copy(dietNote = it.take(200)) },
                label = stringResource(R.string.ai_preferences_diet_note),
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.ai_preferences_diet_note_placeholder),
                singleLine = false,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.ai_preferences_exercise_section),
                color = Ink,
                fontFamily = DisplayFont,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            PreferenceSection(stringResource(R.string.ai_preferences_exercise_likes)) {
                PreferenceChips(
                    options = AiPreferenceOptions.exerciseLikes,
                    selected = draft.exerciseLikes,
                    onToggle = { draft = draft.copy(exerciseLikes = toggleMultiChoice(draft.exerciseLikes, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_exercise_dislikes)) {
                PreferenceChips(
                    options = AiPreferenceOptions.exerciseDislikes,
                    selected = draft.exerciseDislikes,
                    onToggle = { draft = draft.copy(exerciseDislikes = toggleMultiChoice(draft.exerciseDislikes, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_exercise_intensity)) {
                PreferenceChips(
                    options = AiPreferenceOptions.exerciseIntensities,
                    selected = draft.exerciseIntensity.takeIf(String::isNotBlank)?.let(::setOf).orEmpty(),
                    onToggle = {
                        draft = draft.copy(
                            exerciseIntensity = toggleSingleChoice(draft.exerciseIntensity, it),
                        )
                    },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_exercise_conditions)) {
                PreferenceChips(
                    options = AiPreferenceOptions.exerciseConditions,
                    selected = draft.exerciseConditions,
                    onToggle = { draft = draft.copy(exerciseConditions = toggleMultiChoice(draft.exerciseConditions, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_exercise_avoid)) {
                PreferenceChips(
                    options = AiPreferenceOptions.exerciseAvoid,
                    selected = draft.exerciseAvoid,
                    onToggle = { draft = draft.copy(exerciseAvoid = toggleMultiChoice(draft.exerciseAvoid, it)) },
                )
            }
            PreferenceSection(stringResource(R.string.ai_preferences_exercise_duration)) {
                PreferenceChips(
                    options = durationOptions.map { it.second },
                    selected = durationOptions.filter { it.first == draft.exerciseDurationMinutes }.map { it.second }.toSet(),
                    onToggle = { label ->
                        val minutes = durationOptions.firstOrNull { it.second == label }?.first
                        draft = draft.copy(
                            exerciseDurationMinutes = if (draft.exerciseDurationMinutes == minutes) null else minutes,
                        )
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            QingheField(
                value = draft.exerciseNote,
                onValueChange = { draft = draft.copy(exerciseNote = it.take(200)) },
                label = stringResource(R.string.ai_preferences_exercise_note),
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.ai_preferences_exercise_note_placeholder),
                singleLine = false,
            )
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                stringResource(R.string.ai_preferences_save),
                {
                    vm.savePreferences(draft.normalized(), true) { onBack() }
                },
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PreferenceSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title, color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferenceChips(
    options: List<String>,
    selected: Collection<String>,
    onToggle: (String) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option in selected
            CompactButton(
                option,
                { onToggle(option) },
                Modifier.semantics { this.selected = isSelected },
                filled = isSelected,
                compact = true,
            )
        }
    }
}

private fun toggleSingleChoice(current: String, option: String): String =
    if (current == option) "" else option

private fun toggleMultiChoice(current: List<String>, option: String): List<String> =
    if (option in current) current - option else (current + option).take(16)

@Composable
private fun AiModelDropdownField(
    value: String,
    onValueChange: (String) -> Unit,
    models: List<AiModelOption>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        QingheField(
            value = value,
            onValueChange = onValueChange,
            label = "模型",
            modifier = Modifier.fillMaxWidth(),
            placeholder = "模型 ID",
            trailingContent = {
                IconActionButton(
                    AppGlyph.CHEVRON_DOWN,
                    "展开模型列表",
                    { onExpandedChange(true) },
                    tint = Muted,
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = Paper,
        ) {
            if (models.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("先获取模型列表", color = Muted) },
                    onClick = { onExpandedChange(false) },
                )
            } else {
                models.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    option.label,
                                    color = if (option.id == value) Amber else Ink,
                                    style = AppText.Body,
                                    fontWeight = if (option.id == value) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                if (option.label != option.id) {
                                    Text(option.id, color = Muted, style = AppText.Caption, maxLines = 1)
                                }
                            }
                        },
                        onClick = { onSelect(option.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AiManagedModelRow(
    option: AiModelOption,
    shown: Boolean,
    current: Boolean,
    toggleEnabled: Boolean,
    onToggleShow: () -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = toggleEnabled, role = Role.Checkbox, onClick = onToggleShow)
            .semantics {
                contentDescription = when {
                    !toggleEnabled -> "${option.label} 已选中，切换列表至少保留一个模型"
                    shown -> "从切换列表取消 ${option.label}"
                    else -> "添加到切换列表 ${option.label}"
                }
            }
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (shown) Amber else Paper)
                .border(1.dp, if (shown) Amber else Line, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (shown) AppIcon(AppGlyph.CHECK, AmberInk, Modifier.size(15.dp), 2.2.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    option.label,
                    color = Ink,
                    style = AppText.Body,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (current) {
                    Spacer(Modifier.width(6.dp))
                    Text("当前", color = Amber, style = AppText.Caption, fontWeight = FontWeight.SemiBold)
                }
            }
            if (option.label != option.id) {
                Text(option.id, color = Muted, style = AppText.Caption, maxLines = 1)
            }
        }
        IconActionButton(AppGlyph.EDIT, "修改 ${option.label} 的名称", onEdit)
    }
}

@Composable
private fun AiModelRenameDialog(
    option: AiModelOption,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember(option.id, option.displayName) { mutableStateOf(option.label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        title = { Text("修改模型名称", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("模型 ID：${option.id}", color = Muted, style = AppText.Caption)
                Spacer(Modifier.height(10.dp))
                QingheField(
                    value = name,
                    onValueChange = { name = it },
                    label = "名称",
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = option.id,
                )
            }
        },
        confirmButton = {
            ActionButton("保存名称", { onSave(name) })
        },
        dismissButton = {
            ActionButton("取消", onDismiss, filled = false)
        },
    )
}

internal fun shouldShowAiSetup(
    hasKey: Boolean,
    hasBaseUrl: Boolean,
    hasModel: Boolean,
    editingServices: Boolean,
): Boolean = editingServices || !(hasKey && hasBaseUrl && hasModel)

internal fun expandModelCatalogAfterFetch(
    wasLoading: Boolean,
    isLoading: Boolean,
    hasError: Boolean,
    optionCount: Int,
): Boolean = wasLoading && !isLoading && !hasError && optionCount > 0

@Composable
private fun AiChatContent(
    s: com.joont.loseweight.ui.AppUiState,
    state: AiUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
    onEditConfig: () -> Unit,
    onOpenSettings: () -> Unit,
    focusComposerOnOpen: Boolean,
    onFocusComposerHandled: () -> Unit,
) {
    var confirmClearChat by remember { mutableStateOf(false) }
    var confirmDeleteMessage by remember { mutableStateOf<AiChatEntry?>(null) }
    var showPromptSheet by remember { mutableStateOf(false) }
    var composerPhoto by remember { mutableStateOf<AiComposerPhoto?>(null) }
    var photoRequestSerial by remember { mutableStateOf(0) }
    var cameraCapturePath by rememberSaveable { mutableStateOf<String?>(null) }
    var photoPickerKindName by rememberSaveable { mutableStateOf<String?>(null) }
    var composerExpanded by remember { mutableStateOf(false) }
    var viewedPhoto by remember { mutableStateOf<ImageBitmap?>(null) }
    val contextInput = rememberAiContext(s)
    val insightInput = rememberAiInsightContextInput(
        s,
        state.avoidedFoodIds,
        state.userPreferences.takeIf { state.preferencesEnabled && it.hasAnyContent },
    )
    val foodSnapshots = remember(s.foods) { s.foods.map { it.toSnapshot() } }
    val localFoodIndex = remember(foodSnapshots) { AiLocalFoodIndex(foodSnapshots) }
    val listState = rememberLazyListState()
    val actionSnackbar = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val photoPrepareFailed = stringResource(R.string.ai_photo_prepare_failed)
    val photoTooLarge = stringResource(R.string.ai_photo_too_large)
    val photoPickerUnavailable = stringResource(R.string.ai_photo_picker_unavailable)
    val photoChooserTitle = stringResource(R.string.ai_photo_choose_title)
    val focusManager = LocalFocusManager.current
    val copyMessage: (AiChatEntry) -> Unit = { entry ->
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("聊天消息", aiMessageCopyText(entry, s.today)))
        coroutineScope.launch {
            actionSnackbar.showSnackbar("已复制消息")
        }
    }
    val submitPhoto: (AiComposerPhoto.Ready, String, Int) -> Unit = { attachment, text, request ->
        vm.recognizePhoto(
            attachment.kind,
            attachment.mimeType,
            attachment.base64,
            text,
            photoChatThumbnail(attachment.preview),
        ) { outcome ->
            if (photoRequestSerial == request && outcome != null) {
                if (composerPhoto == null) {
                    composerPhoto = attachment
                    if (vm.state.value.input.isBlank() && text.isNotBlank()) {
                        vm.updateInput(text)
                    }
                }
                coroutineScope.launch {
                    actionSnackbar.showSnackbar(outcome)
                }
            }
        }
    }
    val sendCurrent = {
        if (!state.sending) {
            when (val attachment = composerPhoto) {
                is AiComposerPhoto.Ready -> {
                    val text = state.input
                    val request = ++photoRequestSerial
                    composerExpanded = false
                    focusManager.clearFocus()
                    composerPhoto = null
                    vm.updateInput("")
                    submitPhoto(attachment, text, request)
                }
                null -> {
                    photoRequestSerial++
                    composerExpanded = false
                    focusManager.clearFocus()
                    vm.send(contextInput, insightInput)
                }
                is AiComposerPhoto.Preparing -> Unit
            }
        }
    }
    val collapseComposer = {
        focusManager.clearFocus()
        composerExpanded = false
    }
    val removePhoto = {
        photoRequestSerial++
        composerPhoto = null
    }
    val preparePhoto: (PhotoKind, Uri, File?) -> Unit = { kind, uri, captureFile ->
        val request = ++photoRequestSerial
        val previousReady = composerPhoto as? AiComposerPhoto.Ready
        composerPhoto = AiComposerPhoto.Preparing(kind)
        coroutineScope.launch {
            try {
                when (val prepared = preparePhotoForAi(context, uri)) {
                    is PhotoPreparationResult.Failed -> {
                        if (photoRequestSerial == request) {
                            composerPhoto = previousReady
                            actionSnackbar.showSnackbar(
                                if (prepared.failure == PhotoPrepareFailure.TOO_LARGE) photoTooLarge
                                else photoPrepareFailed,
                            )
                        }
                    }
                    is PhotoPreparationResult.Ready -> {
                        if (photoRequestSerial == request) {
                            composerPhoto = AiComposerPhoto.Ready(
                                kind = kind,
                                preview = prepared.preview,
                                base64 = prepared.base64,
                                mimeType = prepared.mimeType,
                            )
                        }
                    }
                }
            } finally {
                captureFile?.delete()
            }
        }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val path = cameraCapturePath
        val kind = photoKindFromName(photoPickerKindName)
        cameraCapturePath = null
        photoPickerKindName = null
        val captureFile = path?.let(::File)
        val pickedUri = result.data?.data
        when {
            pickedUri != null && kind != null -> {
                captureFile?.delete()
                preparePhoto(kind, pickedUri, null)
            }
            result.resultCode == Activity.RESULT_OK && captureFile != null && kind != null &&
                captureFile.exists() && captureFile.length() > 0 -> {
                try {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", captureFile)
                    preparePhoto(kind, uri, captureFile)
                } catch (_: IllegalArgumentException) {
                    captureFile.delete()
                    coroutineScope.launch {
                        actionSnackbar.showSnackbar(photoPrepareFailed)
                    }
                }
            }
            else -> captureFile?.delete()
        }
    }
    fun cleanupPhotoPickerLaunch(file: File) {
        file.delete()
        cameraCapturePath = null
        photoPickerKindName = null
        coroutineScope.launch {
            actionSnackbar.showSnackbar(photoPickerUnavailable)
        }
    }
    val launchPhotoPicker: (PhotoKind) -> Unit = { kind ->
        val file = createPhotoCaptureFile(context)
        try {
            val captureUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, captureUri)
                clipData = ClipData.newRawUri("", captureUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            val galleryIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(galleryIntent, photoChooserTitle).apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(captureIntent))
            }
            cameraCapturePath = file.absolutePath
            photoPickerKindName = kind.name
            photoPickerLauncher.launch(chooser)
        } catch (_: ActivityNotFoundException) {
            cleanupPhotoPickerLaunch(file)
        } catch (_: IllegalArgumentException) {
            cleanupPhotoPickerLaunch(file)
        } catch (_: SecurityException) {
            cleanupPhotoPickerLaunch(file)
        }
    }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val imeVisible = imeBottom > 0
    val dismissInteraction = remember { MutableInteractionSource() }
    val streamItemVisible = state.sending
    val streamingCreatedAtMillis = state.streamingCreatedAtMillis
        ?: state.messages.lastOrNull()?.createdAtMillis
        ?: System.currentTimeMillis()
    val mutationBusy = state.applyingDraftId != null || state.undoingDraftId != null ||
        state.savingDish || state.savingMenuFor != null
    val earlierItemCount = if (state.hasEarlierMessages) 1 else 0
    val localAnalysisPromptVisible = state.pendingLocalAnalysis != null
    val lastItemIndex = earlierItemCount + state.messages.size - 1 +
        (if (streamItemVisible) 1 else 0) + (if (localAnalysisPromptVisible) 1 else 0)
    var composerFocused by remember { mutableStateOf(false) }
    var draftEditorFocused by remember { mutableStateOf(false) }
    val listDragging by listState.interactionSource.collectIsDraggedAsState()
    val scrollToLatest: suspend () -> Unit = {
        if (lastItemIndex >= 0) {
            withFrameNanos { }
            listState.scrollToItem(lastItemIndex)
            withFrameNanos { }
            val lastItem = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == lastItemIndex }
            val overflow = lastItem?.let {
                it.offset + it.size - listState.layoutInfo.viewportEndOffset
            } ?: 0
            if (overflow > 0) listState.scrollBy(overflow.toFloat())
        }
    }
    LaunchedEffect(
        state.messages.lastOrNull()?.id,
        streamItemVisible,
        state.streamingReply.length,
        state.pendingLocalAnalysis?.clarificationMessageId,
    ) {
        scrollToLatest()
    }
    LaunchedEffect(composerFocused, imeBottom) {
        if (composerFocused) scrollToLatest()
    }
    LaunchedEffect(listDragging) {
        if (listDragging) {
            focusManager.clearFocus()
            draftEditorFocused = false
        }
    }
    SnackbarMessageEffect(actionSnackbar, state.lastActionMessage, vm::consumeLastActionMessage) { message ->
        actionSnackbar.showSnackbar(message)
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        AiChatTopBar(
            onBack = onBack,
            onSettings = onOpenSettings,
            onServices = onEditConfig,
            onClearChat = if (state.messages.isNotEmpty() || state.sending) {
                { confirmClearChat = true }
            } else {
                null
            },
        )
        state.error?.let {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = Danger, style = AppText.Caption, modifier = Modifier.weight(1f))
                if (state.canRetry) {
                    CompactButton(
                        "重试",
                        { vm.retryLastSend(contextInput, insightInput) },
                        compact = true,
                        filled = true,
                        enabled = !state.sending,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                CompactButton("知道了", vm::dismissBanner, compact = true)
            }
        }
        Box(
            Modifier.fillMaxWidth().weight(1f).clickable(
                interactionSource = dismissInteraction,
                indication = null,
                onClick = { focusManager.clearFocus() },
            ),
        ) {
            if (state.messages.isEmpty() && !state.sending) {
                AiEmptyState()
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.hasEarlierMessages) {
                        item(key = "loadEarlier") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                CompactButton(
                                    if (state.loadingEarlierMessages) "正在加载…" else "加载更早记录",
                                    vm::loadEarlierMessages,
                                    compact = true,
                                    enabled = !state.loadingEarlierMessages,
                                )
                            }
                        }
                    }
                    items(state.messages, key = { it.id }) { entry ->
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier.fillMaxWidth(),
                                contentAlignment = if (entry.role == "user") Alignment.CenterEnd else Alignment.CenterStart,
                            ) {
                                Text(
                                    formatAiMessageTimestamp(entry.createdAtMillis),
                                    color = Muted,
                                    style = AppText.Micro,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            if (entry.role == "user") {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 5.dp)
                                    AiMessageLongPressSurface(
                                        modifier = Modifier.weight(1f, fill = false),
                                        onCopy = { copyMessage(entry) },
                                        onDelete = { confirmDeleteMessage = entry },
                                    ) {
                                        Box(
                                            Modifier.clip(shape).background(AccentSoft)
                                                .border(1.dp, Amber.copy(alpha = .16f), shape)
                                                .padding(horizontal = 13.dp, vertical = 10.dp),
                                        ) {
                                            Column {
                                                state.photoPreviews[entry.id]?.let { preview ->
                                                    AiSentPhotoThumbnail(preview = preview, onClick = { viewedPhoto = preview })
                                                    if (entry.text.isNotBlank()) Spacer(Modifier.height(6.dp))
                                                }
                                                if (entry.text.isNotBlank()) {
                                                    Text(
                                                        entry.text,
                                                        color = Ink,
                                                        style = AppText.Body.copy(fontSize = 14.sp, lineHeight = 21.sp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    UserAvatar(s.prefs.displayName, size = 28.dp)
                                }
                            } else {
                                AiMessageLongPressSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    onCopy = { copyMessage(entry) },
                                    onDelete = { confirmDeleteMessage = entry },
                                ) {
                                    AiAssistantCard(
                                        entry,
                                        s,
                                        foodSnapshots,
                                        localFoodIndex,
                                        applying = state.applyingDraftId == entry.id,
                                        undoing = state.undoingDraftId == entry.id,
                                        mutationBusy = mutationBusy,
                                        savingDish = state.savingDish,
                                        preparingDraft = state.preparingDraftFor == entry.id,
                                        onDraftFocusChanged = { draftEditorFocused = it },
                                        onRetryNutrition = { vm.sendNutritionRetry(contextInput, insightInput) },
                                        avoidedFoodIds = state.avoidedFoodIds,
                                        vm = vm,
                                    )
                                }
                            }
                        }
                    }
                    if (streamItemVisible) {
                        item(key = "streaming") {
                            val waitingStatus = stringResource(R.string.ai_thinking_status)
                            if (state.insightLoading) {
                                AiInsightLoadingCard(streamingCreatedAtMillis)
                            } else {
                                AiStreamingCard(
                                    text = state.streamingReply,
                                    createdAtMillis = streamingCreatedAtMillis,
                                    waitingStatus = waitingStatus,
                                )
                            }
                        }
                    }
                    if (state.pendingLocalAnalysis != null) {
                        item(key = "localDataRequest") {
                            AiLocalAnalysisPromptCard(
                                onConfirm = { vm.confirmPendingLocalAnalysis(contextInput, insightInput) },
                                onDismiss = vm::dismissPendingLocalAnalysis,
                            )
                        }
                    }
                }
            }
        }
        if (!draftEditorFocused && !composerExpanded) {
            AiComposer(
                input = state.input,
                onInputChange = vm::updateInput,
                sending = state.sending,
                onSend = sendCurrent,
                onStop = vm::cancelStreaming,
                onOpenPrompts = { showPromptSheet = true },
                expanded = false,
                onExpand = { composerExpanded = true },
                onCollapse = collapseComposer,
                model = state.model,
                models = state.modelCatalog.visible,
                loadingModels = state.loadingModels,
                onLoadModels = vm::loadChatModels,
                onSelectModel = vm::selectChatModel,
                onFocusChanged = { composerFocused = it },
                autoFocus = focusComposerOnOpen,
                onAutoFocusConsumed = onFocusComposerHandled,
                photo = composerPhoto,
                onRemovePhoto = removePhoto,
                onReselectPhoto = { showPromptSheet = true },
            )
        }
        }
        if (composerExpanded) {
            AiComposer(
                input = state.input,
                onInputChange = vm::updateInput,
                sending = state.sending,
                onSend = sendCurrent,
                onStop = vm::cancelStreaming,
                onOpenPrompts = { showPromptSheet = true },
                expanded = true,
                onExpand = { composerExpanded = true },
                onCollapse = collapseComposer,
                model = state.model,
                models = state.modelCatalog.visible,
                loadingModels = state.loadingModels,
                onLoadModels = vm::loadChatModels,
                onSelectModel = vm::selectChatModel,
                onFocusChanged = { composerFocused = it },
                autoFocus = false,
                onAutoFocusConsumed = {},
                photo = composerPhoto,
                onRemovePhoto = removePhoto,
                onReselectPhoto = { showPromptSheet = true },
            )
        }
        SnackbarHost(
            actionSnackbar,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
        ) { data ->
            Snackbar(
                data,
                containerColor = BrandSurface,
                contentColor = OnBrand,
                shape = RoundedCornerShape(16.dp),
            )
        }
    }
    if (showPromptSheet) {
        AiAttachmentSheet(
            prompts = if (composerPhoto == null) AiQuickPromptRules.initialPrompts() else emptyList(),
            hasExistingPhoto = composerPhoto != null,
            onDismiss = { showPromptSheet = false },
            onPhotoClick = { kind ->
                showPromptSheet = false
                launchPhotoPicker(kind)
            },
            onPrompt = { task, prompt ->
                composerExpanded = false
                showPromptSheet = false
                vm.sendInsightTask(task, contextInput, insightInput, promptText = prompt)
            },
        )
    }
    if (confirmClearChat) {
        AlertDialog(
            onDismissRequest = { confirmClearChat = false },
            containerColor = Paper,
            title = { Text("清空聊天记录？", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "只删除这台手机里的 AI 对话，不影响饮食、体重等健康记录和我的菜品。",
                    color = InkSoft,
                    style = AppText.Body,
                )
            },
            confirmButton = {
                DangerCompactButton("确认清空", {
                    confirmClearChat = false
                    vm.clearChat()
                })
            },
            dismissButton = {
                CompactButton("取消", { confirmClearChat = false })
            },
        )
    }
    confirmDeleteMessage?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDeleteMessage = null },
            containerColor = Paper,
            title = { Text("删除这条聊天记录？", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (entry.applied) {
                        "这条消息对应的健康记录已经写入。删除只移除聊天消息，不会删除健康记录或我的菜品，删除后将无法从这里撤销。"
                    } else {
                        "只删除这条聊天消息，不会影响健康记录、我的菜品或 AI 设置，删除后无法恢复。"
                    },
                    color = InkSoft,
                    style = AppText.Body,
                )
            },
            confirmButton = {
                DangerCompactButton("确认删除", {
                    confirmDeleteMessage = null
                    vm.deleteMessage(entry)
                })
            },
            dismissButton = {
                CompactButton("取消", { confirmDeleteMessage = null })
            },
        )
    }
    viewedPhoto?.let { preview ->
        AiPhotoViewerDialog(preview = preview, onDismiss = { viewedPhoto = null })
    }
}

@Composable
internal fun AiSentPhotoThumbnail(
    preview: ImageBitmap,
    onClick: () -> Unit,
) {
    Image(
        bitmap = preview,
        contentDescription = stringResource(R.string.ai_photo_sent_view_cd),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .width(172.dp)
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
internal fun AiPhotoViewerDialog(
    preview: ImageBitmap,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
            )
            Image(
                bitmap = preview,
                contentDescription = stringResource(R.string.ai_photo_sent_cd),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 64.dp),
            )
            IconCircleButton(
                glyph = AppGlyph.CLOSE,
                label = stringResource(R.string.ai_photo_viewer_close),
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AiMessageLongPressSurface(
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hapticFeedback = LocalHapticFeedback.current
    Box(
        modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = null,
                role = Role.Button,
                onLongClickLabel = "复制或删除消息",
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuExpanded = true
                },
                onClick = {},
            )
            .semantics { contentDescription = "长按可复制或删除消息" },
    ) {
        content()
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = Paper,
        ) {
            DropdownMenuItem(
                text = { Text("复制", color = Ink, style = AppText.Body) },
                onClick = {
                    menuExpanded = false
                    onCopy()
                },
            )
            DropdownMenuItem(
                text = { Text("删除", color = Danger, style = AppText.Body) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
internal fun AiLocalAnalysisPromptCard(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    Row(
        Modifier.fillMaxWidth().padding(start = 36.dp),
        verticalAlignment = Alignment.Top,
    ) {
        SoftCard(
            Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 5.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
            color = AccentSoft,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                "要结合本机记录继续分析吗？",
                color = Ink,
                style = AppText.Subtitle,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "AI 已说明需要更多本机信息。只有你确认后，才会把最近饮食、饮水、运动、体重或计划摘要发给当前服务商；不会发送筛查答案、备注或完整数据库。",
                color = InkSoft,
                style = AppText.Body,
            )
            Spacer(Modifier.height(10.dp))
            if (largeText) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactButton("发送摘要并分析", onConfirm, filled = true, fillWidth = true)
                    CompactButton("先不发送", onDismiss, fillWidth = true)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactButton("先不发送", onDismiss, Modifier.weight(1f), fillWidth = true)
                    CompactButton("发送摘要并分析", onConfirm, Modifier.weight(1f), filled = true, fillWidth = true)
                }
            }
        }
    }
}

@Composable
private fun AiAssistantCard(
    entry: AiChatEntry,
    s: com.joont.loseweight.ui.AppUiState,
    foods: List<LocalFoodSnapshot>,
    localFoodIndex: AiLocalFoodIndex,
    applying: Boolean,
    undoing: Boolean,
    mutationBusy: Boolean,
    savingDish: Boolean,
    preparingDraft: Boolean,
    onDraftFocusChanged: (Boolean) -> Unit,
    onRetryNutrition: () -> Unit,
    avoidedFoodIds: Set<String>,
    vm: AiAssistantViewModel,
) {
    var confirmUndo by remember(entry.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        AiMark(size = 28.dp)
        Spacer(Modifier.width(8.dp))
        val shape = RoundedCornerShape(topStart = 5.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
        val isAppliedRecord = entry.applied && entry.envelope?.kind == AiResponseKind.RECORD_DRAFTS
        val cardPadding = if (isAppliedRecord) {
            PaddingValues(start = 14.dp, top = 11.dp, end = 14.dp, bottom = 4.dp)
        } else {
            PaddingValues(horizontal = 14.dp, vertical = 11.dp)
        }
        SoftCard(Modifier.weight(1f), shape = shape, contentPadding = cardPadding) {
            if (entry.text.isNotBlank()) {
                AiMarkdownText(entry.text, color = Ink, style = AppText.Body.copy(fontSize = 14.sp, lineHeight = 21.sp))
            }
            val envelope = entry.envelope ?: return@SoftCard
            when (envelope.kind) {
            AiResponseKind.RECORD_DRAFTS -> {
                val localMatches = remember(entry.id, localFoodIndex) {
                    envelope.drafts.map { draft ->
                        if (draft is FoodDraft && draft.photoOrigin == null) localFoodIndex.match(draft.name) else null
                    }
                }
                val editedDrafts = remember(entry.id) {
                    mutableStateListOf<AiRecordDraft>().apply {
                        addAll(envelope.drafts.mapIndexed { index, draft ->
                            if (draft is FoodDraft && draft.grams == null) {
                                val local = localMatches[index]
                                draft.copy(
                                    grams = local?.defaultPortionGrams
                                        ?: defaultFoodGrams(entry.text, draft).toDoubleOrNull(),
                                )
                            } else {
                                draft
                            }
                        })
                    }
                }
                val preparedDrafts = editedDrafts.mapIndexed { index, draft ->
                    if (draft is FoodDraft && draft.photoOrigin == null && draft.matchedFoodId.isNullOrBlank()) {
                        localMatches[index]?.let { local ->
                            draft.copy(matchedFoodId = local.id)
                        } ?: draft
                    } else {
                        draft
                    }
                }
                val missingFields = preparedDrafts.any { !it.isReadyToApply(s.today) }
                val missingNutrition = preparedDrafts.filterIsInstance<FoodDraft>().any {
                    it.photoOrigin == null && it.matchedFoodId.isNullOrBlank() && !it.hasCompleteNutrition()
                }
                Spacer(Modifier.height(10.dp))
                if (entry.applied) {
                    editedDrafts.forEach { draft ->
                        Text(
                            describeDraft(draft, s.today),
                            color = InkSoft,
                            style = AppText.Label,
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                } else {
                    AiDraftEditorList(editedDrafts, localMatches, s.today, onDraftFocusChanged) { index, draft ->
                        val previous = editedDrafts[index]
                        editedDrafts[index] = if (draft is FoodDraft && previous is FoodDraft) {
                            applyPhotoDraftEdit(
                                previous = previous,
                                updated = draft,
                                source = envelope.drafts.getOrNull(index) as? FoodDraft,
                            )
                        } else {
                            draft
                        }
                    }
                }
                Spacer(Modifier.height(if (entry.applied) 12.dp else 8.dp))
                if (entry.applied) {
                    val unmatchedFoodCount = preparedDrafts.filterIsInstance<FoodDraft>().count {
                        it.matchedFoodId.isNullOrBlank()
                    }
                    if (unmatchedFoodCount > 0 && !entry.menuAdded) {
                        CompactButton(
                            text = "加入我的菜品",
                            onClick = { vm.saveRecordedFoodsToMenu(entry.id, envelope.copy(drafts = preparedDrafts)) },
                            filled = true,
                            enabled = !mutationBusy,
                            fillWidth = true,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    AiAppliedRecordFooter(
                        recordedCount = preparedDrafts.size,
                        savedCount = unmatchedFoodCount.takeIf { entry.menuAdded && it > 0 },
                        undoing = undoing,
                        enabled = !mutationBusy,
                        onUndo = { confirmUndo = true },
                    )
                } else {
                    if (missingNutrition) {
                        Text("AI 没有返回完整营养值，本次不会写入记录。", color = Danger, style = AppText.Caption)
                        Spacer(Modifier.height(6.dp))
                        CompactButton(
                            "让 AI 重新估算",
                            onRetryNutrition,
                            enabled = !mutationBusy,
                            filled = true,
                            fillWidth = true,
                        )
                    } else {
                        CompactButton(
                            when {
                                applying -> "正在保存 ${editedDrafts.size} 条…"
                                missingFields -> "补全内容后确认"
                                else -> "确认记录 ${editedDrafts.size} 条"
                            },
                            { vm.confirmDraft(entry, s.today, envelope.copy(drafts = preparedDrafts)) },
                            enabled = !missingFields && !mutationBusy,
                            filled = true,
                            fillWidth = true,
                        )
                    }
                }
                if (confirmUndo) {
                    AiUndoConfirmDialog(
                        drafts = preparedDrafts,
                        includesMenu = entry.menuAdded,
                        onDismiss = { confirmUndo = false },
                        onConfirm = {
                            confirmUndo = false
                            vm.undoDraft(entry)
                        },
                    )
                }
            }
            AiResponseKind.DISH_ESTIMATE -> {
                val dish = envelope.dish ?: return@SoftCard
                val resolution = vm.resolveDish(entry, foods)
                Spacer(Modifier.height(10.dp))
                if (resolution == null) {
                    Text("无法可靠拆解这道菜的配料，请补充份量或改为手动记录。", color = Danger, style = AppText.Caption)
                } else {
                    var meal by remember(entry.id) {
                        mutableStateOf(
                            MealType.fromAiValue(dish.meal)
                                ?: MealSuggestionRules.mealForHour(java.time.LocalTime.now().hour),
                        )
                    }
                    var mealMenu by remember(entry.id) { mutableStateOf(false) }
                    var gramsText by remember(entry.id) { mutableStateOf(formatDraftNumber(resolution.servingGrams)) }
                    val grams = gramsText.toDoubleOrNull()
                    val scaled = grams?.let { DishNutritionResolver.scale(resolution, it) }
                    Text(
                        "${(scaled ?: resolution).dishName} · ${(scaled ?: resolution).servingLabel ?: "1 份"}",
                        color = Ink,
                        style = AppText.Subtitle,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(.42f)) {
                            CompactButton(
                                meal.label,
                                { mealMenu = true },
                                Modifier.fillMaxWidth(),
                                compact = true,
                                fillWidth = true,
                            )
                            DropdownMenu(expanded = mealMenu, onDismissRequest = { mealMenu = false }, containerColor = Paper) {
                                MealType.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label, color = if (option == meal) Amber else Ink, style = AppText.Body) },
                                        onClick = {
                                            mealMenu = false
                                            meal = option
                                        },
                                    )
                                }
                            }
                        }
                        CompactField(
                            "克数",
                            gramsText,
                            { value -> gramsText = value.filter { it.isDigit() || it == '.' }.take(7) },
                            Modifier.weight(.58f),
                            placeholder = "1–2000 g",
                            keyboardType = KeyboardType.Decimal,
                            onFocusChanged = onDraftFocusChanged,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    if (scaled != null) {
                        Text(
                            "AI 估算范围 ${scaled.kcalMin.toInt()}–${scaled.kcalMax.toInt()} kcal；按 ${scaled.total.kcal} kcal 记录",
                            color = Amber,
                            style = AppText.Label,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "蛋白质 ${scaled.total.proteinG} g · 脂肪 ${scaled.total.fatG} g · 碳水 ${scaled.total.carbsG} g",
                            color = Muted,
                            style = AppText.Caption,
                        )
                    } else {
                        Text("克数需要填写 1–2000 g", color = Danger, style = AppText.Caption)
                    }
                    resolution.assumptions.forEach { Text("假设：$it", color = Muted, style = AppText.Caption) }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactButton(
                            "记这一份",
                            {
                                scaled?.let { vm.confirmDraft(entry, s.today, it.toFoodDraft(s.today, meal)) }
                            },
                            Modifier.weight(1f),
                            filled = true,
                            enabled = scaled != null && !mutationBusy,
                            fillWidth = true,
                        )
                        CompactButton(
                            if (savingDish) "正在保存…" else "保存为我的菜品",
                            { scaled?.let { vm.saveDish(it) } },
                            Modifier.weight(1f),
                            enabled = scaled != null && !mutationBusy,
                            fillWidth = true,
                        )
                    }
                }
            }
            AiResponseKind.INSIGHT -> {
                val insight = envelope.insight ?: return@SoftCard
                val avoidedCandidates = avoidedCandidateIds(
                    entry.foodCandidates?.foodIdsByCandidateId.orEmpty(),
                    avoidedFoodIds,
                )
                Spacer(Modifier.height(10.dp))
                AiInsightCard(
                    insight = insight,
                    evidence = entry.evidence,
                    candidates = entry.foodCandidates?.publicCandidates.orEmpty(),
                    avoidedCandidateIds = avoidedCandidates,
                    onPrepareDraft = { candidateId -> vm.prepareInlineDraft(entry, candidateId, s.today) },
                    onAvoidFood = { candidateId -> vm.avoidInsightFood(entry, candidateId) },
                )
            }
            AiResponseKind.PHOTO_NUTRITION -> {
                val photo = envelope.photo ?: return@SoftCard
                Spacer(Modifier.height(10.dp))
                AiPhotoResultCard(
                    payload = photo,
                    onPrepareDraft = { vm.preparePhotoDraft(entry, s.today) },
                    preparingDraft = preparingDraft,
                )
            }
            else -> Unit
            }
            if (envelope.kind != AiResponseKind.INSIGHT) {
                val candidates = entry.foodCandidates?.publicCandidates.orEmpty()
                if (candidates.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.ai_food_candidates_title),
                        color = InkSoft,
                        style = AppText.Label,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(R.string.ai_food_candidates_hint),
                        color = Muted,
                        style = AppText.Caption,
                    )
                    candidates.forEachIndexed { index, candidate ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = if (index == 0) 6.dp else 0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${candidate.name} · ${candidate.portionLabel}",
                                    color = Ink,
                                    style = AppText.Body,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "${candidate.grams.toInt()} g · ${candidate.kcal} kcal · 蛋白质 ${candidate.proteinG} g",
                                    color = Muted,
                                    style = AppText.Caption,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.heightIn(min = Dimens.TouchMin).clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !preparingDraft, role = Role.Button) {
                                        vm.prepareInlineDraft(entry, candidate.candidateId, s.today)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    stringResource(
                                        if (preparingDraft) {
                                            R.string.ai_food_candidates_preparing
                                        } else {
                                            R.string.ai_candidate_prepare
                                        },
                                    ),
                                    color = if (preparingDraft) Muted else Amber,
                                    style = AppText.Label,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (index != candidates.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AiAppliedRecordFooter(
    recordedCount: Int,
    savedCount: Int?,
    undoing: Boolean,
    enabled: Boolean,
    onUndo: () -> Unit,
) {
    val status = if (savedCount != null) {
        "已记录 $recordedCount 条 · 已保存 $savedCount 条"
    } else {
        "已记录 $recordedCount 条"
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            status,
            color = InkSoft,
            style = AppText.Label,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        CompactButton(
            if (undoing) "正在撤销…" else "撤销",
            onUndo,
            compact = true,
            enabled = enabled,
        )
    }
}

@Composable
private fun AiUndoConfirmDialog(
    drafts: List<AiRecordDraft>,
    includesMenu: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        title = { Text("撤销这次 AI 记录？", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("将撤销以下内容：", color = InkSoft, style = AppText.Body)
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    drafts.forEach { draft ->
                        Text("• ${describeUndoDraft(draft)}", color = Ink, style = AppText.Body)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (includesMenu) "撤销后会同时移除本次加入的菜品，且无法恢复。" else "撤销后无法恢复。",
                    color = Danger,
                    style = AppText.Caption,
                )
            }
        },
        confirmButton = { DangerCompactButton("确认撤销", onConfirm) },
        dismissButton = { CompactButton("先留着", onDismiss) },
    )
}

internal fun applyPhotoDraftEdit(previous: FoodDraft, updated: FoodDraft, source: FoodDraft?): FoodDraft {
    if (updated.photoOrigin == null || updated.grams == previous.grams) return updated
    val newGrams = updated.grams?.takeIf { it.isFinite() && it in 1.0..2000.0 } ?: return updated
    val previousGrams = previous.grams?.takeIf { it.isFinite() && it in 1.0..2000.0 }
    val sourceGrams = source?.grams?.takeIf { it.isFinite() && it in 1.0..2000.0 }
    // 克数被清空后，previous 里的营养值仍停留在上一次有效克数上；
    // 此时必须回到原始标签值缩放，否则会把已经缩放过一次的营养再缩一遍。
    val base = if (previousGrams != null) previous else source ?: return updated
    val baseGrams = if (previousGrams != null) previousGrams else sourceGrams ?: return updated
    val ratio = newGrams / baseGrams
    return updated.copy(
        kcal = base.kcal?.times(ratio),
        proteinG = base.proteinG?.times(ratio),
        fatG = base.fatG?.times(ratio),
        carbsG = base.carbsG?.times(ratio),
    )
}

@Composable
private fun AiDraftEditorList(
    drafts: List<AiRecordDraft>,
    localMatches: List<LocalFoodSnapshot?>,
    today: LocalDate,
    onDraftFocusChanged: (Boolean) -> Unit,
    onChange: (Int, AiRecordDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        drafts.forEachIndexed { index, draft ->
            AiDraftEditorRow(
                draft,
                localMatches.getOrNull(index),
                today,
                onDraftFocusChanged,
                onChange = { onChange(index, it) },
            )
        }
    }
}

@Composable
internal fun AiDraftEditorRow(
    draft: AiRecordDraft,
    localFood: LocalFoodSnapshot?,
    today: LocalDate,
    onDraftFocusChanged: (Boolean) -> Unit,
    onChange: (AiRecordDraft) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Bg).border(1.dp, Line, shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val parsedDate = AiDraftDateRules.parse(draft.date, today)
        var dateMenu by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("记录日期", color = Muted, style = AppText.Caption)
            Spacer(Modifier.weight(1f))
            Box {
                CompactButton(
                    parsedDate?.let { "${AiDraftDateRules.label(it, today)} · ${it.monthValue}月${it.dayOfMonth}日" }
                        ?: "日期待调整",
                    { dateMenu = true },
                    compact = true,
                )
                DropdownMenu(expanded = dateMenu, onDismissRequest = { dateMenu = false }, containerColor = Paper) {
                    AiDraftDateRules.allowedDates(today).forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${AiDraftDateRules.label(option, today)} · ${option.monthValue}月${option.dayOfMonth}日",
                                    color = if (option == parsedDate) Amber else Ink,
                                    style = AppText.Body,
                                )
                            },
                            onClick = {
                                dateMenu = false
                                onChange(draft.withDate(option.toString()))
                            },
                        )
                    }
                }
            }
        }
        if (parsedDate == null) {
            Text(
                "AI 给出的日期「${draft.date ?: "未填写"}」不在可选范围，请选择今天、昨天或前天。",
                color = Danger,
                style = AppText.Caption,
            )
        }
        when (draft) {
            is FoodDraft -> {
                var gramsText by remember { mutableStateOf(draft.grams?.let(::formatDraftNumber).orEmpty()) }
                var mealMenu by remember { mutableStateOf(false) }
                val meal = MealType.fromAiValue(draft.meal)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(AppGlyph.MEAL, Amber, Modifier.size(18.dp), 1.8.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                localFood != null -> "饮食 · 本机数据库"
                                draft.photoOrigin == MeasureOrigin.LABEL -> "饮食 · 标签读数"
                                draft.photoOrigin == MeasureOrigin.ESTIMATE -> "饮食 · 模型估算"
                                draft.photoOrigin == MeasureOrigin.USER_INPUT -> "饮食 · 手动补填"
                                else -> "饮食 · AI估算"
                            },
                            color = if (localFood != null || draft.photoOrigin == MeasureOrigin.LABEL) Success else Muted,
                            style = AppText.Caption,
                        )
                        Text(draft.name, color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Box {
                        CompactButton(meal?.label ?: "餐次", { mealMenu = true }, compact = true)
                        DropdownMenu(expanded = mealMenu, onDismissRequest = { mealMenu = false }, containerColor = Paper) {
                            MealType.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label, color = if (option == meal) Amber else Ink, style = AppText.Body) },
                                    onClick = {
                                        mealMenu = false
                                        onChange(draft.copy(meal = option.name))
                                    },
                                )
                            }
                        }
                    }
                }
                if (draft.photoOrigin != null) {
                    CompactField(
                        "食物名称",
                        if (draft.name == AiPhotoMealDraftFactory.UNCONFIRMED_NAME) "" else draft.name,
                        { value ->
                            onChange(draft.copy(name = value.take(StoredRecordLimits.MAX_FOOD_NAME)))
                        },
                        Modifier.fillMaxWidth(),
                        placeholder = "请填写食物名称",
                        onFocusChanged = onDraftFocusChanged,
                    )
                }
                CompactField(
                    "克数",
                    gramsText,
                    { value ->
                        gramsText = value.filter { it.isDigit() || it == '.' }.take(7)
                        onChange(draft.copy(grams = gramsText.toDoubleOrNull()))
                    },
                    Modifier.fillMaxWidth(),
                    placeholder = "估算克数",
                    keyboardType = KeyboardType.Decimal,
                    onFocusChanged = onDraftFocusChanged,
                )
                val localNutrition = localFood?.let { food ->
                    draft.grams?.takeIf { it in 1.0..2000.0 }?.let { grams ->
                        NutritionCalculator.forEntry(
                            food.kcalPer100g, food.proteinPer100g, food.fatPer100g, food.carbsPer100g, grams,
                        )
                    }
                }
                if (localNutrition != null) {
                    Text(
                        "本机数据 · ${localNutrition.kcal} kcal · 蛋白 ${formatDraftNumber(localNutrition.proteinG)} g · 脂肪 ${formatDraftNumber(localNutrition.fatG)} g · 碳水 ${formatDraftNumber(localNutrition.carbsG)} g",
                        color = Muted,
                        style = AppText.Caption,
                    )
                } else if (draft.photoOrigin != null) {
                    PhotoNutritionDraftFields(draft, onChange, onDraftFocusChanged)
                    draft.assumptions.firstOrNull { it.contains("毫升") }?.let {
                        Text(it, color = Muted, style = AppText.Caption)
                    }
                    if (!hasUsableFoodName(draft.name)) {
                        Text("请填写食物名称后再确认。", color = Muted, style = AppText.Caption)
                    }
                    if (!draft.hasCompleteNutrition() || draft.grams == null) {
                        Text("识别结果不完整，请补全缺失项后再确认。", color = Muted, style = AppText.Caption)
                    }
                } else if (listOf(draft.kcal, draft.proteinG, draft.fatG, draft.carbsG).all { it != null }) {
                    Text(
                        listOfNotNull(
                            draft.kcal?.let { "${it.roundToInt()} kcal" },
                            draft.proteinG?.let { "蛋白 ${formatDraftNumber(it)} g" },
                            draft.fatG?.let { "脂肪 ${formatDraftNumber(it)} g" },
                            draft.carbsG?.let { "碳水 ${formatDraftNumber(it)} g" },
                        ).joinToString(" · "),
                        color = Muted,
                        style = AppText.Caption,
                    )
                } else {
                    Text("缺少热量、蛋白质、脂肪或碳水估算。", color = Danger, style = AppText.Caption)
                }
            }
            is WeightDraft -> {
                var valueText by remember { mutableStateOf(formatDraftNumber(draft.kg)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(AppGlyph.SCALE, Amber, Modifier.size(18.dp), 1.8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("体重", color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold)
                }
                CompactField(
                    "kg",
                    valueText,
                    { value ->
                        valueText = value.filter { it.isDigit() || it == '.' }.take(6)
                        onChange(draft.copy(kg = valueText.toDoubleOrNull() ?: 0.0))
                    },
                    Modifier.fillMaxWidth(),
                    placeholder = "公斤",
                    keyboardType = KeyboardType.Decimal,
                    onFocusChanged = onDraftFocusChanged,
                )
            }
            is WaterDraft -> {
                var valueText by remember { mutableStateOf(draft.ml.toString()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(AppGlyph.DROP, Amber, Modifier.size(18.dp), 1.8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("饮水", color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold)
                }
                CompactField(
                    "ml",
                    valueText,
                    { value ->
                        valueText = value.filter(Char::isDigit).take(4)
                        onChange(draft.copy(ml = valueText.toIntOrNull() ?: 0))
                    },
                    Modifier.fillMaxWidth(),
                    placeholder = "毫升",
                    keyboardType = KeyboardType.Number,
                    onFocusChanged = onDraftFocusChanged,
                )
            }
            is ExerciseDraft -> {
                var valueText by remember { mutableStateOf(draft.durationMin.toString()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(AppGlyph.EXERCISE, Amber, Modifier.size(18.dp), 1.8.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("运动", color = Muted, style = AppText.Caption)
                        Text(draft.name, color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                CompactField(
                    "分钟",
                    valueText,
                    { value ->
                        valueText = value.filter(Char::isDigit).take(4)
                        onChange(draft.copy(durationMin = valueText.toIntOrNull() ?: 0))
                    },
                    Modifier.fillMaxWidth(),
                    placeholder = "时长",
                    keyboardType = KeyboardType.Number,
                    onFocusChanged = onDraftFocusChanged,
                )
            }
        }
    }
}

@Composable
private fun PhotoNutritionDraftFields(
    draft: FoodDraft,
    onChange: (FoodDraft) -> Unit,
    onDraftFocusChanged: (Boolean) -> Unit,
) {
    var kcalText by remember(draft.grams) { mutableStateOf(draft.kcal?.let(::formatDraftNumber).orEmpty()) }
    var proteinText by remember(draft.grams) { mutableStateOf(draft.proteinG?.let(::formatDraftNumber).orEmpty()) }
    var fatText by remember(draft.grams) { mutableStateOf(draft.fatG?.let(::formatDraftNumber).orEmpty()) }
    var carbsText by remember(draft.grams) { mutableStateOf(draft.carbsG?.let(::formatDraftNumber).orEmpty()) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactField(
            "热量",
            kcalText,
            { value ->
                kcalText = value.filter { it.isDigit() || it == '.' }.take(7)
                onChange(draft.copy(kcal = kcalText.toDoubleOrNull()))
            },
            Modifier.weight(1f),
            placeholder = "kcal",
            keyboardType = KeyboardType.Decimal,
            onFocusChanged = onDraftFocusChanged,
        )
        CompactField(
            "蛋白质",
            proteinText,
            { value ->
                proteinText = value.filter { it.isDigit() || it == '.' }.take(7)
                onChange(draft.copy(proteinG = proteinText.toDoubleOrNull()))
            },
            Modifier.weight(1f),
            placeholder = "g",
            keyboardType = KeyboardType.Decimal,
            onFocusChanged = onDraftFocusChanged,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactField(
            "脂肪",
            fatText,
            { value ->
                fatText = value.filter { it.isDigit() || it == '.' }.take(7)
                onChange(draft.copy(fatG = fatText.toDoubleOrNull()))
            },
            Modifier.weight(1f),
            placeholder = "g",
            keyboardType = KeyboardType.Decimal,
            onFocusChanged = onDraftFocusChanged,
        )
        CompactField(
            "碳水",
            carbsText,
            { value ->
                carbsText = value.filter { it.isDigit() || it == '.' }.take(7)
                onChange(draft.copy(carbsG = carbsText.toDoubleOrNull()))
            },
            Modifier.weight(1f),
            placeholder = "g",
            keyboardType = KeyboardType.Decimal,
            onFocusChanged = onDraftFocusChanged,
        )
    }
}

private fun AiRecordDraft.withDate(date: String): AiRecordDraft = when (this) {
    is FoodDraft -> copy(date = date)
    is WeightDraft -> copy(date = date)
    is WaterDraft -> copy(date = date)
    is ExerciseDraft -> copy(date = date)
}

internal fun AiRecordDraft.isReadyToApply(today: LocalDate): Boolean {
    if (AiDraftDateRules.parse(date, today) == null) return false
    return when (this) {
    is FoodDraft -> {
        val localMatch = !matchedFoodId.isNullOrBlank()
        MealType.fromAiValue(meal) != null &&
            (localMatch || hasUsableFoodName(name)) &&
            grams != null && grams in 1.0..2000.0 &&
            (localMatch || hasCompleteNutrition())
    }
    is WeightDraft -> kg.isFinite() && kg in 20.0..300.0
    is WaterDraft -> ml in 50..1000
    is ExerciseDraft -> name.isNotBlank() && durationMin in 1..1440 &&
        (manualKcal == null || manualKcal in 1..3000)
    }
}

private fun hasUsableFoodName(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed != AiPhotoMealDraftFactory.UNCONFIRMED_NAME && StoredRecordLimits.isValidFoodName(trimmed)
}

private fun FoodDraft.hasCompleteNutrition(): Boolean =
    kcal != null && kcal.isFinite() && kcal in 0.0..5000.0 &&
        proteinG != null && proteinG.isFinite() && proteinG in 0.0..1000.0 &&
        fatG != null && fatG.isFinite() && fatG in 0.0..1000.0 &&
        carbsG != null && carbsG.isFinite() && carbsG in 0.0..1000.0

private fun formatDraftNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

private fun DishResolution.toFoodDraft(today: LocalDate, meal: MealType): AiEnvelope {
    val resolution = this
    return AiEnvelope(
        kind = AiResponseKind.RECORD_DRAFTS,
        text = "确认记录这道菜",
        drafts = listOf(
            FoodDraft(
                date = today.toString(),
                meal = meal.name,
                name = resolution.dishName,
                grams = resolution.servingGrams,
                kcal = resolution.total.kcal.toDouble(),
                proteinG = resolution.total.proteinG,
                fatG = resolution.total.fatG,
                carbsG = resolution.total.carbsG,
                matchedFoodId = resolution.components.singleOrNull()
                    ?.takeIf { resolution.sourceSummary == setOf(com.joont.loseweight.domain.ai.NutritionSource.LOCAL_DATABASE) }
                    ?.foodId,
                assumptions = resolution.assumptions,
            ),
        ),
    )
}

private fun photoKindFromName(name: String?): PhotoKind? = when (name) {
    PhotoKind.NUTRITION_LABEL.name -> PhotoKind.NUTRITION_LABEL
    PhotoKind.DISH_PHOTO.name -> PhotoKind.DISH_PHOTO
    else -> null
}

internal fun aiMessageCopyText(entry: AiChatEntry, today: LocalDate): String {
    val parts = mutableListOf<String>()
    entry.text.trim().takeIf(String::isNotBlank)?.let(parts::add)
    val envelope = entry.envelope
    when (envelope?.kind) {
        AiResponseKind.RECORD_DRAFTS -> envelope.drafts.forEach { parts += describeDraft(it, today) }
        AiResponseKind.DISH_ESTIMATE -> envelope.dish?.let { dish ->
            parts += listOfNotNull(dish.name, dish.servingLabel).joinToString(" · ")
        }
        AiResponseKind.INSIGHT -> envelope.insight?.let { insight ->
            (listOf(insight.primary) + insight.alternatives).forEach { suggestion ->
                val body = AiMarkdownFormatter.format(suggestion.bodyMarkdown).text
                parts += listOf(suggestion.title, body)
                    .filter(String::isNotBlank)
                    .joinToString("\n")
            }
        }
        AiResponseKind.PHOTO_NUTRITION -> envelope.photo?.let { photo ->
            parts += describePhotoForCopy(photo)
        }
        else -> Unit
    }
    return parts.map(String::trim).filter(String::isNotBlank).distinct().joinToString("\n\n")
}

internal fun describePhotoForCopy(payload: PhotoNutritionPayload): String {
    val isLabel = payload.kind == PhotoKind.NUTRITION_LABEL
    val names = (payload.names.map { it.text.trim() } + payload.candidateNames.map { it.text.trim() })
        .filter { it.isNotEmpty() }.distinct()
    val lines = mutableListOf<String>()
    lines += "${if (isLabel) "配料表读取" else "实物估算"} · ${names.joinToString(" / ").ifEmpty { "未确认名称" }}"
    val grams = payload.totalGrams
    val gramsText = if (grams == null) {
        null
    } else {
        val low = copyPhotoAmount(grams.low, !isLabel)
        val high = copyPhotoAmount(grams.high, !isLabel)
        if (low == high) "$low 克" else "$low–$high 克"
    }
    val volume = payload.totalVolumeMl
    val volumeText = if (volume == null) {
        null
    } else {
        val low = copyPhotoAmount(volume.low, !isLabel)
        val high = copyPhotoAmount(volume.high, !isLabel)
        if (low == high) "$low 毫升" else "$low–$high 毫升"
    }
    val shown = payload.reading?.shownPortion?.description?.trim().orEmpty()
    val portion = when {
        payload.userGrams != null && gramsText != null -> "按 $gramsText 换算"
        payload.userVolumeMl != null && volumeText != null -> "按 $volumeText 换算"
        isLabel && shown.isNotEmpty() -> shown
        isLabel && volumeText != null -> "标签标示的份量（$volumeText）"
        isLabel && gramsText != null -> "标签标示的份量（$gramsText）"
        isLabel -> "标签标示的份量"
        shown.isNotEmpty() && gramsText != null -> "$shown · $gramsText"
        gramsText != null -> "图中这一份 · $gramsText"
        shown.isNotEmpty() -> shown
        else -> "图中这一份"
    }
    lines += "份量：$portion"
    val total = payload.total
    val missing = if (isLabel) "标签未显示" else "未能估算"
    fun addNutrient(label: String, range: NumericRange?, unit: String) {
        if (range == null) {
            lines += "$label：$missing"
            return
        }
        val estimate = range.origin == MeasureOrigin.ESTIMATE
        val low = copyPhotoAmount(range.low, estimate)
        val high = copyPhotoAmount(range.high, estimate)
        val value = if (low == high) {
            if (estimate) "约 $low $unit" else "$low $unit"
        } else {
            "约 $low–$high $unit"
        }
        lines += "$label：$value（${photoCopyOrigin(range.origin)}）"
    }
    addNutrient("热量", total?.kcal, "千卡")
    addNutrient("蛋白质", total?.proteinG, "克")
    addNutrient("脂肪", total?.fatG, "克")
    addNutrient("碳水化合物", total?.carbsG, "克")
    addNutrient("钠", total?.sodiumMg, "毫克")
    val notes = payload.assumptions.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (notes.isNotEmpty()) {
        lines += if (isLabel) "识别与换算说明：" else "估算依据："
        notes.forEach { lines += "· $it" }
    }
    lines += if (isLabel) {
        "数值来自图片中的标签，已把千焦换算为千卡；换算值请以包装原文为准。"
    } else {
        "模型估算不是标签读数，也不是精确值；仅供参考。"
    }
    return lines.joinToString("\n")
}

private fun copyPhotoAmount(value: Double, estimate: Boolean): String {
    if (estimate) return value.roundToInt().toString()
    val rounded = value.roundToInt()
    return if (kotlin.math.abs(value - rounded) < 0.05 || value >= 10) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

private fun photoCopyOrigin(origin: MeasureOrigin): String = when (origin) {
    MeasureOrigin.LABEL -> "标签读数"
    MeasureOrigin.ESTIMATE -> "模型估算"
    MeasureOrigin.USER_INPUT -> "按所填份量换算"
}

private fun describeDraft(draft: AiRecordDraft, today: LocalDate): String {
    val date = AiDraftDateRules.parse(draft.date, today)
    val prefix = date?.let { "${it.monthValue}月${it.dayOfMonth}日 · " } ?: "日期待调整 · "
    return prefix + when (draft) {
        is FoodDraft -> "饮食：${draft.name} ${draft.grams?.let { "${it.toInt()} g" } ?: "份量待确认"}"
        is WeightDraft -> "体重：${draft.kg} kg"
        is WaterDraft -> "饮水：${draft.ml} ml"
        is ExerciseDraft -> "运动：${draft.name} ${draft.durationMin} 分钟"
    }
}

private fun describeUndoDraft(draft: AiRecordDraft): String = when (draft) {
    is FoodDraft -> {
        val meal = MealType.fromAiValue(draft.meal)?.label?.let { "$it · " }.orEmpty()
        val grams = draft.grams?.let { "${formatDraftNumber(it)} g" } ?: "份量未填"
        "饮食：$meal${draft.name} · $grams"
    }
    is WeightDraft -> "体重：${formatDraftNumber(draft.kg)} kg"
    is WaterDraft -> "饮水：${draft.ml} ml"
    is ExerciseDraft -> "运动：${draft.name} · ${draft.durationMin} 分钟"
}

internal fun defaultFoodGrams(entryText: String, draft: FoodDraft): String {
    val range = Regex("""(\d{2,4})\s*[-–—~～至到]\s*(\d{2,4})\s*(?:g|克)""", RegexOption.IGNORE_CASE)
        .find(entryText)
    if (range != null) {
        val first = range.groupValues[1].toIntOrNull()
        val second = range.groupValues[2].toIntOrNull()
        if (first != null && second != null) {
            return ((first + second) / 2.0).roundToInt().coerceIn(1, 2000).toString()
        }
    }
    val single = Regex("""(?:约|大概|估算)?[^\d]{0,8}(\d{2,4})\s*(?:g|克)""", RegexOption.IGNORE_CASE)
        .find(entryText)
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()
    if (single != null) return single.coerceIn(1, 2000).toString()
    val name = draft.name
    return when {
        listOf("面", "粉", "汤").any { it in name } -> "300"
        listOf("饭", "粥").any { it in name } -> "200"
        "蛋" in name -> "60"
        listOf("奶", "豆浆", "饮料", "咖啡").any { it in name } -> "250"
        else -> "200"
    }
}

private fun FoodWithPortions.toSnapshot() = LocalFoodSnapshot(
    id = food.id,
    name = food.name,
    kcalPer100g = food.kcalPer100g,
    proteinPer100g = food.proteinPer100g,
    fatPer100g = food.fatPer100g,
    carbsPer100g = food.carbsPer100g,
    aliases = food.aliases.split("|").map(String::trim).filter(String::isNotBlank),
    defaultPortionLabel = (portions.firstOrNull { it.isDefault } ?: portions.firstOrNull())?.label,
    defaultPortionGrams = (portions.firstOrNull { it.isDefault } ?: portions.firstOrNull())?.grams,
)

@Composable
private fun rememberAiContext(s: com.joont.loseweight.ui.AppUiState): AiHealthContextInput {
    val plan = s.planFor()
    val latest = s.weights.lastOrNull()
    val todayEntries = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val start14 = s.today.minusDays(13).toEpochDay()
    val recentEntries = s.entries.filter { it.loggedEpochDay in start14..s.today.toEpochDay() }
    val recentDietDays = recentEntries.groupBy { it.loggedEpochDay }
    val recentWeights = s.weights.filter { it.epochDay in s.today.minusDays(6).toEpochDay()..s.today.toEpochDay() }
    val recentExercises = s.exercises.filter { it.loggedEpochDay in start14..s.today.toEpochDay() }
    return AiHealthContextInput(
        targetKcal = plan?.targetKcal,
        proteinG = plan?.proteinG,
        fatG = plan?.fatG,
        carbsG = plan?.carbsG,
        currentWeightKg = latest?.weightKg,
        goalWeightKg = s.profile?.currentWeightGoalKg,
        sevenDayChangeKg = if (recentWeights.size >= 2) recentWeights.last().weightKg - recentWeights.first().weightKg else null,
        todayConsumedKcal = todayEntries.sumOf { it.kcal },
        todayProteinG = todayEntries.sumOf { it.proteinG },
        effectiveDietDays14 = recentDietDays.size.takeIf { it > 0 },
        averageIntake14 = if (recentDietDays.isEmpty()) null else {
            recentDietDays.values.sumOf { entries -> entries.sumOf { it.kcal } } / recentDietDays.size
        },
        averageProtein14 = if (recentDietDays.isEmpty()) null else {
            recentDietDays.values.sumOf { entries -> entries.sumOf { it.proteinG } } / recentDietDays.size
        },
        exerciseMinutes14 = recentExercises.sumOf { it.durationMin }.takeIf { recentExercises.isNotEmpty() },
    )
}

@Composable
private fun rememberAiInsightContextInput(
    s: com.joont.loseweight.ui.AppUiState,
    avoidedFoodIds: Set<String>,
    preferences: AiUserPreferences?,
): AiInsightContextInput = remember(
    s.planFor(),
    s.entries,
    s.water,
    s.exercises,
    s.weights,
    s.reviewSession,
    s.reviewDue,
    s.manualOnly,
    s.foods,
    s.favorites,
    s.foodUsage,
    s.prefs.aiFoodCandidatesEnabled,
    avoidedFoodIds,
    preferences,
    s.today,
) {
    val plan = s.planFor()
    val todayFood = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val start14 = s.today.minusDays(13).toEpochDay()
    val recentFood = s.entries.filter { it.loggedEpochDay in start14..s.today.toEpochDay() }
    val todayWater = s.water.filter { it.epochDay == s.today.toEpochDay() }
    val todayExercises = s.exercises.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val recentExercises = s.exercises.filter { it.loggedEpochDay in start14..s.today.toEpochDay() }
    val assessment = plan?.let { activePlan ->
        NutritionAssessmentEvaluator.assess(
            NutritionAssessmentInput(
                evaluationDate = s.today,
                planStartDate = LocalDate.ofEpochDay(activePlan.effectiveFromEpochDay),
                targetKcal = activePlan.targetKcal,
                targetProteinG = activePlan.proteinG,
                targetFatG = activePlan.fatG,
                targetCarbsG = activePlan.carbsG,
                mealLogs = recentFood.map { entry ->
                    NutritionAssessmentMealLog(
                        epochDay = entry.loggedEpochDay,
                        mealType = MealType.entries.firstOrNull { it.name == entry.mealType } ?: MealType.SNACK,
                        kcal = entry.kcal,
                        proteinG = entry.proteinG,
                        fatG = entry.fatG,
                        carbsG = entry.carbsG,
                    )
                },
            ),
        )
    }
    val nextStep = assessment?.let {
        NextStepDecisionEngine.decide(
            assessment = it,
            reviewAdvice = s.reviewSession?.advice,
            safetyBlocked = s.manualOnly,
            exerciseFacts = NextStepExerciseFacts(
                recordedMinutes14 = recentExercises.sumOf { exercise -> exercise.durationMin }
                    .takeIf { recentExercises.isNotEmpty() },
                hasEnoughData = recentExercises.isNotEmpty(),
            ),
            reviewDue = s.reviewDue,
        )
    }
    val meal = MealSuggestionRules.mealForHour(LocalTime.now().hour)
    val usageByFood = s.foodUsage.associateBy { it.foodId }
    fun rankedSourcesFor(mealType: MealType): List<AiFoodCandidateSource> = s.foods.mapNotNull { item ->
        val food = item.food
        if (food.isArchived) return@mapNotNull null
        val portion = item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull()
            ?: return@mapNotNull null
        val aliases = food.aliases.split("|").map(String::trim).filter(String::isNotBlank)
        AiFoodCandidateSource(
            foodId = food.id,
            name = food.name,
            portionLabel = portion.label,
            defaultGrams = portion.grams,
            kcalPer100g = food.kcalPer100g,
            proteinPer100g = food.proteinPer100g,
            fatPer100g = food.fatPer100g,
            carbsPer100g = food.carbsPer100g,
            favorite = food.id in s.favorites,
            mealRank = MealSuggestionRules.commonFoodRank(mealType, food.name, aliases, food.category),
            usageCount = usageByFood[food.id]?.usageCount ?: 0,
        )
    }.sortedWith(
        compareByDescending<AiFoodCandidateSource> { it.favorite }
            .thenByDescending { it.mealRank }
            .thenByDescending { it.usageCount }
            .thenBy { it.name },
    )
    val candidatesByMeal = if (s.prefs.aiFoodCandidatesEnabled) {
        MealType.entries.associateWith { mealType ->
            AiFoodCandidateSelector.select(rankedSourcesFor(mealType), avoidedFoodIds, preferences)
        }
    } else {
        emptyMap()
    }
    AiInsightContextInput(
        plan = plan?.let {
            AiInsightPlanFacts(
                targetKcal = it.targetKcal,
                proteinG = it.proteinG,
                fatG = it.fatG,
                carbsG = it.carbsG,
                startEpochDay = it.effectiveFromEpochDay,
                reviewDue = s.reviewDue,
            )
        },
        today = AiInsightTodayFacts(
            consumedKcal = todayFood.sumOf { it.kcal }.takeIf { todayFood.isNotEmpty() },
            proteinG = todayFood.sumOf { it.proteinG }.takeIf { todayFood.isNotEmpty() },
            recordedMeals = todayFood.mapNotNull { entry ->
                MealType.entries.firstOrNull { it.name == entry.mealType }
            }.toSet(),
            waterMl = todayWater.sumOf { it.amountMl }.takeIf { todayWater.isNotEmpty() },
            exerciseMinutes = todayExercises.sumOf { it.durationMin }.takeIf { todayExercises.isNotEmpty() },
        ),
        weightReadings = s.weights.map { WeightReading(it.epochDay, it.weightKg) },
        review = s.reviewSession?.advice,
        nutritionAssessment = assessment,
        nextStep = nextStep,
        foodCandidates = candidatesByMeal[meal],
        foodCandidatesByMeal = candidatesByMeal,
    )
}

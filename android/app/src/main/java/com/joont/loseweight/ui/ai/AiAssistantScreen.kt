package com.joont.loseweight.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.data.local.FoodWithPortions
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiHealthContextInput
import com.joont.loseweight.domain.ai.AiProviderPreset
import com.joont.loseweight.domain.ai.AiRecordDraft
import com.joont.loseweight.domain.ai.AiResponseKind
import com.joont.loseweight.domain.ai.DishEstimateDraft
import com.joont.loseweight.domain.ai.DishResolution
import com.joont.loseweight.domain.ai.ExerciseDraft
import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.ai.LocalFoodSnapshot
import com.joont.loseweight.domain.ai.WaterDraft
import com.joont.loseweight.domain.ai.WeightDraft
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.rules.MealSuggestionRules
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.CompactButton
import com.joont.loseweight.ui.CompactField
import com.joont.loseweight.ui.DetailPageHeader
import com.joont.loseweight.ui.IconActionButton
import com.joont.loseweight.ui.PrimaryButton
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AppCardPadding
import com.joont.loseweight.ui.theme.AppShapes
import com.joont.loseweight.ui.theme.Bg
import com.joont.loseweight.ui.theme.Dimens
import com.joont.loseweight.ui.theme.Danger
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper
import com.joont.loseweight.ui.theme.Success
import java.time.LocalDate
import java.util.Locale

@Composable
fun AiAssistantScreen(
    s: com.joont.loseweight.ui.AppUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var editingConfig by remember { mutableStateOf(state.baseUrl.isBlank() || state.model.isBlank() || !state.hasKey) }
    BackHandler(onBack = onBack)
    if (editingConfig || !state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
        AiSetupContent(
            state,
            vm,
            onBack,
            onSaved = { editingConfig = false },
            onCancel = {
                if (state.hasKey && state.baseUrl.isNotBlank() && state.model.isNotBlank()) editingConfig = false else onBack()
            },
        )
    } else {
        AiChatContent(s, state, vm, onBack, onEditConfig = { editingConfig = true })
    }
}

@Composable
private fun AiSetupContent(
    state: AiUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
) {
    val initialProvider = remember(state.providerId, state.baseUrl) {
        AiProviderPreset.fromId(state.providerId) ?: AiProviderPreset.fromBaseUrl(state.baseUrl)
    }
    var providerId by remember(state.providerId) { mutableStateOf(initialProvider.id) }
    val provider = AiProviderPreset.fromId(providerId) ?: AiProviderPreset.CUSTOM
    var baseUrl by remember(state.baseUrl, initialProvider.id) {
        mutableStateOf(state.baseUrl.ifBlank { initialProvider.baseUrl })
    }
    var model by remember(state.model) { mutableStateOf(state.model) }
    var key by remember { mutableStateOf("") }
    var scope by remember(state.contextScope) { mutableStateOf(state.contextScope) }
    var menu by remember { mutableStateOf(false) }
    var providerMenu by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val receiverChanged = providerId != state.providerId ||
        baseUrl.trim().trimEnd('/') != state.baseUrl.trimEnd('/')
    val hasUsableKey = key.isNotBlank() || (state.hasKey && !receiverChanged)
    val availableModels = if (receiverChanged) emptyList() else state.models
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = 20.dp),
    ) {
        DetailPageHeader("AI 助手", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("服务商", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactButton(
                        provider.displayName,
                        { providerMenu = true },
                        Modifier.weight(1f),
                        filled = true,
                        fillWidth = true,
                    )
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
                                    if (option != AiProviderPreset.CUSTOM) baseUrl = option.baseUrl
                                    model = ""
                                }
                                providerMenu = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            CompactField(
                "服务地址",
                baseUrl,
                { baseUrl = it },
                Modifier.fillMaxWidth(),
                placeholder = provider.baseUrl.ifBlank { "https://api.example.com/v1" },
                keyboardType = KeyboardType.Uri,
            )
            Spacer(Modifier.height(8.dp))
            CompactField(
                "API Key",
                key,
                { key = it },
                Modifier.fillMaxWidth(),
                placeholder = when {
                    receiverChanged && state.hasKey -> "更换服务商或地址后，请重新输入 Key"
                    state.hasKey -> "已保存；留空则保持不变"
                    else -> "粘贴 API Key"
                },
                keyboardType = KeyboardType.Password,
            )
            if (receiverChanged && state.hasKey) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "旧 Key 不会发送到新的服务地址，请为新接收方重新输入。",
                    color = Amber,
                    style = AppText.Caption,
                )
            }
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
                        scope,
                        key.takeIf(String::isNotBlank),
                    )
                },
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactButton(
                    if (state.loadingModels) "正在获取…" else "获取模型列表",
                    {
                        vm.refreshModels(
                            providerId,
                            baseUrl,
                            model,
                            scope,
                            key.takeIf(String::isNotBlank),
                        )
                    },
                    Modifier.weight(1f),
                    enabled = !state.loadingModels && baseUrl.startsWith("https://") && hasUsableKey,
                    fillWidth = true,
                )
                CompactButton(
                    if (state.testing) "正在测试…" else "测试连接",
                    {
                        vm.testConnection(
                            providerId,
                            baseUrl,
                            model,
                            scope,
                            key.takeIf(String::isNotBlank),
                        )
                    },
                    Modifier.weight(1f),
                    enabled = model.isNotBlank() && hasUsableKey && !state.testing,
                    fillWidth = true,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("随消息提供的本机健康摘要", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactButton(
                    "标准摘要",
                    { scope = AiContextScope.STANDARD.name },
                    Modifier.weight(1f),
                    filled = scope == AiContextScope.STANDARD.name,
                    fillWidth = true,
                )
                CompactButton(
                    "近 14 天摘要",
                    { scope = AiContextScope.DETAILED.name },
                    Modifier.weight(1f),
                    filled = scope == AiContextScope.DETAILED.name,
                    fillWidth = true,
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
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                "保存并开始使用",
                {
                    vm.saveConfiguration(
                        providerId,
                        baseUrl,
                        model,
                        scope,
                        key.takeIf(String::isNotBlank),
                        onSaved = onSaved,
                    )
                },
                enabled = baseUrl.startsWith("https://") && model.isNotBlank() && hasUsableKey,
                trailingArrow = false,
            )
            if (!state.hasKey) {
                Spacer(Modifier.height(8.dp))
                CompactButton("暂不使用，继续手动记录", onCancel, fillWidth = true)
            }
            if (state.hasKey) {
                Spacer(Modifier.height(8.dp))
                CompactButton("清除本机 API Key", { vm.clearKey() }, fillWidth = true)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AiModelDropdownField(
    value: String,
    onValueChange: (String) -> Unit,
    models: List<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(Dimens.FieldHeight).clip(shape).background(Paper)
                .border(1.dp, Line, shape).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("模型", color = Muted, style = AppText.Label, maxLines = 1)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                cursorBrush = SolidColor(Amber),
                singleLine = true,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text("模型 ID", color = Muted, style = AppText.Caption)
                        inner()
                    }
                },
            )
            IconActionButton(
                AppGlyph.CHEVRON_DOWN,
                "展开模型列表",
                { onExpandedChange(true) },
                tint = Muted,
            )
        }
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
                models.forEach { id ->
                    DropdownMenuItem(
                        text = { Text(id, color = if (id == value) Amber else Ink) },
                        onClick = { onSelect(id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChatContent(
    s: com.joont.loseweight.ui.AppUiState,
    state: AiUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
    onEditConfig: () -> Unit,
) {
    val contextInput = rememberAiContext(s)
    val foodSnapshots = remember(s.foods) { s.foods.map { it.toSnapshot() } }
    val providerName = AiProviderPreset.fromId(state.providerId)?.displayName ?: "自定义"
    val includedContext = if (state.contextScope == AiContextScope.DETAILED.name) {
        "目标、体重、今日摄入、近 14 天汇总"
    } else {
        "目标、体重、今日摄入"
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { DetailPageHeader("AI 助手", onBack) }
            CompactButton("设置", onEditConfig)
        }
        Text(
            "发送给 $providerName · ${state.model} · 本机摘要：$includedContext",
            color = Muted,
            style = AppText.Caption,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
        if (state.sending) {
            Text("正在思考…", color = Amber, style = AppText.Label, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        }
        state.error?.let {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = Danger, style = AppText.Caption, modifier = Modifier.weight(1f))
                CompactButton("知道了", vm::dismissBanner)
            }
        }
        state.lastActionMessage?.let {
            Text(it, color = Success, style = AppText.Body, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.messages.isEmpty()) {
                item {
                    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Standard) {
                        Text("可以和 AI 说", color = Ink, style = AppText.Subtitle, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        listOf(
                            "总结我最近 7 天",
                            "下一顿怎么吃",
                            "中午吃了一碗炸酱面、一个煎蛋",
                            "我今天 62.1 kg",
                        ).forEach { suggestion ->
                            Text(
                                "· $suggestion",
                                color = InkSoft,
                                style = AppText.Body,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            items(state.messages, key = { it.id }) { entry ->
                if (entry.role == "user") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        SoftCard(
                            Modifier.fillMaxWidth(.82f),
                            shape = RoundedCornerShape(16.dp),
                            color = AccentSoft,
                            contentPadding = PaddingValues(12.dp),
                        ) { Text(entry.text, color = Ink, style = AppText.Body) }
                    }
                } else {
                    AiAssistantCard(entry, s, foodSnapshots, vm)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactField(
                "和 AI 说说",
                state.input,
                vm::updateInput,
                Modifier.weight(1f),
                placeholder = "比如：午饭吃了一碗炸酱面",
            )
            CompactButton(
                if (state.sending) "等待" else "发送",
                { vm.send(contextInput) },
                enabled = !state.sending && state.input.isNotBlank(),
            )
        }
    }
}

@Composable
private fun AiAssistantCard(
    entry: AiChatEntry,
    s: com.joont.loseweight.ui.AppUiState,
    foods: List<LocalFoodSnapshot>,
    vm: AiAssistantViewModel,
) {
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Standard) {
        Text(entry.text, color = Ink, style = AppText.Body)
        val envelope = entry.envelope ?: return@SoftCard
        when (envelope.kind) {
            AiResponseKind.RECORD_DRAFTS -> {
                Spacer(Modifier.height(10.dp))
                envelope.drafts.forEach { draft ->
                    Text(describeDraft(draft), color = InkSoft, style = AppText.Label, modifier = Modifier.padding(vertical = 3.dp))
                }
                Spacer(Modifier.height(8.dp))
                if (entry.applied) {
                    CompactButton("撤销本次 AI 记录", { vm.undoDraft(entry) }, fillWidth = true)
                } else {
                    CompactButton(
                        "确认记录 ${envelope.drafts.size} 条",
                        { vm.confirmDraft(entry, s.today) },
                        filled = true,
                        fillWidth = true,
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
                    Text(
                        "${resolution.dishName} · ${resolution.servingLabel ?: "1 份"} · 约 ${resolution.servingGrams.toInt()} g",
                        color = Ink,
                        style = AppText.Subtitle,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "AI 估算范围 ${resolution.kcalMin.toInt()}–${resolution.kcalMax.toInt()} kcal；按 ${resolution.total.kcal} kcal 记录",
                        color = Amber,
                        style = AppText.Label,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "蛋白质 ${resolution.total.proteinG} g · 脂肪 ${resolution.total.fatG} g · 碳水 ${resolution.total.carbsG} g",
                        color = Muted,
                        style = AppText.Caption,
                    )
                    resolution.assumptions.forEach { Text("假设：$it", color = Muted, style = AppText.Caption) }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactButton(
                            "记这一份",
                            {
                                vm.confirmDraft(entry, s.today, resolution.toFoodDraft(s.today))
                            },
                            Modifier.weight(1f),
                            filled = true,
                            fillWidth = true,
                        )
                        CompactButton(
                            "保存为我的菜品",
                            { vm.saveDish(resolution) },
                            Modifier.weight(1f),
                            fillWidth = true,
                        )
                    }
                }
            }
            else -> Unit
        }
    }
}

private fun DishResolution.toFoodDraft(today: LocalDate): AiEnvelope {
    val resolution = this
    val meal = MealSuggestionRules.mealForHour(java.time.LocalTime.now().hour)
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
                assumptions = resolution.assumptions,
            ),
        ),
    )
}

private fun describeDraft(draft: AiRecordDraft): String = when (draft) {
    is FoodDraft -> "饮食：${draft.name} ${draft.grams?.let { "${it.toInt()} g" } ?: "份量待确认"}"
    is WeightDraft -> "体重：${draft.kg} kg"
    is WaterDraft -> "饮水：${draft.ml} ml"
    is ExerciseDraft -> "运动：${draft.name} ${draft.durationMin} 分钟"
}

private fun FoodWithPortions.toSnapshot() = LocalFoodSnapshot(
    id = food.id,
    name = food.name,
    kcalPer100g = food.kcalPer100g,
    proteinPer100g = food.proteinPer100g,
    fatPer100g = food.fatPer100g,
    carbsPer100g = food.carbsPer100g,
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


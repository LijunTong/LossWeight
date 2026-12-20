package com.joont.loseweight.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.joont.loseweight.data.local.FoodWithPortions
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiHealthContextInput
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
    LaunchedEffect(state.hasKey, state.baseUrl, state.model) {
        if (state.hasKey && state.baseUrl.isNotBlank() && state.model.isNotBlank()) editingConfig = false
    }
    if (editingConfig || !state.hasKey || state.baseUrl.isBlank() || state.model.isBlank()) {
        AiSetupContent(state, vm, onBack, onCancel = {
            if (state.hasKey && state.baseUrl.isNotBlank() && state.model.isNotBlank()) editingConfig = false else onBack()
        })
    } else {
        AiChatContent(s, state, vm, onBack, onEditConfig = { editingConfig = true })
    }
}

@Composable
private fun AiSetupContent(
    state: AiUiState,
    vm: AiAssistantViewModel,
    onBack: () -> Unit,
    onCancel: () -> Unit,
) {
    var baseUrl by remember(state.baseUrl) { mutableStateOf(state.baseUrl.ifBlank { "https://api.example.com/v1" }) }
    var model by remember(state.model) { mutableStateOf(state.model) }
    var key by remember { mutableStateOf("") }
    var scope by remember(state.contextScope) { mutableStateOf(state.contextScope) }
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = 20.dp),
    ) {
        DetailPageHeader("AI 助手", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("和 AI 一起记录", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "AI 使用你自己提供的 OpenAI-compatible 服务。Key 只在本机加密保存；对话和你勾选的健康摘要会发送给该服务商。",
                color = Muted,
                style = AppText.Body,
            )
            Spacer(Modifier.height(14.dp))
            CompactField("服务地址", baseUrl, { baseUrl = it }, Modifier.fillMaxWidth(), keyboardType = KeyboardType.Uri)
            Spacer(Modifier.height(8.dp))
            CompactField(
                "API Key",
                key,
                { key = it },
                Modifier.fillMaxWidth(),
                placeholder = if (state.hasKey) "已保存；留空则保持不变" else "粘贴 API Key",
                keyboardType = KeyboardType.Password,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    CompactField("模型", model, { model = it }, Modifier.fillMaxWidth(), placeholder = "模型 ID")
                }
                CompactButton("选择模型", { menu = true }, fillWidth = true)
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Paper) {
                    if (state.models.isEmpty()) {
                        DropdownMenuItem(text = { Text("先获取模型列表", color = Muted) }, onClick = { menu = false })
                    } else {
                        state.models.forEach { id ->
                            DropdownMenuItem(
                                text = { Text(id, color = if (id == model) Amber else Ink) },
                                onClick = { model = id; menu = false },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactButton(
                    if (state.loadingModels) "正在获取…" else "获取模型列表",
                    {
                        vm.saveConfiguration(baseUrl, model, scope, key.takeIf(String::isNotBlank))
                        vm.refreshModels()
                    },
                    Modifier.weight(1f),
                    enabled = !state.loadingModels,
                    fillWidth = true,
                )
                CompactButton(
                    if (state.testing) "正在测试…" else "测试连接",
                    {
                        vm.saveConfiguration(baseUrl, model, scope, key.takeIf(String::isNotBlank))
                        vm.testConnection()
                    },
                    Modifier.weight(1f),
                    enabled = model.isNotBlank() && (key.isNotBlank() || state.hasKey) && !state.testing,
                    fillWidth = true,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("发送范围", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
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
                    "详细摘要",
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
                    vm.saveConfiguration(baseUrl, model, scope, key.takeIf(String::isNotBlank))
                },
                enabled = baseUrl.startsWith("https://") && model.isNotBlank() && (key.isNotBlank() || state.hasKey),
                trailingArrow = false,
            )
            Spacer(Modifier.height(8.dp))
            CompactButton("暂不使用，继续手动记录", onCancel, fillWidth = true)
            if (state.hasKey) {
                Spacer(Modifier.height(8.dp))
                CompactButton("清除本机 API Key", { vm.clearKey() }, fillWidth = true)
            }
            Spacer(Modifier.height(24.dp))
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
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { DetailPageHeader("AI 助手", onBack) }
            CompactButton("设置", onEditConfig)
        }
        Text(
            "已读取：目标、体重摘要、今日摄入 · ${state.model}",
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
    val consumed = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }.sumOf { it.kcal }
    return AiHealthContextInput(
        targetKcal = plan?.targetKcal,
        proteinG = plan?.proteinG,
        fatG = plan?.fatG,
        carbsG = plan?.carbsG,
        currentWeightKg = latest?.weightKg,
        goalWeightKg = s.profile?.currentWeightGoalKg,
        sevenDayChangeKg = null,
        todayConsumedKcal = consumed,
        todayProteinG = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }.sumOf { it.proteinG },
        effectiveDietDays14 = null,
        averageIntake14 = null,
        averageProtein14 = null,
        exerciseMinutes14 = null,
    )
}


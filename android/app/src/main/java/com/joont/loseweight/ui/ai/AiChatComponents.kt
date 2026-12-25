package com.joont.loseweight.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.CompactButton
import com.joont.loseweight.ui.IconCircleButton
import com.joont.loseweight.ui.IconActionButton
import com.joont.loseweight.ui.softShadow
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AmberInk
import com.joont.loseweight.ui.theme.Bg
import com.joont.loseweight.ui.theme.DisplayFont
import com.joont.loseweight.ui.theme.Danger
import com.joont.loseweight.ui.theme.Faint
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper
import com.joont.loseweight.ui.theme.SurfaceSink
import com.joont.loseweight.domain.ai.AiModelOption
import com.joont.loseweight.domain.ai.AiMarkdownFormatter
import com.joont.loseweight.domain.ai.AiMarkdownStyle

@Composable
internal fun AiChatTopBar(
    onBack: () -> Unit,
    onSettings: (() -> Unit)? = null,
    onServices: (() -> Unit)? = null,
    onClearChat: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconCircleButton(AppGlyph.ARROW_BACK, "返回", onBack, background = Paper, tint = Ink, size = 44.dp)
        Spacer(Modifier.width(10.dp))
        AiMark(size = 30.dp)
        Spacer(Modifier.width(9.dp))
        Text("AI 助手", color = Ink, fontFamily = DisplayFont, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (onSettings != null || onServices != null || onClearChat != null) {
            Box {
                IconActionButton(AppGlyph.DOTS, "更多操作", { menuExpanded = true }, tint = InkSoft)
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Paper,
                ) {
                    if (onClearChat != null) {
                        DropdownMenuItem(
                            text = { Text("清空聊天记录", color = Danger, style = AppText.Body) },
                            onClick = {
                                menuExpanded = false
                                onClearChat()
                            },
                        )
                    }
                    if (onSettings != null) {
                        DropdownMenuItem(
                            text = { Text("AI 设置", color = Ink, style = AppText.Body) },
                            onClick = {
                                menuExpanded = false
                                onSettings()
                            },
                        )
                    }
                    if (onServices != null) {
                        DropdownMenuItem(
                            text = { Text("AI 服务", color = Ink, style = AppText.Body) },
                            onClick = {
                                menuExpanded = false
                                onServices()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AiEmptyState() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AiMark(size = 64.dp)
        Spacer(Modifier.height(18.dp))
        Text("今天想聊点什么？", color = Ink, fontFamily = DisplayFont, fontSize = 23.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        Text(
            "吃饭、体重或最近进度，都可以直接告诉我。",
            color = Muted,
            style = AppText.Body,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun AiStreamingCard(
    text: String,
    createdAtMillis: Long,
    waitingStatus: String,
) {
    AiAssistantMessageFrame(createdAtMillis) {
        if (text.isBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiTypingDots()
                Text(waitingStatus, color = InkSoft, style = AppText.Body)
            }
        } else {
            AiMarkdownText(
                text,
                color = Ink,
                style = AppText.Body.copy(fontSize = 14.sp, lineHeight = 21.sp),
                appendCursor = true,
            )
        }
    }
}

@Composable
internal fun AiAssistantMessageFrame(
    createdAtMillis: Long,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Text(
                formatAiMessageTimestamp(createdAtMillis),
                color = Muted,
                style = AppText.Micro,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            AiMark(size = 28.dp, contentDescription = "AI 助手头像")
            Spacer(Modifier.width(8.dp))
            val shape = RoundedCornerShape(topStart = 5.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
            Box(
                Modifier.weight(1f).clip(shape).background(Paper).border(1.dp, Line, shape)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun AiMarkdownText(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    appendCursor: Boolean = false,
) {
    val formatted = remember(text) { AiMarkdownFormatter.format(text) }
    val codeBackground = SurfaceSink
    val cursorColor = Amber
    val annotated = remember(formatted, appendCursor, codeBackground, cursorColor) {
        buildAnnotatedString {
            append(formatted.text)
            formatted.spans.forEach { span ->
                addStyle(
                    SpanStyle(
                        fontWeight = if (AiMarkdownStyle.BOLD in span.styles) FontWeight.Bold else null,
                        fontStyle = if (AiMarkdownStyle.ITALIC in span.styles) FontStyle.Italic else null,
                        fontFamily = if (AiMarkdownStyle.CODE in span.styles) FontFamily.Monospace else null,
                        background = if (AiMarkdownStyle.CODE in span.styles) codeBackground else androidx.compose.ui.graphics.Color.Unspecified,
                    ),
                    span.start.coerceIn(0, formatted.text.length),
                    span.end.coerceIn(0, formatted.text.length),
                )
            }
            if (appendCursor) {
                withStyle(SpanStyle(color = cursorColor)) { append(" ▍") }
            }
        }
    }
    Text(annotated, color = color, style = style, modifier = modifier)
}

@Composable
internal fun AiTypingDots() {
    val transition = rememberInfiniteTransition(label = "aiTyping")
    val alphaA by transition.animateFloat(
        .25f, 1f, infiniteRepeatable(tween(620), RepeatMode.Reverse), label = "aiDotA",
    )
    val alphaB by transition.animateFloat(
        .25f, 1f, infiniteRepeatable(tween(620, delayMillis = 120), RepeatMode.Reverse), label = "aiDotB",
    )
    val alphaC by transition.animateFloat(
        .25f, 1f, infiniteRepeatable(tween(620, delayMillis = 240), RepeatMode.Reverse), label = "aiDotC",
    )
    Row(
        Modifier.height(21.dp).semantics { contentDescription = "AI 正在输入" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        listOf(alphaA, alphaB, alphaC).forEach { alpha ->
            Box(Modifier.size(6.dp).clip(CircleShape).background(Amber.copy(alpha = alpha)))
        }
    }
}

internal fun aiComposerCanSend(input: String, photo: AiComposerPhoto?): Boolean =
    photo !is AiComposerPhoto.Preparing && (input.isNotBlank() || photo is AiComposerPhoto.Ready)

@Composable
internal fun AiComposer(
    input: String,
    onInputChange: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onOpenPrompts: () -> Unit,
    expanded: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    model: String,
    models: List<AiModelOption>,
    loadingModels: Boolean,
    onLoadModels: () -> Unit,
    onSelectModel: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    autoFocus: Boolean,
    onAutoFocusConsumed: () -> Unit,
    photo: AiComposerPhoto? = null,
    onRemovePhoto: () -> Unit = {},
    onReselectPhoto: () -> Unit = {},
) {
    val shape = RoundedCornerShape(22.dp)
    val canSend = aiComposerCanSend(input, photo)
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var textValue by remember {
        mutableStateOf(TextFieldValue(input, selection = TextRange(input.length)))
    }
    LaunchedEffect(input) {
        if (textValue.text != input) {
            textValue = TextFieldValue(input, selection = TextRange(input.length))
        }
    }
    LaunchedEffect(autoFocus) {
        if (!autoFocus) return@LaunchedEffect
        withFrameNanos { }
        focusRequester.requestFocus()
        onAutoFocusConsumed()
    }
    LaunchedEffect(expanded) {
        if (!expanded) return@LaunchedEffect
        withFrameNanos { }
        focusRequester.requestFocus()
    }
    BackHandler(enabled = expanded, onBack = onCollapse)

    if (expanded) {
        Column(
            Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().imePadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, top = 10.dp, end = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("展开输入", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold)
                    Text("写完再发送，换行不会提交", color = Muted, style = AppText.Caption)
                }
                CompactButton("收起", onCollapse, compact = true)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .padding(start = 14.dp, end = 14.dp, bottom = if (imeVisible) 6.dp else 10.dp)
                    .softShadow(shape, 16.dp).clip(shape).background(Paper).border(1.dp, Line, shape)
                    .padding(start = 8.dp, top = 12.dp, end = 6.dp, bottom = 6.dp),
            ) {
                photo?.let { attachment ->
                    AiComposerPhotoStrip(
                        photo = attachment,
                        enabled = !sending,
                        onReselect = onReselectPhoto,
                        onRemove = onRemovePhoto,
                    )
                }
                BasicTextField(
                    value = textValue,
                    onValueChange = {
                        textValue = it
                        onInputChange(it.text)
                    },
                    textStyle = TextStyle(color = Ink, fontSize = 16.sp, lineHeight = 24.sp),
                    cursorBrush = SolidColor(Amber),
                    maxLines = Int.MAX_VALUE,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                        .padding(horizontal = 8.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.TopStart) {
                            if (input.isEmpty()) {
                                Text("把想说的完整写下来…", color = Muted, style = AppText.Body.copy(fontSize = 15.sp))
                            }
                            inner()
                        }
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconActionButton(
                        AppGlyph.PLUS,
                        "打开建议问题",
                        onOpenPrompts,
                        enabled = !sending,
                        tint = Amber,
                    )
                    Spacer(Modifier.weight(1f))
                    AiModelChip(
                        model = model,
                        models = models,
                        loading = loadingModels,
                        onLoadModels = onLoadModels,
                        onSelectModel = onSelectModel,
                    )
                    Spacer(Modifier.width(2.dp))
                    AiSendButton(
                        enabled = sending || canSend,
                        sending = sending,
                        onSend = onSend,
                        onStop = onStop,
                    )
                }
            }
        }
        return
    }

    Column(
        Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, end = 14.dp, bottom = if (imeVisible) 6.dp else 8.dp)
            .softShadow(shape, 16.dp).clip(shape).background(Paper).border(1.dp, Line, shape)
            .padding(start = 7.dp, top = 4.dp, end = 6.dp, bottom = 4.dp),
    ) {
        photo?.let { attachment ->
            AiComposerPhotoStrip(
                photo = attachment,
                enabled = !sending,
                onReselect = onReselectPhoto,
                onRemove = onRemovePhoto,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            IconActionButton(
                AppGlyph.PLUS,
                "打开建议问题",
                onOpenPrompts,
                enabled = !sending,
                tint = Amber,
            )
            BasicTextField(
                value = textValue,
                onValueChange = {
                    textValue = it
                    onInputChange(it.text)
                },
                textStyle = TextStyle(color = Ink, fontSize = 15.sp, lineHeight = 21.sp),
                cursorBrush = SolidColor(Amber),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (!sending && canSend) {
                        focusManager.clearFocus()
                        onSend()
                    }
                }),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp, max = 112.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChanged(it.isFocused) }
                    .padding(vertical = 13.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) Text("和 AI 说说…", color = Muted, style = AppText.Body.copy(fontSize = 14.sp))
                        inner()
                    }
                },
            )
            if (input.isNotEmpty()) {
                IconActionButton(
                    AppGlyph.EXPAND,
                    "展开全屏输入",
                    onExpand,
                    enabled = !sending,
                    tint = InkSoft,
                )
            } else {
                AiModelChip(
                    model = model,
                    models = models,
                    loading = loadingModels,
                    onLoadModels = onLoadModels,
                    onSelectModel = onSelectModel,
                )
            }
            Spacer(Modifier.width(2.dp))
            AiSendButton(
                enabled = sending || canSend,
                sending = sending,
                onSend = onSend,
                onStop = onStop,
            )
        }
    }
}

@Composable
private fun AiModelChip(
    model: String,
    models: List<AiModelOption>,
    loading: Boolean,
    onLoadModels: () -> Unit,
    onSelectModel: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val largeText = LocalDensity.current.fontScale >= 1.4f
    Box(Modifier.height(48.dp).widthIn(max = 76.dp)) {
        Row(
            Modifier.align(Alignment.Center).height(34.dp).clip(RoundedCornerShape(11.dp))
                .background(AccentSoft).clickable(role = Role.Button) {
                    expanded = true
                    if (models.isEmpty() && !loading) onLoadModels()
                }
                .semantics { contentDescription = "选择模型，当前 ${compactModelLabel(model, models)}" }
                .padding(start = 9.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (largeText) {
                AppIcon(AppGlyph.AI, Amber, Modifier.size(16.dp), 1.8.dp, isFilled = true)
                Spacer(Modifier.width(3.dp))
            } else {
                Text(
                    compactModelLabel(model, models),
                    color = Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(2.dp))
            }
            AppIcon(AppGlyph.CHEVRON_DOWN, Amber, Modifier.size(13.dp), 1.8.dp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = Paper) {
            if (models.isEmpty()) {
                DropdownMenuItem(
                    text = { Text(if (loading) "正在加载…" else "加载模型列表", color = if (loading) Muted else Amber, style = AppText.Body) },
                    enabled = !loading,
                    onClick = {
                        expanded = false
                        onLoadModels()
                    },
                )
            } else {
                models.forEach { option ->
                    DropdownMenuItem(
                        modifier = Modifier.widthIn(min = 156.dp, max = 236.dp),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    option.label,
                                    color = if (option.id == model) Amber else Ink,
                                    style = AppText.Body,
                                    fontWeight = if (option.id == model) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (option.id == model) AppIcon(AppGlyph.CHECK, Amber, Modifier.size(16.dp), 2.dp)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        onClick = {
                            expanded = false
                            onSelectModel(option.id)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (loading) "正在刷新…" else "刷新模型列表", color = Muted, style = AppText.Caption) },
                    enabled = !loading,
                    onClick = {
                        expanded = false
                        onLoadModels()
                    },
                )
            }
        }
    }
}

@Composable
private fun AiSendButton(
    enabled: Boolean,
    sending: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    val active = enabled || sending
    val background = if (active) Amber else SurfaceSink
    val tint = if (active) AmberInk else Faint
    Box(
        Modifier.size(48.dp).clickable(enabled = active, role = Role.Button) {
                if (sending) onStop() else onSend()
            }
            .semantics { contentDescription = if (sending) "停止生成" else "发送" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(background),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                if (sending) AppGlyph.STOP else AppGlyph.SEND,
                tint,
                Modifier.size(18.dp),
                2.05.dp,
            )
        }
    }
}

internal fun compactModelLabel(model: String, options: List<AiModelOption> = emptyList()): String {
    val option = options.firstOrNull { it.id == model }
    val name = option?.label?.trim().orEmpty().ifBlank {
        model.substringAfterLast('/').substringAfterLast(':').trim()
    }
    return name.filterNot(Char::isWhitespace).take(4)
}

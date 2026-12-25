package com.joont.loseweight.ui.ai

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiPhotoMealDraftFactory
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import com.joont.loseweight.domain.ai.AiInsight
import com.joont.loseweight.domain.ai.AiInsightSuggestion
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiFoodCandidate
import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.NameReading
import com.joont.loseweight.domain.photo.NutrientRangeSet
import com.joont.loseweight.domain.photo.NumericRange
import com.joont.loseweight.domain.photo.PhotoIssueCode
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.PhotoStatus
import com.joont.loseweight.ui.theme.LoseWeightTheme
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class AiInsightChatTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `输入框左侧加号打开建议问题入口`() {
        var opened = 0
        compose.setContent {
            LoseWeightTheme {
                AiComposer(
                    input = "",
                    onInputChange = {},
                    sending = false,
                    onSend = {},
                    onStop = {},
                    onOpenPrompts = { opened += 1 },
                    expanded = false,
                    onExpand = {},
                    onCollapse = {},
                    model = "model",
                    models = emptyList(),
                    loadingModels = false,
                    onLoadModels = {},
                    onSelectModel = {},
                    onFocusChanged = {},
                    autoFocus = false,
                    onAutoFocusConsumed = {},
                )
            }
        }
        compose.onNodeWithContentDescription("打开建议问题").performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun `输入框空时显示模型选择并隐藏展开按钮`() {
        compose.setContent {
            LoseWeightTheme {
                AiComposer(
                    input = "",
                    onInputChange = {},
                    sending = false,
                    onSend = {},
                    onStop = {},
                    onOpenPrompts = {},
                    expanded = false,
                    onExpand = {},
                    onCollapse = {},
                    model = "model",
                    models = emptyList(),
                    loadingModels = false,
                    onLoadModels = {},
                    onSelectModel = {},
                    onFocusChanged = {},
                    autoFocus = false,
                    onAutoFocusConsumed = {},
                )
            }
        }

        compose.onNodeWithContentDescription("选择模型，当前 mode").assertExists()
        compose.onNodeWithContentDescription("展开全屏输入").assertDoesNotExist()
    }

    @Test
    fun `输入框可展开全屏编辑并保留原草稿收起`() {
        compose.setContent {
            LoseWeightTheme {
                var expanded by remember { mutableStateOf(false) }
                AiComposer(
                    input = "完整写下这一餐吃了什么",
                    onInputChange = {},
                    sending = false,
                    onSend = {},
                    onStop = {},
                    onOpenPrompts = {},
                    expanded = expanded,
                    onExpand = { expanded = true },
                    onCollapse = { expanded = false },
                    model = "model",
                    models = emptyList(),
                    loadingModels = false,
                    onLoadModels = {},
                    onSelectModel = {},
                    onFocusChanged = {},
                    autoFocus = false,
                    onAutoFocusConsumed = {},
                )
            }
        }

        compose.onNodeWithContentDescription("选择模型，当前 mode").assertDoesNotExist()
        compose.onNodeWithContentDescription("展开全屏输入").assertExists()
        compose.onNodeWithContentDescription("展开全屏输入").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("展开输入").assertExists()
        compose.onNodeWithText("写完再发送，换行不会提交").assertExists()
        compose.onNode(hasSetTextAction()).assertTextContains("完整写下这一餐吃了什么")
        compose.onNodeWithText("收起").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("展开全屏输入").assertExists()
    }

    @Test
    fun `选择建议问题后使用对应任务和完整问题发送`() {
        val prompt = AiQuickPromptRules.initialPrompts()
            .first { it.labelRes == R.string.ai_prompt_today_remaining }
        var selectedTask: AiInsightTask? = null
        var selectedPrompt = ""
        compose.setContent {
            LoseWeightTheme {
                AiQuickPromptList(listOf(prompt)) { task, text ->
                    selectedTask = task
                    selectedPrompt = text
                }
            }
        }

        compose.onNodeWithText("今天怎么吃").assertExists()
        compose.onNodeWithText("今天还能吃多少").performClick()
        compose.waitForIdle()
        assertEquals(AiInsightTask.NEXT_MEAL, selectedTask)
        assertEquals(
            "到今天结束，我还能吃多少热量和蛋白质？帮我把这些安排到还没吃的餐次里，每餐吃什么、吃多少都说明白。",
            selectedPrompt,
        )
    }

    @Test
    fun `所有快捷问题点按后都发送对应的完整文本`() {
        val prompts = AiQuickPromptRules.initialPrompts()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sent = mutableListOf<Pair<AiInsightTask, String>>()
        compose.setContent {
            LoseWeightTheme {
                AiQuickPromptList(prompts) { task, text -> sent += task to text }
            }
        }

        prompts.forEach { prompt ->
            val label = context.getString(prompt.labelRes)
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(label))
            compose.onNodeWithText(label).performClick()
            compose.waitForIdle()
        }

        assertEquals(
            prompts.map { it.task to context.getString(it.promptRes) },
            sent,
        )
    }

    @Test
    fun `快捷面板默认只展示固定入口并可展开收起其他问题`() {
        val prompts = AiQuickPromptRules.initialPrompts()
        val sent = mutableListOf<Pair<AiInsightTask, String>>()
        compose.setContent {
            LoseWeightTheme {
                AiAttachmentQuickPrompts(
                    prompts = prompts,
                    onPrompt = { task, text -> sent += task to text },
                    nowHour = { 19 },
                )
            }
        }

        compose.onNodeWithText("晚餐").assertExists()
        compose.onNodeWithText("更多").assertExists()
        compose.onNodeWithText("收起").assertDoesNotExist()
        compose.onNodeWithText("今天还能吃多少").assertDoesNotExist()
        compose.onNodeWithText("早餐吃什么").assertDoesNotExist()

        compose.onNodeWithText("更多").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("收起").assertExists()
        compose.onNodeWithText("今天还能吃多少").assertExists()
        compose.onNodeWithText("早餐吃什么").assertExists()

        compose.onNodeWithText("晚餐").performClick()
        compose.waitForIdle()
        assertEquals(
            listOf(
                AiInsightTask.NEXT_MEAL to
                    "结合今天剩下的热量和蛋白质，推荐一份具体的晚餐：主食、蛋白质和蔬菜各吃什么、吃多少，尽量选常见食物。",
            ),
            sent,
        )

        compose.onNodeWithText("收起").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("更多").assertExists()
        compose.onNodeWithText("今天还能吃多少").assertDoesNotExist()
    }

    @Test
    fun `AI返回本机记录标记后在消息内显示摘要确认卡`() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            LoseWeightTheme {
                AiLocalAnalysisPromptCard(
                    onConfirm = { confirmed += 1 },
                    onDismiss = { dismissed += 1 },
                )
            }
        }

        compose.onNodeWithText("要结合本机记录继续分析吗？").assertExists()
        compose.onNodeWithText("发送摘要并分析").performClick()
        compose.onNodeWithText("先不发送").performClick()
        compose.waitForIdle()
        assertEquals(1, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun `总结卡显示原生段落列表和事实不泄露标记`() {
        val evidence = AiEvidenceFact(
            "nutrition.avg_kcal_effective",
            AiEvidenceKind.NUTRITION,
            numberValue = 1450.0,
            observedEpochDay = 100,
        )
        val insight = AiInsight(
            task = AiInsightTask.WEIGHT_TREND,
            primary = AiInsightSuggestion(
                title = "更适合继续观察",
                bodyMarkdown = "现有记录还不足。\n\n- 按原节奏记录\n- **之后再判断**",
                evidenceIds = listOf("nutrition.avg_kcal_effective"),
            ),
            alternatives = listOf(
                AiInsightSuggestion(
                    title = "也可以这样安排",
                    bodyMarkdown = "也可以继续记录。",
                    evidenceIds = listOf("nutrition.avg_kcal_effective"),
                ),
            ),
        )
        compose.setContent {
            LoseWeightTheme { AiInsightCard(insight, listOf(evidence)) }
        }
        compose.onNodeWithText("更适合继续观察").assertExists()
        compose.onNodeWithText("按原节奏记录").assertExists()
        compose.onNodeWithText("之后再判断").assertExists()
        compose.onNodeWithText("有效记录日平均热量 · 1450 kcal").assertExists()
        compose.onNodeWithText("**之后再判断**").assertDoesNotExist()
        compose.onNodeWithText("也可以这样安排").assertExists()
    }

    @Test
    fun `整理中消息显示时间头像三点和状态且卡片内没有停止按钮`() {
        compose.setContent {
            LoseWeightTheme {
                AiInsightLoadingCard(createdAtMillis = 1_700_000_000_000L)
            }
        }

        compose.onNodeWithContentDescription("AI 助手头像").assertExists()
        compose.onNodeWithContentDescription("AI 正在输入").assertExists()
        compose.onNodeWithText("正在参考本机记录并整理").assertExists()
        compose.onNodeWithText("停止").assertDoesNotExist()
        compose.onNode(
            SemanticsMatcher("消息包含时分时间") { node ->
                node.config.getOrNull(SemanticsProperties.Text)
                    ?.any { text -> Regex("""\b\d{2}:\d{2}\b""").containsMatchIn(text.text) } == true
            },
        ).assertExists()
    }

    @Test
    fun `普通对话等待消息显示时间头像三点和正在思考`() {
        compose.setContent {
            LoseWeightTheme {
                AiStreamingCard(
                    text = "",
                    createdAtMillis = 1_700_000_000_000L,
                    waitingStatus = "正在思考",
                )
            }
        }

        compose.onNodeWithContentDescription("AI 助手头像").assertExists()
        compose.onNodeWithContentDescription("AI 正在输入").assertExists()
        compose.onNodeWithText("正在思考").assertExists()
        compose.onNode(
            SemanticsMatcher("消息包含时分时间") { node ->
                node.config.getOrNull(SemanticsProperties.Text)
                    ?.any { text -> Regex("""\b\d{2}:\d{2}\b""").containsMatchIn(text.text) } == true
            },
        ).assertExists()
        compose.onNodeWithText("停止").assertDoesNotExist()
    }

    @Test
    fun `总结卡暂不显示有帮助和不适合我按钮`() {
        val insight = AiInsight(
            task = AiInsightTask.WEIGHT_TREND,
            primary = AiInsightSuggestion(
                title = "先观察",
                bodyMarkdown = "现有数据不足。",
                evidenceIds = listOf("a"),
            ),
        )
        val evidence = AiEvidenceFact("a", AiEvidenceKind.WEIGHT, numberValue = 1.0, observedEpochDay = 100)
        compose.setContent {
            LoseWeightTheme {
                AiInsightCard(
                    insight = insight,
                    evidence = listOf(evidence),
                )
            }
        }
        compose.onNodeWithText("有帮助").assertDoesNotExist()
        compose.onNodeWithText("不适合我").assertDoesNotExist()
    }

    @Test
    fun `没有本机数据时显示通用建议标签而不显示校验失败`() {
        val insight = AiInsight(
            task = AiInsightTask.NEXT_STEP,
            primary = AiInsightSuggestion(
                title = "先选一件容易做到的事",
                bodyMarkdown = "可以先准备一顿方便的正餐。",
                evidenceIds = emptyList(),
            ),
        )
        compose.setContent {
            LoseWeightTheme { AiInsightCard(insight, emptyList()) }
        }
        compose.onNodeWithText("通用建议 · 未引用本机记录").assertExists()
        compose.onNodeWithText("先选一件容易做到的事").assertExists()
        compose.onNodeWithText("依据本机记录").assertDoesNotExist()
    }

    @Test
    fun `候选卡可明确选择以后不推荐`() {
        var avoided: String? = null
        val insight = AiInsight(
            task = AiInsightTask.NEXT_MEAL,
            primary = AiInsightSuggestion(
                title = "先从本机食物里选",
                bodyMarkdown = "点开后还能修改。",
                evidenceIds = listOf("a"),
                foodCandidateId = "c1",
            ),
        )
        val evidence = AiEvidenceFact("a", AiEvidenceKind.TODAY, numberValue = 1.0, observedEpochDay = 100)
        compose.setContent {
            LoseWeightTheme {
                AiInsightCard(
                    insight = insight,
                    evidence = listOf(evidence),
                    candidates = listOf(AiFoodCandidate("c1", "鸡胸肉", "一份", 100.0, 165, 31.0, 3.6, 0.0)),
                    onAvoidFood = { avoided = it },
                )
            }
        }
        compose.onNodeWithText("以后别推荐这个食物").performClick()
        compose.waitForIdle()
        assertEquals("c1", avoided)
    }

    @Test
    fun `已避让的候选显示为已避开并禁用`() {
        var avoided: String? = null
        val insight = AiInsight(
            task = AiInsightTask.NEXT_MEAL,
            primary = AiInsightSuggestion(
                title = "先从本机食物里选",
                bodyMarkdown = "点开后还能修改。",
                evidenceIds = listOf("a"),
                foodCandidateId = "c1",
            ),
        )
        val evidence = AiEvidenceFact("a", AiEvidenceKind.TODAY, numberValue = 1.0, observedEpochDay = 100)
        compose.setContent {
            LoseWeightTheme {
                AiInsightCard(
                    insight = insight,
                    evidence = listOf(evidence),
                    candidates = listOf(AiFoodCandidate("c1", "鸡胸肉", "一份", 100.0, 165, 31.0, 3.6, 0.0)),
                    avoidedCandidateIds = setOf("c1"),
                    onAvoidFood = { avoided = it },
                )
            }
        }
        compose.onNodeWithText("已避开，不再推荐").assertIsNotEnabled()
        compose.onNodeWithText("以后别推荐这个食物").assertDoesNotExist()
        assertEquals(null, avoided)
    }

    @Test
    fun `长按聊天消息可复制或删除`() {
        var copied = 0
        var deleted = 0
        compose.setContent {
            LoseWeightTheme {
                AiMessageLongPressSurface(
                    onCopy = { copied += 1 },
                    onDelete = { deleted += 1 },
                ) {
                    Text("测试消息")
                }
            }
        }

        val surface = compose.onNodeWithContentDescription("长按可复制或删除消息")
        surface.performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("复制").performClick()
        compose.waitForIdle()
        assertEquals(1, copied)

        surface.performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("删除").performClick()
        compose.waitForIdle()
        assertEquals(1, deleted)
    }

    @Test
    fun `记录与保存完成行同时显示结果计数和撤销`() {
        var undone = 0
        compose.setContent {
            LoseWeightTheme {
                AiAppliedRecordFooter(
                    recordedCount = 3,
                    savedCount = 1,
                    undoing = false,
                    enabled = true,
                    onUndo = { undone += 1 },
                )
            }
        }

        compose.onNodeWithText("已记录 3 条 · 已保存 1 条").assertExists()
        compose.onNodeWithText("撤销").performClick()
        compose.waitForIdle()
        assertEquals(1, undone)
    }

    @Test
    fun `图片就绪或有文字时可发送而准备中不可发送`() {
        val ready = AiComposerPhoto.Ready(
            kind = PhotoKind.DISH_PHOTO,
            preview = ImageBitmap(8, 8),
            base64 = "AA==",
            mimeType = "image/jpeg",
        )

        assertFalse(aiComposerCanSend("", null))
        assertFalse(aiComposerCanSend("   ", null))
        assertTrue(aiComposerCanSend("", ready))
        assertTrue(aiComposerCanSend("这碗只吃一半", ready))
        assertTrue(aiComposerCanSend("这碗只吃一半", null))
        assertFalse(aiComposerCanSend("", AiComposerPhoto.Preparing(PhotoKind.NUTRITION_LABEL)))
        assertFalse(aiComposerCanSend("说明", AiComposerPhoto.Preparing(PhotoKind.DISH_PHOTO)))
    }

    @Test
    fun `输入框图片可随文字一起发送也可重新选择或移除`() {
        var sends = 0
        var removed = 0
        var reselected = 0
        val ready = AiComposerPhoto.Ready(
            kind = PhotoKind.DISH_PHOTO,
            preview = ImageBitmap(8, 8),
            base64 = "AA==",
            mimeType = "image/jpeg",
        )
        compose.setContent {
            LoseWeightTheme {
                AiComposer(
                    input = "这碗只吃一半",
                    onInputChange = {},
                    sending = false,
                    onSend = { sends += 1 },
                    onStop = {},
                    onOpenPrompts = {},
                    expanded = false,
                    onExpand = {},
                    onCollapse = {},
                    model = "model",
                    models = emptyList(),
                    loadingModels = false,
                    onLoadModels = {},
                    onSelectModel = {},
                    onFocusChanged = {},
                    autoFocus = false,
                    onAutoFocusConsumed = {},
                    photo = ready,
                    onRemovePhoto = { removed += 1 },
                    onReselectPhoto = { reselected += 1 },
                )
            }
        }

        compose.onNodeWithText("拍实物").assertExists()
        compose.onNodeWithText("会随下一条消息一起发送").assertExists()
        compose.onNodeWithContentDescription("发送").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("重新选择图片").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("移除图片").performClick()
        compose.waitForIdle()

        assertEquals(1, sends)
        assertEquals(1, reselected)
        assertEquals(1, removed)
    }

    @Test
    fun `照片估算卡提供准备一份草稿入口`() {
        var prepared = 0
        val payload = PhotoNutritionPayload(
            status = PhotoStatus.ANALYZED,
            kind = PhotoKind.DISH_PHOTO,
            names = listOf(NameReading("番茄炒蛋盖饭")),
            total = NutrientRangeSet(
                kcal = NumericRange(420.0, 620.0, "kcal", MeasureOrigin.ESTIMATE),
                proteinG = NumericRange(16.0, 24.0, "g", MeasureOrigin.ESTIMATE),
                fatG = NumericRange(12.0, 22.0, "g", MeasureOrigin.ESTIMATE),
                carbsG = NumericRange(45.0, 70.0, "g", MeasureOrigin.ESTIMATE),
            ),
            totalGrams = NumericRange(180.0, 260.0, "g", MeasureOrigin.ESTIMATE),
        )
        compose.setContent {
            LoseWeightTheme {
                AiPhotoResultCard(payload = payload, onPrepareDraft = { prepared += 1 })
            }
        }

        compose.onNodeWithText("准备一份草稿").performClick()
        compose.waitForIdle()

        assertEquals(1, prepared)
    }

    @Test
    fun `照片结果不完整时仍可准备草稿`() {
        var prepared = 0
        val payload = PhotoNutritionPayload(
            status = PhotoStatus.NEEDS_CLARIFICATION,
            kind = PhotoKind.NUTRITION_LABEL,
            names = listOf(NameReading("某饮料")),
            total = NutrientRangeSet(
                kcal = NumericRange(80.0, 100.0, "kcal", MeasureOrigin.LABEL),
                proteinG = null,
                fatG = null,
                carbsG = null,
            ),
            totalVolumeMl = NumericRange(250.0, 250.0, "ml", MeasureOrigin.LABEL),
            issues = listOf(PhotoIssueCode.MISSING_MACRO),
        )
        compose.setContent {
            LoseWeightTheme {
                AiPhotoResultCard(payload = payload, onPrepareDraft = { prepared += 1 })
            }
        }

        compose.onNodeWithText("准备一份草稿").assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(1, prepared)
    }

    @Test
    fun `照片不是食物时不提供草稿入口`() {
        val payload = PhotoNutritionPayload(
            status = PhotoStatus.NEEDS_RETAKE,
            kind = PhotoKind.DISH_PHOTO,
            issues = listOf(PhotoIssueCode.NOT_FOOD),
        )
        compose.setContent {
            LoseWeightTheme {
                AiPhotoResultCard(payload = payload, onPrepareDraft = {})
            }
        }

        compose.onNodeWithText("准备一份草稿").assertDoesNotExist()
    }

    @Test
    fun `未确认名称的照片草稿可以改名并清除待补提示`() {
        val day = LocalDate.of(2026, 12, 25)
        val draft = FoodDraft(
            date = day.toString(),
            meal = MealType.LUNCH.name,
            name = AiPhotoMealDraftFactory.UNCONFIRMED_NAME,
            grams = 100.0,
            kcal = 36.0,
            proteinG = 0.0,
            fatG = 0.0,
            carbsG = 9.0,
            photoOrigin = MeasureOrigin.LABEL,
        )
        var current by mutableStateOf(draft)
        compose.setContent {
            LoseWeightTheme {
                AiDraftEditorRow(
                    draft = current,
                    localFood = null,
                    today = day,
                    onDraftFocusChanged = {},
                    onChange = { current = it as FoodDraft },
                )
            }
        }

        compose.onNodeWithText("请填写食物名称后再确认。").assertExists()
        compose.onNodeWithText("请填写食物名称").assertExists()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("雪碧")
        compose.waitForIdle()

        assertEquals("雪碧", current.name)
        assertEquals(100.0, current.grams!!, 0.0)
        assertEquals(36.0, current.kcal!!, 0.0)
        assertEquals(MeasureOrigin.LABEL, current.photoOrigin)
        compose.onNodeWithText("请填写食物名称后再确认。").assertDoesNotExist()
    }

    @Test
    fun `已发送照片缩略图可点击查看`() {
        var opened = 0
        compose.setContent {
            LoseWeightTheme {
                AiSentPhotoThumbnail(preview = ImageBitmap(8, 8), onClick = { opened += 1 })
            }
        }

        compose.onNodeWithContentDescription("已发送的照片，点击查看大图").performClick()
        compose.waitForIdle()

        assertEquals(1, opened)
    }

    @Test
    fun `已发送照片查看器可关闭`() {
        var closed = 0
        compose.setContent {
            LoseWeightTheme {
                AiPhotoViewerDialog(preview = ImageBitmap(8, 8), onDismiss = { closed += 1 })
            }
        }

        compose.onNodeWithContentDescription("关闭图片").performClick()
        compose.waitForIdle()

        assertEquals(1, closed)
    }
}

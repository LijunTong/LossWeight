# 自备 API Key 的 AI 助手 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为「减肥」加入用户自备 API Key 的 OpenAI-compatible AI 助手，支持进度聊天、自然语言记录草稿、菜品营养估算与“我的菜品”，且 AI 不能绕过确认直接写库。

**Architecture:** 手机通过 `AiProvider` 直接请求用户配置的服务商；领域层负责上下文最小化、JSON 协议解析、营养计算与安全校验，数据层负责 Keystore Key、Room 聊天/菜品组成和事务写入，UI 使用独立 `AiAssistantViewModel` 管理配置、聊天和草稿确认。健康数据只在用户主动发送时以摘要形式外发。

**Tech Stack:** Kotlin、Jetpack Compose、Room、DataStore、kotlinx.serialization、Coroutines、WorkManager 不用、Android Keystore、`HttpURLConnection`。

**Spec:** `docs/superpowers/specs/2026-12-20-ai-assistant-design.md`

## Global Constraints

- `ui → domain → data` 单向依赖；领域规则保持纯 Kotlin。
- 不新增 Hilt/Koin、RxJava、Retrofit、OkHttp、Firebase 或第三方 AI SDK。
- API Key 永不进入 DataStore、Room、JSON 备份、CSV、日志、异常文本或聊天记录。
- 生产环境只接受 HTTPS；MVP 使用非流式 Chat Completions。
- AI 只能生成草稿；所有写库必须经用户确认并保持幂等。
- 本机精确食物/套餐优先于 AI 估算；AI 估算必须显示范围、假设和来源。
- AI 不得修改计划目标、突破安全下限、删除记录或自动接受回顾建议。
- 新增用户文案从 `strings.xml` 进入；不能在 domain 中写中文流程文案。
- Room 与备份只做可验证迁移，禁止破坏性重建。
- 每轮只提交本任务涉及的文件，提交信息保留 `wip(MM-dd HH:mm): ...`。

## Review Focus

1. 模型返回伪造食物 ID、负数/NaN/超大营养值时，解析与领域层必须拒绝，提示可手动修正，不能进入写库步骤。
2. 用户没有 Key、列表接口失败或模型不支持结构化输出时，入口仍可用，提供配置/手动模型/手动记录，不自动联网或重试。
3. 用户从搜索无结果进入配置，配置成功后应回到原菜品估算并保留搜索词；取消不能丢失来源页面。
4. 同一份草稿重复点击确认、应用后重启或撤销过程中失败时，记录集合必须保持事务一致。
5. 用户关闭/修改健康上下文或服务商后，下一次请求只能使用新的范围与接收方；旧 Key/旧模型不能静默复用。

---

### Task 1: AI 领域协议、响应解析与上下文最小化

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/domain/ai/AiModels.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/domain/ai/AiEnvelopeParser.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/domain/ai/AiContextBuilder.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/domain/ai/AiEnvelopeParserTest.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/domain/ai/AiContextBuilderTest.kt`

**Interfaces:**
- Produces `enum AiResponseKind { ANSWER, CLARIFICATION, RECORD_DRAFTS, DISH_ESTIMATE, SAFETY_BOUNDARY }`
- Produces `data class AiEnvelope(kind, text, clarification?, drafts?, dish?, safety?)`
- Produces `AiEnvelopeParser.parse(raw: String): AiParseResult`
- Produces `AiContextBuilder.build(input: AiHealthContextInput, scope: AiContextScope): AiContextSnapshot`
- Produces `sealed interface AiRecordDraft { FoodDraft, WeightDraft, WaterDraft, ExerciseDraft }`

- [ ] **Step 1: Write failing parser tests** covering all five kinds, fenced JSON, malformed JSON, missing fields, NaN/negative/oversized numbers and unknown record types.
- [ ] **Step 2: Write failing context tests** proving default scope excludes screening answers, notes, raw database and IDs; detail scope includes only enabled summaries; date/target/macros are deterministic.
- [ ] **Step 3: Run `:app:testDebugUnitTest --tests "com.joont.loseweight.domain.ai.*"` and confirm the new tests fail because the domain types do not exist.**
- [ ] **Step 4: Implement immutable domain models and strict `@Serializable` wire DTOs.** Convert wire DTOs into domain sealed types only after all value/range checks pass.
- [ ] **Step 5: Implement `AiEnvelopeParser` without accepting arbitrary extra actions.** A valid envelope may only be one of the five response kinds.
- [ ] **Step 6: Implement `AiContextBuilder` using local deterministic values only.** It never reads Room directly and never formats API keys or internal identifiers.
- [ ] **Step 7: Re-run the focused tests; then run `:app:testDebugUnitTest`.** Expected: all existing and new JVM tests pass.
- [ ] **Step 8: Commit**

```powershell
git add android/app/src/main/java/com/joont/loseweight/domain/ai android/app/src/test/java/com/joont/loseweight/domain/ai
git commit -m "wip(12-20 HH:mm): 新增 AI 协议与最小上下文"
```

### Task 2: 菜品营养解析、组合计算与来源规则

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/domain/ai/DishNutritionResolver.kt`
- Create: `android/app/src/test/java/com/joont/loseweight/domain/ai/DishNutritionResolverTest.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/domain/rules/NutritionCalculator.kt` only if a shared rounding helper is missing.

**Interfaces:**
- Consumes `DishEstimateDraft`, `RecipeComponentDraft`, local food candidates and optional existing custom dish.
- Produces `DishResolution(exactMatch?, components: List<ResolvedRecipeComponent>, totalNutrition, per100g, range, sourceSummary, requiresConfirmation)`.
- Produces `object DishNutritionResolver.resolve(draft, foods, existingCustomDish): DishResolution`.

**Tests:**
- [ ] Exact local dish/combo returns `LOCAL_DATABASE` and AI numbers are ignored.
- [ ] All components matched returns `LOCAL_COMPOSITION` and totals equal the sum of local component calculations.
- [ ] Partial match uses local values for matched items and `AI_ESTIMATE` only for missing components.
- [ ] Total cooked grams <=0, component grams sum invalid, NaN, negative or extreme per-100g values produce rejection.
- [ ] One bowl with standard portion produces editable serving and per-100g output; changing grams recalculates without mutating the original draft.

**Steps:**
- [ ] Write the table-driven failing tests.
- [ ] Run `:app:testDebugUnitTest --tests "com.joont.loseweight.domain.ai.DishNutritionResolverTest"` and confirm failure.
- [ ] Implement resolution order exactly as: exact local match → local component composition → AI补缺 → manual confirmation.
- [ ] Use `NutritionCalculator` for all rounding; add no second rounding implementation.
- [ ] Run focused tests, then `:app:testDebugUnitTest`. Expected: PASS.
- [ ] Commit

```powershell
git add android/app/src/main/java/com/joont/loseweight/domain/ai/DishNutritionResolver.kt android/app/src/test/java/com/joont/loseweight/domain/ai/DishNutritionResolverTest.kt android/app/src/main/java/com/joont/loseweight/domain/rules/NutritionCalculator.kt
git commit -m "wip(12-20 HH:mm): 实现菜品营养拆解解析"
```

### Task 3: API Key Keystore 保管与 AI 配置存储

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/data/ai/AiKeyVault.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/SettingsStore.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/AppPreferences` model inside `SettingsStore.kt`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/data/ai/AiKeyVaultTest.kt`

**Interfaces:**
- Produces `interface AiKeyVault { fun hasKey(): Boolean; fun saveKey(value: String); fun readKey(): String?; fun clear() }`
- Produces `AndroidAiKeyVault` using Android Keystore AES-GCM and app-private encrypted file.
- Adds `aiBaseUrl`, `aiModel`, `aiContextScope`, `aiConsentFingerprint` to `AppPreferences`.

**Steps:**
- [ ] Write an instrumented test for save/read/replace/clear, empty key rejection and corrupted blob returning no key without exposing contents.
- [ ] Run the test and confirm failure.
- [ ] Implement Keystore key creation/use; no key text enters `SharedPreferences`, DataStore, Room or file names.
- [ ] Extend settings sanitization/restore defaults without putting the Key in preferences or backup.
- [ ] Run connected test if emulator is available; otherwise record “未验证” and run compile.
- [ ] Commit

```powershell
git add android/app/src/main/java/com/joont/loseweight/data/ai/AiKeyVault.kt android/app/src/main/java/com/joont/loseweight/data/SettingsStore.kt android/app/src/androidTest/java/com/joont/loseweight/data/ai/AiKeyVaultTest.kt
git commit -m "wip(12-20 HH:mm): 增加 Keystore AI Key 存储"
```

### Task 4: OpenAI-compatible Provider、模型列表与连接测试

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/domain/ai/AiProvider.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/data/ai/OpenAiCompatibleProvider.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/data/ai/OpenAiCompatibleProviderTest.kt`

**Interfaces:**
- `AiProvider.listModels(config): AiModelsResult`
- `AiProvider.complete(config, messages): AiCompletionResult`
- `AiProvider.test(config): AiConnectionTestResult`
- Config contains `baseUrl`, `model`, `apiKey` only in memory; never persisted/logged.

**Steps:**
- [ ] Test HTTPS-only URL validation, normalized `/models` and `/chat/completions` paths, 401/403, 404, 429, 5xx, timeout, oversized response and no automatic retry.
- [ ] Test model list parse/search input and manual model ID fallback.
- [ ] Test that connection test sends a fixed short prompt and no health context.
- [ ] Run failing tests; implement with `HttpURLConnection`, IO dispatcher and cancellation propagation.
- [ ] Run focused tests and full JVM tests. Expected: PASS.
- [ ] Commit

```powershell
git add android/app/src/main/java/com/joont/loseweight/domain/ai/AiProvider.kt android/app/src/main/java/com/joont/loseweight/data/ai/OpenAiCompatibleProvider.kt android/app/src/test/java/com/joont/loseweight/data/ai/OpenAiCompatibleProviderTest.kt
git commit -m "wip(12-20 HH:mm): 接入 OpenAI 兼容 Provider"
```

### Task 5: Room v2、聊天与菜品组成、备份 v2

**Files:**
- Modify: `android/app/src/main/java/com/joont/loseweight/data/local/AppDatabase.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/local/Entities.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/local/Daos.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/data/local/Migrations.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/backup/BackupModels.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/backup/BackupCodec.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/backup/BackupValidator.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/data/backup/BackupRepository.kt`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/data/local/MigrationV2Test.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/data/backup/BackupV2Test.kt`

**Interfaces:**
- Adds `AiMessageEntity`, `AiMessageDao`; excluded from health backup.
- Adds `RecipeComponentEntity`, `RecipeComponentDao`; included in backup schema v2.
- `BackupCodec` writes schema v2 and continues decoding v1 by supplying empty `recipeComponents`.

**Steps:**
- [ ] Write migration test creating v1 database, applying v1→v2 and verifying existing tables/data unchanged plus new tables empty.
- [ ] Write backup tests for v1 decode compatibility, v2 custom recipe round-trip, AI message exclusion and API Key absence.
- [ ] Run tests and confirm failure.
- [ ] Implement migration/entities/DAOs and backup v2 whitelist.
- [ ] Update schema JSON and run Room/KSP compile.
- [ ] Run JVM and instrumented migration tests; expected PASS or explicit unverified note if device unavailable.
- [ ] Commit

### Task 6: AI 草稿事务、幂等应用与撤销

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/data/ai/AiRepository.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/data/ai/AiDraftApplier.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/data/ai/AiDraftApplierTest.kt`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/data/ai/AiRepositoryTransactionTest.kt`

**Interfaces:**
- `AiRepository.saveMessages`, `loadConversation`, `clearConversation`
- `AiRepository.applyDraft(conversationId, messageId, confirmedDraft): ApplyResult`
- `AiRepository.undoApply(messageId): UndoResult`
- `ApplyResult` is sealed with `Applied(entryIds)`, `AlreadyApplied`, `Rejected(reason)`.

**Steps:**
- [ ] Write pure planner tests for mixed meal/weight/water/exercise drafts, invalid item at position N causing no partial apply, duplicate apply and undo only generated IDs.
- [ ] Write Room transaction tests for apply/undo and restart persistence.
- [ ] Run tests and confirm failure.
- [ ] Implement one Room transaction for apply and one for undo; reuse existing module calculations and snapshot fields.
- [ ] Persist `appliedAtMillis` and generated IDs so duplicate clicks return `AlreadyApplied`.
- [ ] Run focused/full tests. Expected: PASS.
- [ ] Commit

### Task 7: AI 首次配置、无 Key 引导与模型选择 UI

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiSetupScreen.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiSetupUiState.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiAssistantViewModel.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/di/AppContainer.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/MainActivity.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/Onboarding.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/ui/ai/AiSetupStateTest.kt`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/ui/ai/AiSetupScreenTest.kt`

**Interfaces:**
- `AiAssistantViewModel.state: StateFlow<AiUiState>`
- Intents: `onEntry(source)`, `saveBaseUrl`, `saveKey`, `loadModels`, `selectModel`, `manualModel`, `testConnection`, `saveConsent`, `clearKey`, `clearChat`.
- `AiEntrySource { TODAY, QUICK_MENU, FOOD_NOT_FOUND, CUSTOM_FOOD }`
- `AiPendingAction { CHAT, ESTIMATE_DISH(query), FILL_CUSTOM_FOOD(draft) }`

**Steps:**
- [ ] Write state tests for no-key, invalid key, list failure/manual model, successful connection, consent required when endpoint/model changes, and pending action preservation.
- [ ] Write Compose test for no-key copy, primary/secondary actions and one-tap manual fallback for each source.
- [ ] Implement the setup screen with Base URL, masked Key, model search list, refresh, manual ID, connection test and consent disclosure.
- [ ] Keep AI entry clickable and preserve `pendingAction` across setup.
- [ ] Run tests and compile. Expected: PASS.
- [ ] Commit

### Task 8: 今日与快捷入口、AI 聊天页与进度问答

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiAssistantScreen.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiMessageComponents.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/MainScreen.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/RecordMenu.kt`
- Modify: `android/app/src/main/res/values/strings.xml`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/ui/ai/AiAssistantScreenTest.kt`

**Interfaces:**
- Entry points call `AiAssistantViewModel.onEntry(AiEntrySource.today/quickMenu)`.
- Chat composer sends user message through `AiRepository`, using `AiContextBuilder` snapshot shown in header.
- Cancellation stops request without retry; input remains after error.

**Steps:**
- [ ] Write Compose tests for Today entry, quick-menu row, context scope pill, empty suggestions, send/cancel/error and current model display.
- [ ] Implement entry wiring and full-screen chat page without adding a fifth tab.
- [ ] Show provider/model/context summary and link to setup/settings.
- [ ] Run tests and full JVM tests; manually inspect 100% and 200% font.
- [ ] Commit

### Task 9: 自然语言记录确认卡与撤销

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiRecordDraftCard.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiAssistantViewModel.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiAssistantScreen.kt`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/ui/ai/AiRecordDraftCardTest.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/ui/ai/AiDraftStateTest.kt`

**Interfaces:**
- Confirmation card edits meal/date/grams/portions/weight/water/exercise and calls `applyDraft`.
- Applied card shows saved link and `undoApply`.

**Steps:**
- [ ] Write state tests for partial missing fields, edit, cancel, duplicate apply, applied state and undo.
- [ ] Write Compose tests for mixed records, source badges, editable rows and confirmation button enabling.
- [ ] Implement record draft cards and irreversible-delete guard; AI delete drafts require an explicit confirmation card and are not part of MVP auto apply.
- [ ] Run tests and manual Chat flow with fake provider. Expected: PASS.
- [ ] Commit

### Task 10: 菜品估算、保存为我的菜品与搜索入口

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiDishEstimateCard.kt`
- Create: `android/app/src/main/java/com/joont/loseweight/data/ai/CustomDishRepository.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/ai/AiAssistantScreen.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/Dialogs.kt`
- Modify: `android/app/src/main/java/com/joont/loseweight/domain/rules/FoodSearchRules.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/ui/ai/AiDishStateTest.kt`
- Test: `android/app/src/androidTest/java/com/joont/loseweight/ui/ai/AiDishEstimateCardTest.kt`

**Interfaces:**
- `CustomDishRepository.saveDish(resolvedDish, components)` stores custom food + portions + recipe components transactionally.
- Search no-result and custom-food entry preserve query/draft through setup and return to `AiDishEstimateCard`.

**Steps:**
- [ ] Write tests for exact match, component match, AI estimate badge, range display, standard/small/large bowl and oil adjustment, only-record-once and save-as-dish.
- [ ] Write Room test proving custom dish re-search uses local saved dish and creates no AI request.
- [ ] Implement dish card, edit mode and save/record actions.
- [ ] Wire food search no-result and custom-food AI buttons.
- [ ] Run focused/full tests and manual 200% font walkthrough. Expected: PASS.
- [ ] Commit

### Task 11: 文档、隐私、验收与整分支验证

**Files:**
- Modify: `docs/需求文档.md`
- Modify: `docs/开发文档.md`
- Modify: `docs/原型简化项与安卓验收清单.md`
- Modify: `docs/前端视觉规范.md`
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/InfoScreens.kt`
- Modify: `android/app/src/main/AndroidManifest.xml`

**Steps:**
- [ ] Update data boundary from “INTERNET only GitHub updates” to “GitHub updates + user-triggered self-provided AI provider”.
- [ ] Add privacy copy for provider/model, sent context, Key storage, billing disclaimer, data deletion and no background upload.
- [ ] Add acceptance entries for no-key, model list fallback, chat, record drafts, dish estimate, my dish, data clearing and 200% font.
- [ ] Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

- [ ] Install debug APK on `emulator-5554`; verify no-key path, fake provider/chat, record confirm/undo, dish estimate/save, Key clear, model switch and 200% font.
- [ ] Record tests that require a real third-party provider as “未验证”, never claim pass.
- [ ] Run `git diff --check` and `git status -sb`; commit only this feature.

## Plan Self-Review

- Spec coverage: BYOK/Keystore, OpenAI-compatible provider, model list/manual ID, no-key setup, context minimization, chat, drafts, dish resolution, custom dishes, backup migration, privacy, accessibility and tests each map to at least one task.
- Type consistency: `AiProvider`, `AiEnvelopeParser`, `AiContextBuilder`, `DishNutritionResolver`, `AiMessageEntity`, `RecipeComponentEntity`, `AiRepository` and `AiAssistantViewModel` names are fixed across tasks.
- Review Focus tests added: malformed/extreme provider data in Tasks 1/2/4; no-key/model fallback in Task 7; pending action in Tasks 7/10; duplicate apply and atomic undo in Task 6; context/provider changes in Tasks 3/4/7.

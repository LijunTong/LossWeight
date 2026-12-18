# 餐次优先的记餐交互 · Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让「记一餐」先选餐次，再按该餐次加权呈现食物候选，并提供「这一餐常吃」快捷区，同时不改动食物库/种子/manifest/schema。

**Architecture:** 餐次偏好是纯展示排序策略，放 `domain/rules` 的纯 Kotlin 对象；`FoodSearchRules.filterAndSort` 增加可选 `meal` 参数，无参时行为逐字不变；UI 在 `AddFoodDialog` 顶部新增餐次分段与按餐次历史统计的常吃区。营养计算与快照完全不受影响。

**Tech Stack:** Kotlin + Jetpack Compose + Room + JUnit（`:app:testDebugUnitTest`）、Gradle 8。

**Spec:** `docs/superpowers/specs/2026-12-18-meal-first-food-picker-design.md`

## Global Constraints

- 依赖方向 `ui → domain → data`；新规则放 `domain/rules`，纯 Kotlin、无 Android/Room 依赖。
- 不改食物库 554 条、`foods_v1.json`、`manifest.json` 的字节与哈希；不改数据库 schema/迁移/备份格式。
- 用户可见字符串进 `res/values/strings.xml`；不在规则对象里放中文文案（规则只返回枚举）。
- 复用现有主题色与 `spring` 参数；触控目标 ≥48dp；正文卡片实色。
- **提交约定（项目级 AGENTS.md §6）**：本会话收尾只留一个 `wip(MM-DD HH:mm): …` 提交；各 Task 照常跑测试，统一在最后 Task 提交，且只 add 本轮文件。
- **他人在途改动**：`android/app/src/main/java/com/joont/loseweight/ui/MainScreen.kt`、`ui/RecordMenu.kt`、`ui/theme/Theme.kt` 有未提交改动，本轮**禁止修改与暂存**这三文件。
- 验证命令统一：`./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --offline --console=plain`（Windows 用 `.bat`）。

## 对设计文档的两处实现层收敛（供审阅，可否决）

1. **复用现有 `MealType` 枚举**，不新增设计文档伪代码里的 `MealKey`：`MealType`（`domain/model/PlanModels.kt:8-13`）已是纯 Kotlin、四值等价、自带 label，新增等价枚举会产生两套映射与转换，违反 DRY/YAGNI。计划中 `MealKey` 一律写作 `MealType`。
2. **餐次分段用 `SelectPill` 行 + 主题换色**，不复制 `MainScreen.kt:79` 的滑动指示器：`SlidingTabSpring` 是该文件的 private val，`Dialogs.kt` 无法复用，且该文件属他人在途改动不可触碰；`SelectPill` 已是主题化、≥48dp 的既有控件（`Dialogs.kt:434,460` 现用）。交互语义（餐次置顶、可改、带入加入动作）与设计文档一致，仅视觉载体从滑动指示器降为既有 pill。若坚持滑动指示器，需先单独确认允许改 `MainScreen.kt`。

## Review Focus

- **R1 无餐次回归**：`filterAndSort` 不传 `meal` 时行为必须与现在逐字一致——绑定在 Task 2 的「无餐次老测试全绿」步骤。
- **R2 习惯不被压制**：收藏低频食物即使餐次分为 0，也必须排在餐次分最高的非收藏食物之前——绑定 Task 2 的测试 4。
- **R3 关键词跨餐次冲突**：「面包」归早餐不归午餐、「鸡蛋」归早餐不归午餐、「鸡胸肉」归晚餐——绑定 Task 1 的 keyword 测试。
- **R4 默认餐次边界**：小时 4→DINNER、5→BREAKFAST、9→BREAKFAST、10→LUNCH、13→LUNCH、14→SNACK、16→SNACK、17→DINNER、21→DINNER、22→DINNER、23→DINNER；当天有记录取 `loggedAtMillis` 最大那条——绑定 Task 1 的 `mealForHour` 测试与 Task 3 的代码审阅。
- **R5 零历史与自定义食物**：某餐次零历史时不显示常吃区；自定义食物 `OTHER` 记一次后进入对应餐次的常吃区——绑定 Task 1 的 `frequentForMeal` 测试（不按 category 过滤）与 Task 3 的 UI 条件。

---

### Task 1: `MealSuggestionRules`（餐次权重、关键词、时间、常吃统计）

**Files:**
- Create: `android/app/src/main/java/com/joont/loseweight/domain/rules/MealSuggestionRules.kt`
- Test: `android/app/src/test/java/com/joont/loseweight/domain/rules/MealSuggestionRulesTest.kt`

**Interfaces:**
- Consumes: `com.joont.loseweight.domain.model.MealType`（`domain/model/PlanModels.kt:8-13`，四枚举值 BREAKFAST/LUNCH/DINNER/SNACK）。
- Produces:
  - `data class MealFoodUsage(val foodId: String, val mealType: String, val loggedAtMillis: Long)`
  - `object MealSuggestionRules`:
    - `fun categoryBonus(meal: MealType, category: String): Int`
    - `fun keywordOwner(name: String, aliases: List<String>, category: String): MealType?`
    - `fun keywordBonus(meal: MealType, name: String, aliases: List<String>, category: String): Int`
    - `fun suggestionScore(meal: MealType, name: String, aliases: List<String>, category: String): Int`
    - `fun mealForHour(hour: Int): MealType`
    - `fun frequentForMeal(entries: List<MealFoodUsage>, meal: MealType, limit: Int = 6): List<String>`

- [ ] **Step 1: 写失败测试 `MealSuggestionRulesTest.kt`**

表驱动，至少覆盖：
- `categoryBonus` 四餐次×代表类别：早餐 DAIRY/FRUIT/GRAIN=2、PROTEIN=1；午餐 GRAIN/PROTEIN/VEGETABLE/DISH=2；晚餐 PROTEIN/VEGETABLE/DISH=2、GRAIN=0；加餐 FRUIT/DAIRY/SNACK=2；未列类别（如 BEVERAGE/OTHER）=0。
- `keywordOwner("面包", emptyList(), "GRAIN") == BREAKFAST`（长词胜出，午餐「面」不得归因）；`keywordOwner("鸡蛋", emptyList(), "PROTEIN") == BREAKFAST`（同长「蛋」早餐 vs「鸡」午餐，类别权重 PROTEIN 早餐=1 午餐=2 → 按设计文档此例应归**午餐**？见下方决策）；`keywordOwner("鸡胸肉", ..., "PROTEIN") == DINNER`；`keywordOwner("白开水", ..., "BEVERAGE") == null`。
- `mealForHour` 用 R4 的 11 个边界值逐一断言。
- `frequentForMeal`：给 6 条 usage（跨餐次、同餐次不同次数与 `loggedAtMillis`），断言只返回目标餐次、按 count desc → lastUsed desc 排序、受 limit 截断；再断言一条 `mealType="SNACK"`、`category` 无关的 usage 能出现在 SNACK 结果里（证明不按 category 过滤）。
- `suggestionScore` 断言 = `categoryBonus + keywordBonus`，且 `keywordBonus` 仅当 `keywordOwner == meal` 时返回 3、否则 0。

**关键词冲突决策（消解设计文档 §关键词去冲突 的内部张力）**：设计文档写「同长时类别权重高者为归属，权重也相同则早餐优先」，但「鸡蛋」是我们明确要归早餐的用例，而 PROTEIN 类别午餐权重(2) > 早餐(1)，两者矛盾。实现按：**同长命中时以「早餐优先」裁决，类别权重仅用于提示食物归类的附加分、不参与关键词归属裁决**。于是「鸡蛋」→早餐、「鸡蛋（熟）」→早餐；计划采用此口径，`keywordOwner("鸡蛋", …, "PROTEIN") == BREAKFAST`。审阅时可否决并改为「类别权重优先」——但那样「鸡蛋」会归午餐，需同步改设计文档。

- [ ] **Step 2: 跑测试确认失败**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "com.joont.loseweight.domain.rules.MealSuggestionRulesTest" --offline --console=plain`
Expected: 编译失败，`MealSuggestionRules` 未定义。

- [ ] **Step 3: 实现 `MealSuggestionRules.kt`**

`categoryBonus` 用 `when(meal)` 内 `when(category)` 的二维表，值取设计文档表格。`keywordOwner`：按餐次维护关键词 list，遍历 name 与 aliases（trim + lowercase），对每条关键词做 `startsWith`，收集 (meal, 关键词长度)；取最大长度的那批，若唯一 meal 返回它，否则按固定优先 `BREAKFAST > LUNCH > DINNER > SNACK` 取一个。`keywordBonus` 与 `suggestionScore` 按 Interfaces 组合。`mealForHour(hour)`：`5..9→BREAKFAST`、`10..13→LUNCH`、`14..16→SNACK`、`17..23→DINNER`、`0..4→DINNER`。`frequentForMeal`：`filter { it.mealType == meal.name }` → `groupBy foodId` → 按 `(count desc, max(loggedAtMillis) desc, foodId asc)` 排序 → `take(limit)`。

- [ ] **Step 4: 跑测试确认通过**

Run: 同 Step 2。Expected: 全部 PASS。

---

### Task 2: `FoodSearchRules` 增加可选餐次加权

**Files:**
- Modify: `android/app/src/main/java/com/joont/loseweight/domain/rules/FoodSearchRules.kt:31-60`
- Test: `android/app/src/test/java/com/joont/loseweight/domain/rules/FoodSearchRulesTest.kt`

**Interfaces:**
- Consumes: Task 1 的 `MealSuggestionRules.suggestionScore(meal, name, aliases, category)`；现有 `FoodSearchCandidate`（`FoodSearchRules.kt:5-13`，已含 aliases）。
- Produces: `fun filterAndSort(candidates, query, filter, category, meal: MealType? = null): List<String>`（新参数追加在最后，带默认值，旧调用点无需改）。

- [ ] **Step 1: 在 `FoodSearchRulesTest.kt` 追加失败测试**

追加 4 个测试，断言都是返回 id 顺序：
1. **无餐次回归**：`filterAndSort(candidates, "", FoodFilter.ALL, null)` 结果与改动前一致（收藏 > 常吃 > 名称序，复用现有测试的数据构造）。
2. **餐次加权**：3 个普通食物，一个 GRAIN「米饭」、一个 BEVERAGE「白开水」、一个 OTHER「杂项」，`meal=LUNCH` 时「米饭」排最前；`meal=SNACK` 且无 FRUIT/DAIRY/SNACK 命中时三者恢复到 `categoryBonus=0` 后的既有顺序。
3. **习惯不被压制（R2）**：收藏低频食物 A（`isFavorite=true, usageCount=1`）与餐次分最高的非收藏食物 B（`GRAIN`, `meal=LUNCH`），断言 A 仍排在 B 前。
4. **关键词命中**：`meal=BREAKFAST`，食物「面包」(GRAIN)、「米饭」(GRAIN) 同无使用记录无收藏，断言「面包」在前（靠关键词分）。

- [ ] **Step 2: 跑测试确认新测试失败、老测试仍过**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "com.joont.loseweight.domain.rules.FoodSearchRulesTest" --offline --console=plain`
Expected: 新增 4 个测试编译失败（`meal` 参数不存在）；原有 5 个测试 PASS。

- [ ] **Step 3: 修改 `filterAndSort`**

在签名末尾加 `meal: MealType? = null`；在排序链中 `thenByDescending { it.lastUsedMillis }` 之后、`thenByDescending { if (needle.isEmpty()) 0 else matchRank(it, needle) }` 之前插入：
`.thenByDescending { if (meal == null) 0 else MealSuggestionRules.suggestionScore(meal!!, it.name, it.aliases, it.category) }`
其余排序项一字不改。

- [ ] **Step 4: 跑测试确认全绿**

Run: 同 Step 2。Expected: 5 个老测试 + 4 个新测试全部 PASS。

---

### Task 3: `AddFoodDialog` 餐次置顶与「这一餐常吃」

**Files:**
- Modify: `android/app/src/main/java/com/joont/loseweight/ui/Dialogs.kt:246-485`（`AddFoodDialog` 主体）
- Modify: `android/app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: Task 2 的 `filterAndSort(..., meal = meal)`；Task 1 的 `MealSuggestionRules.mealForHour(hour)`、`frequentForMeal(entries, meal)`、`MealFoodUsage`；现有 `State<AppUiState>` 的 `s.entries`/`s.foods`/`s.favorites`、`vm.addFood/addFoods`。
- Produces: 无新公开 API；仅 UI 行为变化。

- [ ] **Step 1: 加 strings.xml 文案**

新增 6 条：`meal_breakfast`=早餐、`meal_lunch`=午餐、`meal_dinner`=晚餐、`meal_snack`=加餐、`meal_frequent_title`=这一餐常吃、`meal_select_hint`=先选这一餐是哪一个。Dialogs.kt 顶部加 `androidx.compose.ui.res.stringResource` 导入，餐次标签用 `when (m) { BREAKFAST -> stringResource(R.string.meal_breakfast) ... }` 映射（不在 UI 里拼中文硬编码）。

- [ ] **Step 2: 默认餐次改为「最近一条 + 时间兜底」**

替换 `Dialogs.kt:255` 的 `meal` 初始值为：当 `s.entries` 中 `loggedEpochDay == day.toEpochDay()` 的记录非空时，取其中 `loggedAtMillis` 最大那条的 `mealType`（并校验属于 `MealType` 四值，否则回落时间推断）；否则 `MealSuggestionRules.mealForHour(LocalTime.now().hour)`。Dialogs.kt 顶部加 `java.time.LocalTime` 导入。

- [ ] **Step 3: 顶部餐次分段 + 常吃快捷区**

在 `Dialogs.kt:304`（header 的 Spacer 之后、`if (creatingCustom)` 之前）插入：非 `creatingCustom` 时显示 `SectionTitle(stringResource(R.string.meal_select_hint))` + 一行 `MealType.entries.forEach { SelectPill(label, meal == it.name, onClick = { meal = it.name }) }`（复用 `SelectPill`，主题色与触控尺寸已达标）。随后当 `!multiSelect` 时插入常吃区：`val frequentHere = MealSuggestionRules.frequentForMeal(s.entries.mapNotNull { e -> e.foodId?.let { MealFoodUsage(it, e.mealType, e.loggedAtMillis) } }, meal)`，非空则显示 `SectionTitle(stringResource(R.string.meal_frequent_title))` + 横向 `SelectPill`/小卡片行，点击复用现有选中逻辑（`selected=item; grams=默认份量; label=默认份量 label`）。餐次零历史时整块不显示（R5）。

- [ ] **Step 4: 把餐次传入排序，移除重复餐次选择**

`Dialogs.kt:260-275` 的 `FoodSearchRules.filterAndSort(...)` 调用末尾加 `meal = runCatching { MealType.valueOf(meal) }.getOrNull()`。删除 `Dialogs.kt:431-435`（单条份量页「放进哪一餐」）与 `Dialogs.kt:458-461`（多选底部餐次行）两处餐次选择 UI，加入动作（`:450`、`:473`）继续使用顶部 `meal` 状态。`EditFoodLogDialog`（`:488` 起）保持不动。

- [ ] **Step 5: 本地验证**

Run: `./gradlew.bat :app:assembleDebug --offline --console=plain`
Expected: BUILD SUCCESSFUL（Compose 编译与资源引用无误）。

---

### Task 4: 文档对齐、最终验证与单一提交

**Files:**
- Modify: `docs/原型简化项与安卓验收清单.md`（在验收记录追加一条）
- Modify: `docs/superpowers/specs/2026-12-18-meal-first-food-picker-design.md`（状态改为「已实现」）

**Interfaces:** Consumes: Task 1–3 的测试结果。

- [ ] **Step 1: 更新验收记录与设计文档状态**

验收清单追加：餐次优先交互已实现，列测试数量、命令、结果；明确「种子/manifest/schema 零改动、哈希不变」。设计文档第 4 行状态改为「已实现（2026-12-18）」，并在文末补一行实现收敛说明（复用 MealType、SelectPill 分段）。

- [ ] **Step 2: 跑完整验证**

Run: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --offline --console=plain`
Expected: JVM 单测全绿、Lint 0 错误、assembleDebug 成功。如实记录测试总数、Lint 警告数。人工走查（无模拟器证据则写「未验证」）：餐次切换后候选顺序变化、搜索仍命中、常吃区按餐次变化、多选/自定义回退路径正常。

- [ ] **Step 3: 单一提交**

先 `git status -sb` 确认只含本轮文件与他人三文件；`git add` 只加本轮新增/修改的文件（新规则、两个测试、FoodSearchRules、Dialogs、strings.xml、两份文档）；`git commit -m "wip(MM-DD HH:mm): 记餐改为餐次优先并加按餐次加权与常吃快捷区"`；`git log --oneline -1` 回显。绝不 `git add -A`、不提交他人三文件、不 push。

---

## Self-Review（写完计划后已核对）

- **Spec coverage**：设计文档 90-97 行改动清单逐项对应 Task 1（新规则+测试）、Task 2（filterAndSort+测试）、Task 3（Dialogs+strings）、Task 4（文档+验证）；无遗漏。两处实现收敛已在顶部标注。
- **Step scan**：每个 Step 是单一可检结果；测试 Step 给出断言，代码 Step 给出签名与文件路径。
- **Type consistency**：`MealType` 全程一致；`MealFoodUsage` 字段与 UI 映射一致；`filterAndSort` 新参数名 `meal` 全程一致。
- **Review Focus**：R1–R5 均绑定到具体测试/代码步骤。
- **Proportion**：计划围绕决策与断言，未写产品代码正文。

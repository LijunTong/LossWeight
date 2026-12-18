# 餐次优先的记餐交互 · 设计说明

日期：2026-12-18
状态：已实现（2026-12-18）

## 意图与为什么

用户在添加饮食记录时提出：先按早餐/午餐/晚餐/点心分类，再选食物，会更符合直觉——早餐吃鸡蛋牛奶、午餐吃主食肉类。目标是降低「今天吃了什么」的记录成本，让食物列表先呈现更符合该餐次的候选，同时不丢掉现有的搜索、收藏、常吃、多选、自定义食物能力。

## 目标 / 非目标 / 反目标

- 目标：餐次成为记餐流程的第一步；食物候选按餐次加权排序；每个餐次提供**按该餐次历史**计算的「这一餐常吃」快捷区。
- 非目标：不给食物库新增「适合哪一餐」字段；不改种子文件与 manifest 哈希；不改数据库 schema/迁移/备份格式。
- 反目标：不做成硬性过滤导致「早餐找不到米饭」；不编造营养或餐次依据；不说教「早餐应该吃什么」。

## 现状（代码事实）

- 餐次已有领域模型 `MealType { BREAKFAST, LUNCH, DINNER, SNACK }`（`android/app/src/main/java/com/joont/loseweight/domain/model/PlanModels.kt:8`）。
- `AddFoodDialog` 当前是「搜食物 → 选份量 → 最后选餐次」，餐次默认 `BREAKFAST`/`LUNCH` 仅看当天有无记录（`android/app/src/main/java/com/joont/loseweight/ui/Dialogs.kt:246,255,431`）。
- 搜索排序是纯 Kotlin `FoodSearchRules.filterAndSort(candidates, query, filter, category)`（`android/app/src/main/java/com/joont/loseweight/domain/rules/FoodSearchRules.kt:31`）；9 个类别标签在同文件 17-27 行。
- 自定义食物固定归类 `OTHER`（`android/app/src/main/java/com/joont/loseweight/data/HealthRepository.kt:289`）。
- 每个食物的历史使用次数与最近使用时间已在对话框内计算（`Dialogs.kt:257-259`）。
- 分段选择器的弹性动画已有复用模式 `SlidingTabSpring`（`android/app/src/main/java/com/joont/loseweight/ui/MainScreen.kt:79,262,1098`）。
- 现有单测 `android/app/src/test/java/com/joont/loseweight/domain/rules/FoodSearchRulesTest.kt` 覆盖排序、别名、类别、筛选。

## 约束

- 依赖方向 `ui → domain → data`，餐次加权规则放 `domain/rules`，纯 Kotlin、无 Android 依赖。
- 用户可见字符串进 `res/values/strings.xml`，不硬编码中文到规则对象（规则对象返回枚举 key，UI 层映射文案）。
- 遵守视觉规范：分段控件复用 `SlidingTabSpring` 与主题换色，触控目标 ≥48dp，正文卡片实色。
- 公式、阈值、单位换算只保留一份实现。餐次权重是**展示排序偏好**，不参与营养计算、不进预算、不进快照、不进备份。

## 方案（用户已选 A+：类别权重 + 关键词表）

新增 `domain/rules/MealSuggestionRules.kt`（纯 Kotlin，object）：

```
enum class MealKey { BREAKFAST, LUNCH, DINNER, SNACK }

object MealSuggestionRules {
    // 类别权重：餐次 → 类别 → 加分。未列出的类别 0 分（不被隐藏，只是不靠前）。
    fun categoryBonus(meal: MealKey, category: String): Int
    // 关键词表：命中名称/别名前缀给更高加分。集中维护，不碰食物数据。
    // 一条食物命中多个关键词时取最高分、不累加；长词优先，避免「面」抢走「面包」。
    fun keywordBonus(meal: MealKey, name: String, aliases: List<String>): Int
    // 默认餐次：按本地时间推断，返回 MealKey。
    fun mealForHour(hour: Int): MealKey
    // 从历史里取某餐次的常吃食物 id（usageCount 与 lastUsedMillis 参与）。
    fun frequentForMeal(entries, meal, limit = N): List<String>
}
```

权重与关键词的初始口径（集中在这一个对象里，便于复核与调整，不写入食物数据）：

| 餐次 | 类别加权 | 关键词（命中名称/别名前缀） |
| --- | --- | --- |
| 早餐 BREAKFAST | DAIRY/FRUIT/GRAIN +2，PROTEIN +1 | 鸡蛋、蛋、牛奶、酸奶、燕麦、粥、包子、豆浆、面包 |
| 午餐 LUNCH | GRAIN/PROTEIN/VEGETABLE/DISH +2 | 米饭、面、米粉、肉、炒、鸡、鱼、虾 |
| 晚餐 DINNER | PROTEIN/VEGETABLE/DISH +2，GRAIN +0 | 鱼、虾、鸡胸、豆腐、青菜、蔬菜、瘦肉 |
| 加餐 SNACK | FRUIT/DAIRY/SNACK +2 | 水果、酸奶、坚果、苹果、香蕉、橙子 |

`mealForHour`：5–10 早餐，10–14 午餐，14–17 加餐，17–22 晚餐，22–次日 5 点归到**晚餐**（深夜记餐多半是当天正餐后的补记，次日 5 点起转早餐）。仅作默认值，用户可一键改。当天已有记录时，默认取 `loggedAtMillis` 最大那条记录的 `mealType`（最近记的那一餐），替换旧的「有记录就 LUNCH」。

`FoodSearchRules.filterAndSort` 增加可选参数 `meal: MealKey? = null`：无餐次时行为与现在完全一致（老单测不改、不回归）。有餐次时排序链固定为（逐项降序）：

```
收藏/常吃档位 → usageCount → lastUsedMillis → 餐次得分 → matchRank → 名称 → id
```

即收藏与常吃的既有优先级完全不动；餐次分插在「最近使用」之后、「匹配度」之前——在习惯相近的候选里让符合当前餐次的食物靠前，但不会把用户高频/收藏的食物压下去。搜索命中时 matchRank 仍在餐次分之后，与现有测试「收藏和常吃优先于普通前缀命中」一致。

关键词去冲突：按关键词长度降序匹配，一条食物只取命中的**最高**加分、不累加。「面包」同时命中午餐「面」(1 字) 与早餐「面包」(2 字) 时长词胜出，归因早餐；「鸡蛋」的「蛋」(早餐) 与「鸡」(午餐) 同长时，以**类别权重高者为归属**，权重也相同则早餐优先——避免鸡蛋被静默归到午餐。

## UI 改动（AddFoodDialog）

1. 顶部标题下方先放餐次分段选择器（早餐/午餐/晚餐/加餐），复用 `SlidingTabSpring` 与主题换色；默认值用 `MealSuggestionRules.mealForHour(当前小时)`，但如果当天已有记录，默认到最近记录所在餐次（比「只看当天有无记录」更准）。
2. 餐次下方「你这一餐常吃的」横向快捷区：由 `frequentForMeal` **按 `mealType` 过滤** `s.entries` 后实时统计（与列表的全局「常吃」口径不同，文案明确为「这一餐常吃」）；点击直接填入份量（复用选中逻辑）；该餐次零历史时不显示该区。
3. 搜索框、类别 pill、常吃/收藏/多选/自定义按钮保持现有位置与行为，顺序上移到餐次选择器之后。
- 交互顺序：选餐次（可改） → 常吃快捷区 → 搜索/筛选 → 食物列表 → 选份量 → 加入（带入已选餐次）。
- 多选批量加入沿用顶部餐次，不再在底部重复选餐次（Dialogs.kt:460 的餐次选择移除，统一用顶部那一个）。
- 编辑已有记录（`EditFoodDialog`）保留底部餐次选择器不动，因为它改的是单条记录的餐次，语义不同。

## 可维护性（用户关注点）

- 食物库扩充：新条目只要带现有 9 类之一，自动纳入权重表，零维护。
- 自定义食物：`OTHER` 不参与加权；用户记过一次后，会出现在**对应餐次**的「这一餐常吃」里（按历史统计），零维护。
- 新增类别：只改 `MealSuggestionRules` 一处映射。
- 精确到单品：只改关键词表十几条，不碰 554 条食物数据。

## 改动清单

- 新增 `domain/rules/MealSuggestionRules.kt` 与对应单测 `domain/rules/MealSuggestionRulesTest.kt`：权重表、关键词、时间推断、常吃筛选的表驱动测试。
- 修改 `FoodSearchRules.kt`：函数签名加 `meal`/`aliases` 可选参数；`FoodSearchCandidate` 加 `aliases` 已在候选里，无需改 data class。
- 扩展 `FoodSearchRulesTest.kt`：无餐次时行为不变（回归）、有餐次时加权、关键词命中、搜索仍生效。
- 修改 `ui/Dialogs.kt` 的 `AddFoodDialog`：餐次选择器置顶并作为默认、常吃快捷区、把餐次传入排序。
- 新增文案到 `res/values/strings.xml`。
- 文档：本设计文档 + 验收清单补一条记录；不勾选既有 P0 完成项。

## 验证计划

- `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --offline --console=plain`，如实记录测试数量与结果。
- 人工走查（如无模拟器证据则写「未验证」）：餐次切换后候选顺序变化、搜索仍然命中、常吃区按餐次变化、多选/自定义食物回退路径正常。

## builder 复核后的决定（作者拍板，已并入正文）

builder 视角评审提出 4 个问题，逐条定死：

1. 常吃区口径：严格按餐次历史，不与全局「常吃」混用——契合用户「早餐鸡蛋牛奶、午餐主食肉类」的诉求。
2. 关键词冲突：取最长/最高命中、不累加；同长时类别权重兜底、早餐优先。
3. 排序链：明确为「收藏/常吃 → 使用频率 → 最近使用 → 餐次分 → 匹配度 → 名称」，消除原文自相矛盾。
4. 默认餐次：深夜归晚餐；当天已有记录取最近一条的餐次。

评审另提示：`res/values/strings.xml` 目前仅 4 条，现有中文多为 Kotlin 硬编码；新增文案按约束入 strings.xml，餐次标签需在 UI 层做 `MealType` 枚举 key → `stringResource` 映射。已纳入改动清单。

## 实现收敛说明（2026-12-18）

已按计划实现并通过 JVM 单测/Lint/构建。两处实现收敛：①直接复用现有 `MealType` 枚举（自带中文 label），未新增平行 `MealKey` 类型；②顶部餐次分段沿用现有 `SelectPill` 行而非引入新的滑动指示器，避免触碰他人正在改的 `MainScreen.kt`。另外，关键词归属的同长冲突最终按「早餐优先」固定裁决，类别权重只用于加权分、不参与归属裁决——这一点比上文第 2 条评审结论更明确，以本说明与已通过的 `MealSuggestionRulesTest` 为准。

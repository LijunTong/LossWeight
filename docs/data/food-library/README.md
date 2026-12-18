# 食物营养库 · 来源、方法与局限

> 生成日期：2026-12-18　版本：`usda-fdc-2026.12.18`　条目数：**554**

## 1. 这份数据是什么

面向「减肥」App 的本地种子食物库，覆盖谷薯主食、肉蛋水产、蔬菜、水果、乳品、
零食、饮品、油脂调味以及中式家常菜与减脂轻食碗。`android/app/src/main/assets/food/foods_v1.json`
是 App 直接导入的种子文件；`manifest.json` 提供版本、条目数、SHA-256 与来源许可。
本目录的 `provenance.csv` 逐条记录每个条目来自哪一条 USDA FDC 记录、或由哪些食材按什么配方算出。

## 2. 数据来源与许可

- **USDA FoodData Central（FDC）**，美国农业部公开数据，属美国政府作品，为公有领域（public domain），
  可自由商用与再分发，无需署名（署名仅作礼貌）。
  - **SR Legacy**（2018-04）：以 `sr_legacy_food` 记录为主，多为单一基础食材与部分餐厅菜。
  - **FNDDS 2021–2023**（survey_food CSV，2024-10-31 发布）：含大量混合菜、饮品、调味料与轻食沙拉。
- 数据下载自 FDC 官方数据集页 `https://fdc.nal.usda.gov/fdc-datasets/`，每个直接引用条目都在
  `provenance.csv` 中记录了 `fdc_id`、`data_type` 与 FDC 原始英文描述，可逐条回溯核对。
- 配方计算条目为本项目编写，营养值全部由上述 FDC 食材值推导，未引入任何第三方数据。

## 3. 统计

| 类别 | 条目数 |
| --- | --- |
| GRAIN | 86 |
| PROTEIN | 98 |
| VEGETABLE | 74 |
| FRUIT | 51 |
| DAIRY | 35 |
| SNACK | 41 |
| BEVERAGE | 44 |
| OTHER | 53 |
| DISH | 72 |
| **合计** | **554** |

其中：FDC 直接引用 **501** 条，基于 FDC 食材的配方计算 **53** 条。

## 4. 营养值口径

- 所有条目统一为**每 100 克可食部**的热量（kcal）与三大宏量营养素（g）。
- 热量取整数，宏量营养素取 1 位小数（四舍五入）。
- 份量（portions）为便于记录的常用估计（如「1 个鸡蛋 50 g」「1 碗米饭 150 g」），
  `isDefault=true` 为默认份量；不同品牌、产地与烹饪方式会有差异。
- FDC 原始值以 `kcal/protein/fat/carbs` 四项为准；FNDDS 的这些值是调查均值，含国人的
  日常美式中餐与西式食品，并不等同于中式家常菜。

## 5. 配方计算的方法

对于 FDC 没有直接条目的中式家常菜与减脂轻食碗，采用透明配方：

```
每 100 g 成品营养 = Σ(食材克数 ÷ 100 × 食材每100g营养) ÷ 成品熟重 × 100
```

- 食材营养值全部来自本库已登记的 FDC 条目（见 `provenance.csv` 的 `recipe_ingredients` 列）。
- 用油、糖、盐与调味料计入配方；成品熟重为常见家常做法假设（烹饪失水、部分油脂析出）。
- 这类条目的 `provenance_type=recipe`，均为**配方估算值，非实验室检测**。

## 6. 局限与待复核（重要）

1. **配方估算值待营养专业人员复核。** 用油量、熟重、可食部比例为常见假设，实际值因做法差异很大。
2. **近似品种已标注。** 例如「山药」对应 FDC 的 Yam（大薯）、「哈密瓜」对应 cantaloupe、
   「油麦菜」近似 romaine 生菜、「腐乳」对应发酵豆腐；逐条见 `provenance.csv` 的 `note` 列。
3. **不含膳食纤维、钠、糖、维生素与矿物质。** App 当前只展示热量与三大宏量；低钠、控糖、
   过敏等需求不能仅凭本库判断，请结合包装标签与专业意见。
4. **FNDDS 是调查数据。** 部分条目为餐厅/外卖/美式中餐均值，可能与家中做法不同。
5. **不替代权威成分表或医疗建议。** 本库用于记录与估算，不能作为临床营养依据。

## 7. 更新与复核流程

1. 新增或改动营养值必须有可追溯来源（FDC ID 或明示配方），先改本目录的 `provenance.csv` 与说明。
2. 修改任何条目后，重新生成 `foods_v1.json` 与 `manifest.json`，确保 `manifest.count` 与
   `sha256` 与文件一致；App 导入时会校验这两项，任何不一致都会拒绝导入。
3. 修改 `version` 会触发 App 重新导入，旧的 `demo_*` 内置项会被自动归档（不会删除用户记录）。
4. 涉及健康影响的营养值变化应提示营养专业人员复核。

## 8. 落地位置

- `android/app/src/main/assets/food/foods_v1.json` —— App 导入的种子文件
- `android/app/src/main/assets/food/manifest.json` —— 版本/条目数/哈希/来源/许可
- `docs/data/food-library/provenance.csv` —— 逐条来源追溯
- `docs/data/food-library/README.md` —— 本说明

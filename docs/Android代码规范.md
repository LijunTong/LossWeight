# 减肥 · Android 代码规范

| 项目   | 内容                                                          |
| ---- | ----------------------------------------------------------- |
| 版本   | v1.1                                                        |
| 更新日期 | 2026-12-18                                                  |
| 适用范围 | `android/` 正式工程：Kotlin、Jetpack Compose、Room、DataStore、协程与测试 |
| 基线   | 遵循 [TDD](开发文档.md) 的技术决定；本文件细化编码习惯，不改公式、表结构、依赖选型或安全阈值        |
| 当前状态 | 通用规范基线；`android/` 已有可构建的原生实现，编码按本规范与验收清单推进，本文示例不代替实际源码或验证证据 |

> 给第一次做 Android 的同学：先把代码写得**可预测、好读、可测**，再追求“高级”。Android 的难点通常不在语法，而在生命周期、主线程、异步取消、数据持久化和权限边界。以下规则按日常写代码的顺序排列，标「必须」的是合并底线，标「建议」的可以按上下文权衡。

## 1. 先建立六个心智模型

| 名词 | 它是什么 | 在本项目里怎么用 |
| --- | --- | --- |
| Composable | 用 Kotlin 函数描述 UI，状态变化时由 Compose 重组；不是“创建一次就一直保留的 View” | 页面拆成可预览、无副作用的函数；不要在里面直接写数据库 |
| 状态提升 / 单向数据流 | UI 不各自保存业务数据，而是接收不可变状态、把用户操作发出去 | `Event → ViewModel → UseCase/仓库 → 新 UiState → 重组` |
| ViewModel | 保管一个页面/路由的 UI 状态，跨配置变化存活；不是数据库，也不是万能工具类 | 调用用例/仓库、合并 Flow、产生事件；不持有 `Context` |
| Repository / UseCase | 仓库负责数据来源与映射；UseCase 负责需要跨仓库或事务的正式业务动作 | 纯计算优先放 `domain` 的规则函数/对象；只有跨表事务或复用流程才建 UseCase 类 |
| 协程 / `suspend` | 可挂起而不阻塞线程的异步写法；取消是正常流程的一部分 | UI 用 `viewModelScope`；业务暴露 `suspend` 或 `Flow`，不要回调套回调 |
| Room / DataStore | Room 把 SQLite 表和查询映射为 Kotlin；DataStore 存少量键值设置 | 表格是事实来源；UI 只拿领域模型，不直接拿 `Entity`/`DAO` |

遇到不确定的 Android API，先查项目实际版本对应的官方文档或做最小试验；不要凭旧博客记忆写已废弃 API，也不要在规范里补造 TDD 没定的库。

## 2. 底线原则

1. **正确与安全优先**：健康护栏、数据一致性、隐私不能被“先跑起来”牺牲。
2. **清晰胜过聪明**：命名直接、函数短、早返回、少嵌套；不为两处相似提前造框架。
3. **显式胜过隐式**：单位写进变量名；时间、随机 ID、调度器可注入；失败用类型表达。
4. **一致胜过个人喜好**：全工程一套格式、一套分层、一套结果与命名方式。
5. **可验证才算完成**：没有对应测试或走查证据的功能，不标“已完成/已通过”。
6. **只改需要改的**：不顺手重构无关代码，不引入当前不需要的抽象、依赖或注解。

## 3. 目录、分层与可见性

- 包名基线 `com.joont.loseweight`，源码位于 `android/app/src/main/java/com/joont/loseweight/`；目录按 TDD §3.1：`core/`、`domain/`、`data/`、`ui/`，UI 下按功能分 `today/`、`diary/`、`search/`、`weight/` 等。
- 依赖只朝内：`ui → domain`，`data → domain` 实现接口；`domain` 不 import Android、Room、Compose 或 `data` 包。`core` 只放确实跨层的基础能力，不能变成杂物间。
- 每个功能先按 TDD 放 `Screen.kt`（无状态 UI）、`ViewModel.kt`、`UiState.kt`；类多时再按职责拆文件，不要提前做大量空目录。
- 避免 `Utils.kt`、`Common.kt`、`Manager.kt` 这类按“什么都往里塞”命名的文件；工具放 `core/` 下具体职责文件，如 `core/time/TimeProvider.kt`。
- 类和函数默认 `private`；只给同模块真正需要的符号 `internal`，模块外才 `public`。不要为了方便测试把内部可变状态全公开。
- 文件按主题组织，不按“每文件必须多少行”凑数；一个文件若混合多个职责、难以一眼读完，就按职责拆。单文件建议控制在约 300 行以内，超出先看是否职责过多。

## 4. 命名规范

| 对象 | 规则 | 好例子 | 避免 |
| --- | --- | --- | --- |
| 包 | 全小写、语义分段、不用下划线 | `com.joont.loseweight.ui.today`、`com.joont.loseweight.domain.rules` | `TodayPage`、`com.loseweight.myapp2` |
| 类 / 接口 / 对象 / 枚举 | 大驼峰，名词或职责 | `EnergyPlanCalculator`、`FoodLogRepository`、`PlanRejectReason` | `Manager2`、`Helper`、无意义前缀 |
| Kotlin 函数 / 属性 / 参数 | 小驼峰，动词开头或名词 | `calculateDailyBudget`、`proteinG`、`loggedDate` | `doIt`、`a`、`temp`、`flag` |
| 布尔值 | 以 `is/has/can/should` 开头 | `isEligible`、`hasMedicalHistory`、`canApplyAdjustment` | `ok`、`status`、`enable` |
| 常量 | `const val` 用全大写下划线 | `MAX_AGE`、`KCAL_PER_KG` | `maxAge` 却声明为可变 `var` |
| 普通只读属性 | 小驼峰 `val`；不要因只读就全大写 | `private val formatter = …` | 到处写成 `VAL` 风格 |
| 回调 / 事件 | `onXxx`；状态属性用名词 | `onMealClick`、`onSaveWeight` | `click`、`clickListener1` |
| 单元后缀/前缀 | 单位进名字：`kcal`、`g`、`kg`、`cm`、`ml`、`millis`、`epochDay`、`percent` | `targetKcal`、`weightKg`、`loggedAtMillis` | 只写 `weight`、`time`、`value` 无法判断单位 |
| Compose 可组合函数 | 大驼峰；发 UI 的用名词，返回 `Unit` | `TodayScreen`、`CalorieBudgetCard`、`MealSection` | `renderToday`、`showCard`、返回 View 的 `buildX` |
| Compose 状态 | 名词或 `is/has` 布尔；事件 `onXxx` | `TodayUiState`、`isRefreshing`、`onAddFood` | `data`、`list1`、`onEvent` 泛到看不出意图 |
| 资源文件 | 小写下划线，前缀表类型 | `ic_add.xml`、`meal_breakfast.png`、`share_backup_sheet.xml` | `Icon1.svg`、`bg-new.png` |
| 字符串资源 key | `模块_语义`，不含序号 | `today_budget_remaining`、`weight_invalid_range` | `text1`、`string_23` |
| 测试类 | 被测对象 + `Test` | `EnergyPlanCalculatorTest`、`FoodLogDaoTest`、`TodayScreenTest` | `Test1`、`MyTests` |
| 测试方法 | 行为 + 条件 + 预期；可用反引号写可读描述 | `` `age below 18 returns ineligible` `` | `test1`、`testCalc` |

其他约定：

- 延续 TDD 的 `*Entity`（Room 表对象）、`*Dto`（序列化对象）、`*Repository`、`*UseCase`、`*UiState`、`*Event`、`*ViewModel` 后缀；领域模型不加技术后缀。
- 领域类型建议按 TDD 用值类避免单位混用，例如 `EntryId`、`FoodId`；不要到处传裸 `String` 而无法区分 ID 含义。
- 输入框草稿保持 `String`（如 `"60."` 是合法中间态）；提交校验通过后才转成领域数值，不把 UI 草稿塞进领域模型。
- 文件名与类名一致；一个文件通常一个顶层公开类。常量命名表达业务含义，不写神秘数字，如不要用 `1200.0` 代替文档里的常量引用。
- 缩写按词读：`Url`、`Id`、`Http` 风格的常规 Kotlin 命名优先于全大写缩写；已有领域缩写 `BMR`、`TDEE`、`MET` 作为概念名可保留可读形式。

## 5. Kotlin 编码规则

### 5.1 格式与语法

- 使用 4 个空格缩进，不用 Tab；大括号与语句同一行（K&R）；不写多余分号；文件末尾留一个换行；保持现有文件换行符与 UTF-8。
- 多行参数/列表/枚举使用尾随逗号，减少 diff 噪声；空行用于分隔逻辑段，不靠连续空行排版。
- 遵循 Kotlin 官方代码风格；优先用 Android Studio 自带格式化或 TDD 选定的 ktlint，不要同时启用互相打架的格式化规则。未定工具前不自行添加构建插件。
- 单行建议控制在约 100～120 字符；超长链式调用拆变量、拆函数，不硬压成一行。简单表达式函数可用 `=`；有分支、异常或副作用时用大括号。
- 不用通配符 import，不保留未使用 import；同名冲突用 `as` 别名并让别名仍可读。
- 字符串模板优于 `+` 拼接用户可见文字；用户可见文案最终必须进字符串资源，见第 10 节。

### 5.2 不可变、空安全与类型

- 默认 `val`，只在确有可变状态时用 `var`；数据模型用 `data class` 且属性不可变，集合优先暴露只读接口 `List`/`Map`。
- 不随意使用 `lateinit var`；仅为 Android 生命周期确实要求（如 `Application`/View 绑定初始化）使用，且保证使用前已赋值。可空类型只表达“确实可以没有”，不是懒得初始化。
- 禁止随手 `!!`。平台类型先判空；确实已由不变量保证时用 `requireNotNull` 并给出可定位信息，或局部非空值缓存。
- 预期内的校验失败（建档不合法、目标低于下限、份量超出限制）返回显式 `sealed` 结果/错误原因，不抛异常做正常流程。编程错误或不可恢复的数据损坏才用异常，并在边界翻译成安全状态。
- 用 `sealed interface` 表示有限结果、UI 事件等，配合穷尽 `when`，不为“以后可能扩展”预留无意义抽象类层级。
- 数值类型遵循 TDD：体重/宏量/系数等计算用 `Double`，不要在中间步骤随意降为 `Float`；显示时集中用共享舍入与格式化工具。舍入方式、精度与显示小数位遵循 TDD §5.1，不在 UI 里写自己的 `roundToInt`。
- 避免 `Double` 相等比较，边界/容差按 TDD 测试向量；展示值和用于计算的原始值分开，绝不用格式化后的字符串反算。
- 不滥用扩展函数隐藏依赖；扩展只添加与接收者强相关的小能力，不把数据库或全局状态藏进 `String.xxx()` 之类扩展。

### 5.3 函数与类

- 一个函数做一件可命名的事；优先早返回降低嵌套层级。建议单函数约 40 行以内，超出先检查是否混合了规则、映射与副作用。
- 参数超过三四个且经常一起出现时用命名清楚的不可变数据类；布尔位置参数易误读，必要时用枚举。
- 避免默认参数里写可变对象或调用昂贵逻辑；不要构造“万能工具类”，纯函数必要时放顶层文件。
- 继承优先用组合；数据类只承载不可变数据；需要类型安全标识时按 TDD 用值类，不把业务行为塞进随手的 `data class`。
- 重复三次以上再提取；两处相似但会朝不同业务演化时不强行抽象。规则计算以可读、可复算为先，不为炫技写链式一行流。

### 5.4 时间、随机与确定性

- 禁止在规则、ViewModel、仓库深处直接 `System.currentTimeMillis()`、`LocalDate.now()`、`UUID.randomUUID()`、`TimeZone.getDefault()` 等业务逻辑中读取隐式环境；通过可注入的时钟/时间提供者/ID 生成器获得，测试传固定值。
- “日志归属的本地日期”和“记录发生的 UTC 时间戳”是两种概念：按 TDD 使用 `epochDay` 与 `epochMillis`，跨时区/夏令时不要用自算毫秒偏移。
- 用户界面日期显示集中用格式化工具与中文 Locale；数据库中存稳定原始值，不存已格式化中文日期。
- UI key 用稳定记录 ID（UUID/业务 id），不要用可变列表下标作为业务标识。

## 6. 协程、Flow 与错误处理

### 6.1 调度与结构化并发

- 异步工作从生命周期作用域启动：ViewModel 用 `viewModelScope`，UI 层短暂挂起用 `rememberCoroutineScope` 或 `LaunchedEffect` 提供的协程作用域。业务层暴露 `suspend` / `Flow`，不自己启动 `GlobalScope`。
- 主线程只做轻量计算与 UI 更新。文件读写、繁重序列化、JSON 导入/SHA 校验、批量数据库操作等放 `Dispatchers.IO` 或 Room/suspend 约定线程；CPU 密集可放 `Default`。协程“挂起”不等于自动切线程。
- 调度器作为依赖注入（如 `ioDispatcher`/`defaultDispatcher`），测试用 `StandardTestDispatcher`/`runTest` 推进；不写 `Thread.sleep`、`delay(1000)` 赌时序，不靠 `runBlocking` 在 Android 主线程等结果。
- `coroutineScope`/`supervisorScope` 按失败策略选；子协程失败不能被随手吞掉；取消必须继续传播。捕获 `Throwable` 或使用 `runCatching` 包 `suspend` 时，必须在 `CancellationException` 上重新抛出，否则会破坏取消。
- 只用真正需要的调度器切换，避免层层 `withContext`；不要在 `synchronized` 里调用挂起函数。

### 6.2 Flow 与 UI 状态

- 冷 Flow 在 ViewModel 转为 `StateFlow<UiState>` 时使用 `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue)` 或 TDD 约定的等价策略，页面无观察者时不泄漏收集。
- 多个数据源用 `combine`/`map` 组合成唯一不可变 `UiState`；不要在 Composable 里逐个收集多个 Flow 再人工拼状态。
- 需要顺序异步初始化/事务的写操作用 `suspend` 函数或串行队列；不要用多个并发 `launch` 争同一份记录造成竞态。
- 数据变化引起的一次性导航/提示，可用事件通道或“带 ID 的状态 + 已处理标记”；不要让 Toast/Snackbar 在旋转后重复弹出。收集 UI 状态用生命周期感知的 `collectAsStateWithLifecycle()`。
- 调试可打简短日志定位，但禁止把 Flow 全量个人健康数据打进日志。

### 6.3 错误处理

- 分层翻译错误：数据层把 I/O、解析、校验异常翻译为数据结果/`DomainError`；领域层返回业务拒绝原因；UI 层把原因码映射成 PRD 规定的中文文案。不要把 SQLite 异常文本直接展示给用户。
- 有限业务结果用 `sealed interface`；不要用“返回 null 又悄悄成功一半”表示失败。部分失败（如导入校验失败）必须让整体结果明确失败且不产生半写入，遵循 TDD 事务要求。
- 只捕获你知道如何恢复的异常；捕获后至少记录安全上下文或转为用户可行动状态。不写空 `catch`、不写“catch 后吞掉继续”。
- `Result<T>`/自定义结果类型选一种并团队内一致；不要同一模块混用三种错误包装。

## 7. 架构与依赖注入约定

- 领域模型不放 Android 注解/Room `@Entity`/`@Serializable`（除非 TDD 明确将 DTO 置于数据层）；`data` 层用映射函数 `toDomain()` / `toEntity()` / `toDto()`，映射只做结构转换不做业务判断。
- 仓库接口定义在 `domain`，实现位于 `data`；命名 `FoodLogRepository`（接口）+ `RoomFoodLogRepository`（实现）。接口按调用方需要设计，不为了“以后换数据库”把每个 DAO 方法透传成接口。
- UseCase 仅用于跨表/事务或明确的复用业务流程，名字是动词短语如 `AddFoodEntriesUseCase`、`ApplyPlanAdjustmentUseCase`；纯计算公式不包成“每个函数一个 UseCase 类”。
- 手动依赖注入：在 `AppContainer` 中组装数据库、DataStore、调度器、时钟、仓库与用例；Application 持有应用级容器，ViewModel 用工厂/创建器拿依赖。不要在 Composable/ViewModel 里随手 `Room.databaseBuilder` 或新建第二份数据库实例。
- ViewModel 构造参数只接收用例、仓库、时钟等，不接收 `Activity`、`View`、`NavController` 或 `Context`；确需字符串等资源，用资源 ID 或领域原因码在 UI 映射，不把 `Context.getString` 塞进业务。
- 业务规则/用例返回结果，不直接操作导航；导航是 UI 对状态/事件的反应，由路由层决定去哪个页面。
- 每个组件只暴露最小接口；测试优先测公开行为，不为了测试反射私有实现。

## 8. Jetpack Compose 规范

### 8.1 状态与副作用

- 遵循状态提升：路由级容器连接 ViewModel 与无状态 `Screen`；`Screen` 接收 `uiState` 与 `onEvent`/回调，相同输入应呈现相同 UI，可在 `@Preview` 中直接构造。
- ViewModel 对外暴露只读 `StateFlow<UiState>`；禁止把 `MutableStateFlow`、可变集合或 `var` 字段暴露给 UI。UiState 用不可变 `data class` 与只读集合。
- Composable 内的 `mutableStateOf` 只用于纯 UI 瞬时状态（如是否展开本地提示、焦点草稿等）；需要跨配置保留的表单草稿用 `rememberSaveable` 或提升到 ViewModel，按生命周期语义选，不盲目全塞 ViewModel。
- `remember` 必须给正确的 key；`rememberCoroutineScope` 随离开组合取消，只用于 UI 触发的工作，不用于应继续完成的后台业务。无法由业务取消的保存动作应交给 ViewModel。
- 不在组合函数体中直接读写数据库/文件、发网络请求、改全局状态；用 `LaunchedEffect`、`DisposableEffect` 或 ViewModel 事件处理副作用，并给启动 effect 的稳定 key。
- 只为需要的值订阅；避免用 `derivedStateOf` 过度优化。大列表用 `LazyColumn`/`LazyRow` 并给稳定 `key`，不在 item 内嵌套同方向无限滚动容器。

### 8.2 组件设计

- 一个 Composable 只负责一块可命名界面；超过约 80～100 行先看能否按标题、卡片、行、图表拆小。拆组件为了可读和复用，不为“每个 Box 都建一个文件”。
- 所有可组合 UI 函数返回 `Unit`，不返回 View/数据；必填参数在前，`modifier: Modifier = Modifier` 放在首个可选参数位置，调用方传入的 `modifier` 应用到该组件根节点，不要丢弃。
- 不在组件内部写死颜色、字号、圆角、阴影和页面 padding，统一从 `LoseWeightTheme` 与 [前端视觉规范](前端视觉规范.md) 的语义令牌获取；不在业务组件直接使用 Material 默认紫色。
- 状态型组件（自己拿 ViewModel）与展示型组件分离，优先无状态版本以便测试。事件命名表达用户意图，如 `onMealClick`，不暴露 `onClick1`。
- 只有确实需要测量尺寸/绘制时用 `BoxWithConstraints`、`SubcomposeLayout`、`Canvas`；普通布局先走标准 `Row/Column/Box/LazyColumn`。图表可访问性按 TDD §7.3 合并摘要。
- 需要可变集合的稳定 UI 输入时使用不可变副本或 `ImmutableList` 等已选方案；不要为了让 Compose “看起来不重组”乱加 `@Immutable`，正确性优先于所谓性能技巧。

### 8.3 导航与生命周期

- 单 Activity；路由用 Navigation Compose 的类型安全写法（以工程实际导航库版本 API 为准），路由参数有明确类型，不拼裸字符串 URL。
- 底部四个一级目的地保持各自保存/恢复状态，重复点击当前项不叠加新页面；中央「＋」打开全局快捷记录面板（饮食、喝水、体重、运动），选择后进入对应表单或直接记录，喝水可撤回；计划从「我的」进入，按 PRD/TDD 的导航基线。
- 应用内面板只在其可见时消费返回键：全局记录面板可见时先收起并恢复「＋」图标；表单或系统对话框打开时交给最上层处理，不让已隐藏的面板重复响应返回。
- 表单/screen 若有未保存修改，处理系统返回：先提示或保存草稿，不静默丢失；恢复已保存数据/取消操作后正常返回。
- 返回栈与一次性事件的消费在路由层处理；Composable 不直接依赖 `Activity` 做导航；系统返回使用导航库/`BackHandler` 正确集成，不拦截所有返回。
- 预览与测试在无设备可用 JVM/Compose 测试替代；发版前仍需按 TDD 在真机核查生命周期、进程重建与权限行为。

## 9. 数据层：Room、DataStore、备份

### 9.1 Room

- 表名、列名、类型、主键、索引、外键、唯一约束按 TDD §4，不在实现时“顺手优化”改结构。Entity 与领域模型分离。
- DAO：观察数据用 `Flow<T>`；一次性读/写用 `suspend fun`；多步写用 `@Transaction` 或 `withTransaction`。不要在 DAO 返回 `LiveData`、`Cursor`、裸 Entity 给 UI。
- 读写事务必须覆盖完整业务单元，包括食物条目主表与营养快照等关联写；中途失败全部回滚。事务内不做慢 I/O、不调用外部挂起等待、不弹 UI。
- 数据库 export schema 打开，schema JSON 入版本库；每次版本升级写迁移并测试。release 禁止 `fallbackToDestructiveMigration`；迁移失败要显式处理，不能悄悄清库。
- 查询只取需要列/分页/限制，避免在主线程对全表排序或在循环里逐个查（N+1）；先用 EXPLAIN/基准或体积证据判断是否需要索引，所有索引按 TDD 或迁移评审。
- 写操作后以 Room 返回的 ID/数据库状态更新界面；同一记录最新体重等 upsert 语义按 TDD，不写“先删再插”导致 ID/审计丢失。

### 9.2 DataStore

- 少量键值设置（提醒开关/时间、引导状态等）用类型安全 `Preferences DataStore`/`Proto DataStore`（按 TDD 选），键集中定义，不散落字符串字面量。
- 更新用原子 `edit`/`updateData` 返回新值；不持有过期快照做读改写；不把大量记录或个人健康档案塞进 DataStore。
- 初始化读取不阻塞主线程；读取 I/O 异常按 TDD 处理，不能把损坏设置静默当默认值又覆盖用户数据。
- DataStore 与数据库需要一致性的事务（如清空全部）由专门用例协调，中途失败需可恢复并报告，不能各自独立删一半。

### 9.3 导入、导出与隐私

- 通过系统文件选择器/SAF 的 URI 与 `ContentResolver` 流读写，不申请广泛外部存储权限，不假定路径是本地 `File`；用完及时关闭流。
- 导出文件由用户主动选择保存位置；临时文件只放应用缓存并在成功后清理，不长期明文留在共享目录。导入先解析/校验完整性，再在事务中恢复；失败保留原数据不变。
- 不记录体重、饮食、筛查答案、备份正文；崩溃/错误信息也不带个人健康原文。调试日志统一短 tag `LoseWeight`，发布包不输出正文级调试信息。
- release Manifest 不申请 `INTERNET`，`allowBackup=false`；不自行添加相册/相机/定位/通讯录等权限。新增 `uses-permission` 必须回到 PRD/TDD 与验收清单评审。
- 不在代码、资源、日志、测试夹具写真实密钥或真实用户数据；截图/问题复现用合成数据。

## 10. 资源、字符串与依赖

- 用户可见文字统一放 `res/values/strings.xml`，按 `模块_语义` 命名；带参数用格式化占位符并保持语序完整，不把句子拆成多段拼接，不把中文文案写进 `domain`。
- 单复数/日期/数字用 Android 本地化资源与 `java.time`/TDD 选定格式器；界面默认简体中文，同时不硬编码仅适用于单一语言的字宽假设。
- 颜色/字体/形状/间距从主题令牌取；资源图片优先 vector drawable，命名 `ic_`/`img_` 按用途。大图/插画放密度无关方案并核查 APK 体积，原型 SVG 不无脑整包导入。
- 依赖统一从版本目录 `gradle/libs.versions.toml` 管理，锁定稳定版本，不用 `+`/SNAPSHOT 动态版本；KSP 与 Room/Kotlin 版本按 TDD 对齐。
- 引入任何依赖前说明：用途、维护与许可证、APK 体积影响、是否有平台/AndroidX 替代、为什么现在需要。TDD §1.2 排除的依赖不引入；不为一行扩展拖进整库。
- 不提交 `local.properties`、签名文件、keystore 密码、构建缓存；构建配置遵循 TDD，release 网络安全/备份/权限变化视为评审重点。

## 11. 测试规范

- 测试金字塔按 TDD §11.1：纯规则用 JVM 单元测试，覆盖阈值边界、刚好合格/不合格、取整、极端输入与反例；仓库事务用 Room 仪器/内存测试；关键用户路径用 Compose UI 测试；真机补权限、进程、通知、可访问性、大字体与备份恢复走查。
- 规则测试从 TDD 的公式和验收向量取预期，先手算/文档独立得出，不为让实现过而抄实现输出。每个 bug 修复尽量先写失败测试，复现后修。
- 测试名描述场景与预期，如 `age17_isRejectedWithAgeOutOfRange`；一个测试聚焦一个行为，测试体保持可读，不写几百行巨测。
- 注入固定 `Clock`/`TimeProvider`、固定时区、确定性 ID；不依赖真实当前时间、网络、外部文件路径、执行顺序或机器时区；异步测试用 `runTest` + 虚拟时间推进，不 `sleep`。
- 协程测试的 `TestDispatcher` 共享同一 `TestScheduler` 或按官方推荐配置；断言 Flow 用 Turbine 等 TDD 选定工具，收集与取消都要验证。
- 只 mock 真正的边界（时钟、系统端口、慢外部服务）；不要把领域规则全 mock 导致测试只验证自己。Room 用内存数据库/受控迁移测试，不用假 DAO 冒充事务测试。
- Compose 测试优先按语义/文本/角色查找并断言可见状态，不依赖像素坐标或易碎截图；关键页面至少验证主要交互、空/错/边界与可访问性标签。
- 不为追覆盖率写无断言“执行一遍”的测试；核心规则的边界覆盖是底线，不以行覆盖率数字替代行为证据。
- 未运行或环境不足时明确写「未验证」及原因；不得删测试、跳测试或改断言来获得绿色结果。

## 12. 提交前自检与常见反模式

### 12.1 提交前自检

- [ ] 改动只在本次范围；命名、格式、import、包与 TDD 分层一致。
- [ ] 规则计算无重复实现、无隐藏当前时间/随机、无 UI 侧重新舍入；舍入/边界向量单测通过。
- [ ] 主线程无阻塞 I/O；协程随生命周期取消；无 `GlobalScope`、乱用 `runBlocking`、吞取消/异常。
- [ ] UI 状态不可变、单向；无 Composable 内业务副作用；颜色/字号/间距走令牌。
- [ ] Room/schema/迁移/备份版本同步；写操作原子；日志与临时文件不泄漏健康数据。
- [ ] 用户文案在资源中；空/加载/错误/无权限/大字体等适用状态已考虑。
- [ ] 运行了应跑的格式、单测、Lint、构建/相关设备测试并如实报告；验收清单只在有证据后勾选。

### 12.2 常见反模式 → 正确做法

| 不要这样 | 改为 | 为什么 |
| --- | --- | --- |
| `GlobalScope.launch { repo.save() }` | `viewModelScope.launch` 或业务暴露 `suspend` 由调用方作用域执行 | 避免页面销毁后仍在跑、无法取消或泄漏 |
| 在 Composable 函数体里 `launch`/直接调用 `repository` | 事件交 ViewModel；必要的 UI effect 放 `LaunchedEffect` | 重组会反复执行组合体，导致重复写/闪烁 |
| `val x = maybe!!` | 显式判空、早返回或带原因地 `requireNotNull` | 崩溃不可控，空安全形同虚设 |
| `catch (e: Exception) { }` | 处理可恢复错误并向上传播取消，其他在边界映射 | 吞错误会让用户以为保存成功 |
| `runCatching { repo.save() }` | 明确业务结果，取消必须重新抛出 | `runCatching` 也会捕获协程取消 |
| 在 UI 写 `String.format("%.1f", weight)` 当作领域舍入 | 用 TDD 的统一舍入/格式化工具，原始值另存 | 双份规则会漂移，格式化值不可反算 |
| 在 Composable 里写 `Color(0xFF...)`、`16.dp` 到处飞 | 从 `LoseWeightTheme`/令牌取语义值 | 保证一致性、可维护与后续主题化 |
| 到处 `System.currentTimeMillis()` 或 `LocalDate.now()` | 注入时间提供者，测试固定时钟 | 规则可复现，跨时区/边界可测 |
| ViewModel 接收 `Context` / `Activity` | 只接收仓库/用例/纯依赖；资源映射在 UI | 防泄漏与生命周期错误 |
| 直接在界面 `Room.databaseBuilder(...)` 或 DAO 到处 new | `AppContainer` 单例组装并注入 | 多实例、迁移和事务管理会失控 |
| `fallbackToDestructiveMigration()` 图省事 | 写迁移 + MigrationTestHelper 测试 | 正式版会静默清空用户健康数据 |
| UI 文案硬编码、错误直接显示堆栈/SQL | 字符串资源 + 原因码映射的温和可行动提示 | 本地化与安全，不让用户背技术术语 |
| 测试里 `Thread.sleep(500)`、断言当前日期 | 虚拟时间/固定时钟/可注入调度器 | 抖动、跨时区失败、掩盖竞态 |

## 13. 与 TDD 的关系

- 本规范提供的是通用写法；**具体版本、库选型、表结构、公式与阈值、权限、测试命令、目录归属仍以 TDD 为准**。
- 如果本规范与 TDD 冲突，按 [AGENTS.md](../AGENTS.md) 的冲突流程登记并同步修正，不在代码里“两边都留一套”。
- Android 工程创建后，把实际启用的格式化/Lint/测试配置与命令补记到 TDD 对应章节；本文不预先声称任何 Gradle 任务已配置或运行通过。

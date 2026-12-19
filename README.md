# 减肥 · LossWeight

一个本地优先的 Android 减脂管理应用：先算出一个温和的每日预算，再记录每天吃了什么、动了多少、喝了多少水、体重怎么变，最后按周回看，而不是盯着一个数字焦虑。

## 它是什么

- **给想慢慢减重的人**：目标是每周小幅下降，不追求速成，不承诺医疗效果。
- **本地优先**：没有账号、没有云同步、没有广告或统计 SDK，所有数据只存在你自己的手机上。
- **安全在前**：基础代谢、预算下限、筛查红旗等规则放在领域层，命中红旗时不会生成减脂计划，只引导记录。
- **诚实**：数据不足就说不足，运动消耗不回补摄入预算，拒绝调整时也不羞辱、不制造焦虑。

## 功能一览

| 模块 | 内容 |
| --- | --- |
| 引导 | 同意页、档案（年龄/性别/昵称）、身体数据、活动量、安全筛查（怀孕/哺乳题只对女性出现）、计划预览 |
| 今日 | 每日预算与大号数字、四餐分段环、今天还差（饮水/步数/运动/体重）、四餐摄入、下一顿建议 |
| 记录 | 最近 7 天日期条、饮食明细（按四餐分组）、饮水、运动，可编辑/删除 |
| 记一餐 | 食物搜索、分类筛选、常用/收藏/多选/自定义食物、份量与餐次 |
| 趋势 | 体重/腰围折线、目标进度、7/30/90 天柱状图、周回顾 |
| 我的 | 计划详情、本周回顾、日常目标（饮水/步数/运动）、外观（跟随系统/浅色/深色）、数据与提醒、备份恢复、CSV 导出、更新检查 |

## 界面预览

浅色 / 深色跟随系统，也可以在「我的 → 外观」里固定。

| 今日 | 记录 |
| --- | --- |
| <img src="design/v2/shots/today-light.png" width="260" alt="今日页"> | <img src="design/v2/shots/record-light.png" width="260" alt="记录页"> |

| 本周回顾 | 计划详情 |
| --- | --- |
| <img src="design/v2/shots/review-light.png" width="260" alt="本周回顾"> | <img src="design/v2/shots/sub-plan-light.png" width="260" alt="计划详情"> |

| 我的 | 记一餐（深色） |
| --- | --- |
| <img src="design/v2/shots/me-appearance-light.png" width="260" alt="我的"> | <img src="design/v2/shots/food-dark.png" width="260" alt="记一餐"> |

## 技术栈

Kotlin · Jetpack Compose（Material 3）· Room · DataStore · WorkManager · Navigation Compose · kotlinx.serialization / coroutines。
单 Activity、单 `app` 模块，依赖方向 `ui → domain → data`，手动 `AppContainer` 注入。

## 目录结构

```
android/                    Android 工程（Gradle 根，模块 :app）
  app/src/main/java/com/joont/loseweight/
    data/                   仓库、Room、设置、备份、食物库、更新
    domain/                 纯 Kotlin 规则（能量、筛查、趋势、下一顿）
    ui/                     Compose 界面与 ViewModel
  app/src/test/             JVM 单元测试
  app/src/androidTest/      仪器测试
  app/schemas/              Room schema 快照
docs/                       需求、技术设计、规范与验收清单
design/                     M0 HTML 原型与设计资产（参考，不是生产代码）
AGENTS.md                   协作约定与项目红线
```

## 开发环境

- **JDK 17+**（工程以 Java 17 为目标；本机使用 Eclipse Temurin）
- **Android SDK**：compileSdk / targetSdk 36，minSdk 26（Android 8.0）
- **设备**：真机或模拟器均可
- SDK 路径写在 `android/local.properties` 的 `sdk.dir`，或设置 `ANDROID_HOME`

## 构建与运行

```powershell
cd android
.\gradlew.bat :app:assembleDebug

# 安装到已连接的设备
adb install -r app\build\outputs\apk\debug\LoseWeight-v<版本>-android36.apk
```

> 调试包文件名由版本号生成（例如 `LoseWeight-v0.2.2-android36.apk`），不是默认的 `app-debug.apk`。

常用命令：

```powershell
.\gradlew.bat :app:testDebugUnitTest       # JVM 单元测试
.\gradlew.bat :app:lintDebug               # 静态检查
.\gradlew.bat :app:assembleDebug           # 调试包
.\gradlew.bat :app:connectedDebugAndroidTest  # 仪器测试（需设备）
```

## 版本与发布

- 版本信息在 `android/app/build.gradle.kts`：`appVersionName`（如 `0.2.2`）与 `versionCode`（每次发布递增）。
- **Release 签名**从 `android/local.properties` 读取，四项缺一不可：
  `releaseStoreFile`、`releaseStorePassword`、`releaseKeyAlias`、`releaseKeyPassword`。
  缺少时仍可构建未签名的 release 包。
- 发布流程：
  1. 更新 `appVersionName` 与 `versionCode`；
  2. `.\gradlew.bat :app:assembleRelease`；
  3. 在 GitHub 仓库（`LijunTong/LossWeight`）创建 tag `vX.Y.Z` 的 Release，并上传 APK；
  4. 已安装的应用在启动时读取 `releases/latest` 检查更新，提示后可跳转「版本与许可」下载安装。
- 目前没有 CI，构建与发布都在本地完成。

## 数据与隐私

- 所有记录都存在本机的 Room 数据库里，`allowBackup=false`，没有云端。
- `INTERNET` 权限只用于读取 GitHub 公开的发布信息并下载安装包，不上传任何健康数据。
- 备份与 CSV 导出生成的文件由你自己保管。
- 本应用是自我管理的参考工具，不构成医疗诊断或治疗建议。

## 文档

- [需求文档](docs/需求文档.md) · [开发文档](docs/开发文档.md)
- [前端视觉规范](docs/前端视觉规范.md) · [Android 代码规范](docs/Android代码规范.md)
- [原型简化项与安卓验收清单](docs/原型简化项与安卓验收清单.md)
- [AGENTS.md](AGENTS.md)：协作流程、红线与完成定义

## 许可

本项目采用 [MIT 许可证](LICENSE)。应用内使用的 Kotlin、AndroidX、Room、WorkManager 等开源组件，各自遵循其许可证。

package com.joont.loseweight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import com.joont.loseweight.BuildConfig
import com.joont.loseweight.data.POLICY_EFFECTIVE_DATE
import com.joont.loseweight.data.PRIVACY_VERSION
import com.joont.loseweight.data.USER_NOTICE_VERSION
import com.joont.loseweight.data.update.UpdateWorkState
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AmberInk
import com.joont.loseweight.ui.theme.AppShapes
import com.joont.loseweight.ui.theme.AppSpacing
import com.joont.loseweight.ui.theme.Bg
import com.joont.loseweight.ui.theme.Green700
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper

enum class InfoDoc(val title: String) {
    PRIVACY("隐私政策"),
    NOTICE("用户须知"),
    ABOUT("版本与许可"),
}

/** 本地静态说明页，不联网拉取内容，也不包含任何个人健康记录；版本页可发起更新检查与下载。 */
@Composable
fun InfoScreen(
    doc: InfoDoc,
    onBack: () -> Unit,
    updateCheck: UpdateUiState = UpdateUiState(),
    updateWork: UpdateWorkState = UpdateWorkState(),
    onCheckUpdate: (() -> Unit)? = null,
    refreshUpdateOnOpen: Boolean = true,
    onDownloadUpdate: (() -> Unit)? = null,
    onCancelDownload: (() -> Unit)? = null,
    onInstallUpdate: (() -> Unit)? = null,
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(doc, refreshUpdateOnOpen) {
        if (doc == InfoDoc.ABOUT && refreshUpdateOnOpen && !updateWork.enqueued && updateWork.localPath == null) {
            onCheckUpdate?.invoke()
        }
    }
    val sections: List<Pair<String, String>> = when (doc) {
        InfoDoc.PRIVACY -> listOf(
            "适用范围" to "本政策适用于 Android 应用「减肥」当前版本（${BuildConfig.VERSION_NAME}）。政策版本：$PRIVACY_VERSION；生效日期：$POLICY_EFFECTIVE_DATE。",
            "我们处理什么" to "只处理你主动在本机输入或选择的数据：称呼、年龄、性别、身高、体重、腰围、目标、活动量、筛查状态/命中码/规则版本/时间（不保存逐题回答）、计划与调整记录、饮食饮水、步数、运动、周回顾、提醒与外观设置、我的菜品及配方。AI 功能还会在本机保存服务商、服务地址、模型 ID/显示名称、模型展示勾选、摘要范围、聊天消息和 API Key。应用另保存脱敏诊断日志，只含时间、应用版本、模块、处理阶段、错误代码、静态原因和异常类名，不含聊天正文、健康数值、服务地址、模型名或 API Key。经你授权后，仅在本机读取计步传感器估算当天步数，不留存原始传感器明细。不读取通讯录、位置、相册、麦克风等数据，不做广告画像或埋点。",
            "AI 助手与第三方服务" to "AI 助手使用你自行提供的 API Key，由你选择的服务商直接处理请求，不经过本应用自建服务器。只有你主动发送消息、测试连接或让 AI 估算菜品时才会联网：普通饮食记录会附带基础摘要，含每日目标、当前/目标体重、近 7 日变化、今日摄入与蛋白质；普通知识问题不附带本机摘要；需要结合记录的自由分析问题会先只发送问题文本，由 AI 判断是否需要本机记录，AI 返回需要后再由你确认，确认后才按当前任务发送今日餐次、饮水、运动、体重趋势、有效饮食日和阶段回顾依据，用于在聊天内生成有事实引用和受限 Markdown 的总结。另行开启本机食物候选后，仅在“早餐吃什么 / 午餐吃什么 / 晚餐吃什么”等下一餐快捷任务时最多发送 5 个候选食物的名称、默认份量和该份营养，不发送内部食物 ID、完整食物库或搜索历史。连接测试只发送固定短句，不附健康摘要。服务商如何保存和处理数据受其自身隐私政策约束。",
            "联网与更新" to "进入主界面后，应用会读取 GitHub 公开仓库的最新 Release 信息，用于判断是否有新版本；该请求不包含健康或 AI 数据。只有你确认后才会下载安装包，并交给 Android 系统安装器处理。下载到应用私有缓存的安装包在安装完成、删除或确认版本已过期后自动清理。应用没有账号、云同步、广告、统计、崩溃上报或其他遥测服务。",
            "数据存在哪里" to "健康记录、计划、我的菜品与 AI 聊天保存在应用私有数据库；一般设置与模型显示配置保存在应用私有偏好设置；API Key 使用 Android Keystore 密钥以 AES-GCM 加密后保存在应用私有目录。系统云备份与 adb 备份均关闭。应用私有目录仍受设备锁屏和你授予的系统权限保护，无法承诺绝对安全。",
            "保存多久" to "本机记录、计划与聊天保存到你主动删除、使用「清空全部本地数据」、清除应用数据或卸载应用为止；AI 功能的服务地址、模型名和 API Key 也会按对应清除操作删除。诊断日志默认保留 30 天，可选择 7/30/90 天，最多保留 500 条；到期、超过上限或清空全部本地数据时自动删除。API Key 保存到你使用「清空全部本地数据」、清除应用数据或卸载应用为止；更新安装包在安装完成、取消或确认过期后删除。导出到其他位置的文件由你自行管理和删除。",
            "导出与删除" to "你可以在「我的」导出完整备份、未加密的明细 CSV 包或系统诊断日志，并从完整备份恢复。完整备份包含健康记录、计划、同意版本、一般设置、我的菜品及配方，以及非敏感 AI 配置（服务商、服务地址、模型与摘要范围）；不包含 API Key、AI 聊天正文、AI 会话标识、诊断日志或日志保存期限设置。CSV 仅供自行查看，不能导回。系统日志为未加密 JSONL，只在应用内生成并通过系统文件选择器保存，不上传，也不在页面中展示日志正文。清空全部本地数据会删除本机数据库、设置、聊天、自定义菜品、诊断日志、提醒和 API Key，已导出的文件不会自动删除。",
            "健康筛查" to "筛查只保存状态、规则命中码、规则版本与时间，不保存逐题回答。命中风险时不生成减脂计划，仅可按提示咨询专业人士或进入仅记录模式。重新筛查会替换原状态并停用不再适用的计划。",
            "权限与可拒绝项" to "通知权限仅用于你主动开启的本地提醒和更新下载进度；活动识别权限仅用于本机计步，拒绝后仍可手动填写步数；网络权限仅用于 GitHub 更新和你主动触发的 AI 请求；前台服务仅用于后台完成你确认的更新下载；安装未知应用权限只用于把已下载安装包交给系统安装器。拒绝可选权限不影响核心记录。",
            "未成年人" to "本应用不是面向未成年人的减重工具，不提供针对未成年人的减重方案。若年龄不符合适用范围，筛查会停止生成计划。",
            "你的选择与联系" to "提醒默认关闭并可随时撤回；你可以清空 AI 聊天、清空全部本地数据或拒绝可选权限。对隐私或数据有疑问，请通过提供此安装包的项目维护者反馈。若未来版本改变数据处理方式，会更新政策和用户须知；政策版本变化后需要重新阅读并确认。",
        )
        InfoDoc.NOTICE -> listOf(
            "这不是医疗服务" to "「减肥」提供本地记录、估算与自我管理参考，不诊断疾病，也不替代医生、注册营养师或其他专业人士的意见。",
            "先看安全筛查" to "开始计划前请如实完成筛查。命中风险、存在饮食障碍困扰、处于孕期或哺乳期、或有医学营养治疗需要时，不生成减脂计划；请先咨询专业人士。",
            "数字与食物数据是估算" to "基础代谢、每日预算、运动消耗、趋势摘要和 AI 建议均基于公式、记录或模型生成，存在误差。内置食物中，200 条菜品为项目生成的 AI 粗略估算，77 条水果/零食/饮料来自 USDA FoodData Central 公开数据，6 款汉堡为库内食材配方估算；均不是实验室检测、包装标签或具体商品检测值，尚未经营养专业人员复核。实际用油、做法和份量会造成差异，记录前请核对并调整克数。",
            "AI 助手的使用边界" to "AI 助手由你自行配置 API Key 并直接连接所选服务商。模型可能识别错误、估算偏差、遗漏信息或生成不准确内容；涉及记录时，应用会先展示草稿，只有你确认后才写入，请检查食物、餐次、克数和日期。AI 不能用于诊断、处方、药物调整或替代专业人员；不使用 AI 也可继续全部手动记录功能。",
            "更新与安装" to "应用会读取 GitHub 公开版本信息，只有你确认后才下载安装包。安装由 Android 系统完成，需要你允许本应用安装未知来源应用。新版本安装完成、取消安装或安装包版本不再高于当前版本后，缓存安装包会被自动清理。",
            "不要追求过快" to "不适、头晕、乏力、情绪困扰或饮食失控持续出现时，请停止减重计划并寻求专业帮助。不要用极端节食或过量运动弥补某一天的超额。",
            "需要立即帮助" to "如果你或他人正处于危急状况，或存在自伤、催吐、极端节食等风险，请立即联系当地急救或心理危机支持服务，不要只依赖本应用。",
            "你的数据由你掌控" to "应用无账号、无云同步、无广告或统计；除 GitHub 公开更新外，只有你主动使用 AI 时才会把对话、当前任务事实和已开启的候选直接发送给你配置的服务商。建议反馈、明确食物避让和系统诊断日志仅保存在本机，不进入健康备份或 CSV，也不会上传项目方；诊断日志不记录聊天正文、健康数值、服务地址、模型名或 API Key。卸载或清空后记录不可找回；请自行决定是否导出并妥善保管备份或日志文件。",
        )
        InfoDoc.ABOUT -> listOf(
            "应用许可" to "应用源代码采用 MIT License，版权归 LijunTong（2026）所有。许可证允许使用、复制、修改和分发，但须保留版权与许可声明；软件按“现状”提供，不附带明示或默示担保。",
            "食物与运动数据" to "内置食物库版本：foods-2026.12.28-v7，共 283 条（100 条中餐 AI 估算、100 条西餐 AI 估算、6 条汉堡配方估算、77 条 USDA 水果/零食/饮料）。AI 与配方营养值为粗略估算，USDA 条目为公开成分数据；均未经临床/营养专业人员复核。运动 MET 值同样用于粗略估算。",
            "开源组件" to "应用使用 Kotlin、kotlinx.coroutines、kotlinx.serialization，以及 AndroidX（Core、Lifecycle、Activity、Compose UI、Material 3、Animation、Material Icons、Room、DataStore Preferences、WorkManager、Navigation）等组件。上述组件按 Apache License 2.0 授权，版权归各自项目所有；分发时应保留对应版权与许可声明。应用不包含广告、统计或崩溃上报 SDK。",
            "隐私与权限" to "健康记录默认仅保存在本机；进入主界面会读取 GitHub 公开版本信息，只有你确认后才下载安装包并自动清理；AI 仅在你主动发送、测试或估算时直连你配置的服务商，API Key 使用 Keystore 加密且不进入备份、CSV 或聊天记录。通知、活动识别和安装未知应用权限均按功能按需请求，拒绝后不影响手动记录。政策与须知版本：$PRIVACY_VERSION / $USER_NOTICE_VERSION。",
        )
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
        DetailPageHeader(doc.title, onBack)
        Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal)) {
            Spacer(Modifier.height(12.dp))
            if (doc == InfoDoc.ABOUT) {
                UpdateVersionCard(updateCheck, updateWork, onCheckUpdate, onDownloadUpdate, onCancelDownload, onInstallUpdate)
                Spacer(Modifier.height(10.dp))
            }
            sections.forEach { (heading, body) ->
                SoftCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = AppShapes.CardInset) {
                    Text(heading, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(body, color = InkSoft, fontSize = 13.sp, lineHeight = 21.sp)
                }
            }
            Text("说明版本：$POLICY_EFFECTIVE_DATE · ${doc.title}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 24.dp))
        }
    }
}

@Composable
private fun UpdateVersionCard(
    updateCheck: UpdateUiState,
    updateWork: UpdateWorkState,
    onCheckUpdate: (() -> Unit)?,
    onDownloadUpdate: (() -> Unit)?,
    onCancelDownload: (() -> Unit)?,
    onInstallUpdate: (() -> Unit)?,
) {
    val idle = !updateCheck.checking && updateCheck.release == null && !updateCheck.upToDate && !updateCheck.failed &&
        !updateWork.enqueued && updateWork.localPath == null
    val canCheck = onCheckUpdate != null && !updateCheck.checking && !updateWork.enqueued && updateWork.localPath == null
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.CardInset) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("应用版本", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）· ${BuildConfig.APPLICATION_ID}", color = InkSoft, fontSize = 13.sp)
            }
            if (canCheck) {
                Spacer(Modifier.width(8.dp))
                onCheckUpdate?.let { check ->
                    ActionPill(if (idle) "检查更新" else "重新检查", onClick = check)
                }
            }
        }
        when {
            updateWork.localPath != null -> {
                Spacer(Modifier.height(10.dp))
                Text("更新已下载，可以安装。", color = InkSoft, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onInstallUpdate != null) ActionPill("安装更新", filled = true, onClick = onInstallUpdate)
                    if (onCancelDownload != null) ActionPill("删掉安装包", onClick = onCancelDownload)
                }
            }
            updateWork.enqueued -> {
                Spacer(Modifier.height(10.dp))
                if (updateWork.failed) {
                    Text("下载失败，可以重试。", color = InkSoft, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (updateCheck.release?.apkUrl != null && onDownloadUpdate != null) {
                            ActionPill("重试下载", filled = true, onClick = onDownloadUpdate)
                        }
                        if (onCancelDownload != null) ActionPill("清除任务", onClick = onCancelDownload)
                    }
                } else {
                    Text(
                        "正在下载 ${updateWork.progress}%（可在后台继续）",
                        color = InkSoft, fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Line)) {
                        Box(
                            Modifier.fillMaxWidth((updateWork.progress / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                                .clip(RoundedCornerShape(50)).background(Amber),
                        )
                    }
                    if (onCancelDownload != null) {
                        Spacer(Modifier.height(8.dp))
                        ActionPill("取消下载", onClick = onCancelDownload)
                    }
                }
            }
            updateCheck.checking -> {
                Spacer(Modifier.height(8.dp))
                Text("正在检查更新…", color = Muted, fontSize = 13.sp)
            }
            updateCheck.release != null -> {
                val release = updateCheck.release
                var notesExpanded by remember { mutableStateOf(false) }
                Spacer(Modifier.height(10.dp))
                Text("发现新版本 ${release.version}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (release.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        release.notes,
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                        maxLines = if (notesExpanded) Int.MAX_VALUE else 4,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (notesExpanded) "收起说明" else "展开全部说明",
                        color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(role = Role.Button) { notesExpanded = !notesExpanded }.padding(vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (release.apkUrl != null && onDownloadUpdate != null) {
                    ActionPill("下载更新", filled = true, onClick = onDownloadUpdate)
                } else {
                    Text("这次发布没有匹配的安装包，请到 GitHub 发布页手动下载。", color = Muted, fontSize = 12.sp)
                }
            }
            updateCheck.upToDate -> {
                Spacer(Modifier.height(8.dp))
                Text("已是最新版本。", color = Muted, fontSize = 13.sp)
            }
            updateCheck.failed -> {
                Spacer(Modifier.height(8.dp))
                Text("暂时无法检查更新。", color = Muted, fontSize = 13.sp)
            }
        }
    }
}

/** 页内小操作：9dp 圆角，与记录页「编辑 / 删除」、目标「保存」同一规格。 */
@Composable
private fun ActionPill(text: String, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(9.dp))
            .background(if (filled) Amber else Amber.copy(alpha = .12f))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (filled) AmberInk else Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

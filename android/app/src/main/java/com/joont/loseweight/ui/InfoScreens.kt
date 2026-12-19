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
import com.joont.loseweight.data.update.UpdateWorkState
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AmberInk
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
    onDownloadUpdate: (() -> Unit)? = null,
    onCancelDownload: (() -> Unit)? = null,
    onInstallUpdate: (() -> Unit)? = null,
) {
    BackHandler(onBack = onBack)
    val sections: List<Pair<String, String>> = when (doc) {
        InfoDoc.PRIVACY -> listOf(
            "适用范围" to "本政策适用于 Android 应用「减肥」当前版本（${BuildConfig.VERSION_NAME}）。生效日期：2026 年 12 月 18 日。",
            "我们处理什么" to "只保存你主动在本机输入或选择的称呼、年龄、性别、身高、体重、腰围、目标、活动与饮食习惯、筛查命中结果、计划、饮食饮水、步数、运动、周回顾及提醒偏好。经你授权后，仅在本机读取设备计步传感器以估算当天步数，原始数据不上传、不留存历史明细。不读取通讯录、位置、相册、麦克风等数据，也不做广告画像或埋点。",
            "数据存在哪里" to "数据存放在这台设备的应用私有数据库与偏好设置中。没有账号、云同步、广告或崩溃上报；系统云备份与 adb 备份关闭。仅在你主动点「检查更新」并确认下载时访问 GitHub 的公开发布信息，健康数据不会上传。应用私有目录仍受设备锁屏和你授予的系统权限保护，无法承诺绝对安全。",
            "保存多久" to "保存到你主动删除某条记录、使用「清空全部本地数据」、清除应用数据或卸载应用为止。清空会停止提醒并移除本地通知；已导出到你选择的文件或分享位置的数据，需由你自行删除。",
            "导出与删除" to "你可以在「我的」导出完整备份或未加密的明细 CSV 包，并从完整备份恢复。备份包含健康与设置信息，请像健康记录一样保管；CSV 仅供自行查看，不能导回。你可以逐条删除记录，或在「我的」清空全部本地数据。",
            "健康筛查" to "筛查只保存状态、规则命中码、规则版本与时间，不保存逐题回答。命中风险时不生成减脂计划，仅可按提示咨询专业人士或进入仅记录模式。重新筛查会替换原状态并停用不再适用的计划。",
            "未成年人" to "本应用不是面向未成年人的减重工具，不提供针对未成年人的减重方案。若年龄不符合适用范围，筛查会停止生成计划。",
            "你的选择与联系" to "提醒默认关闭并可随时撤回；你可以拒绝通知权限，仍可手动记录。对隐私或数据有疑问，请通过提供此安装包的项目维护者反馈。若未来版本改变数据处理方式，会先更新本政策和应用内说明，再征得你的同意。",
        )
        InfoDoc.NOTICE -> listOf(
            "这不是医疗服务" to "「减肥」提供本地记录、估算与自我管理参考，不诊断疾病，也不替代医生、注册营养师或其他专业人士的意见。",
            "先看安全筛查" to "开始计划前请如实完成筛查。命中风险、存在饮食障碍困扰、处于孕期或哺乳期、或有医学营养治疗需要时，不生成减脂计划；请先咨询专业人士。",
            "数字是估算" to "基础代谢、每日预算、运动消耗、食物营养和趋势摘要均基于公式或你的记录估算，存在误差。食物营养值来自可追溯的 USDA FoodData Central 公开数据，部分菜品为按食材计算的配方估算值，尚未经营养专业人员复核，不能代替权威成分表或医疗建议。",
            "不要追求过快" to "不适、头晕、乏力、情绪困扰或饮食失控持续出现时，请停止减重计划并寻求专业帮助。不要用极端节食或过量运动弥补某一天的超额。",
            "需要立即帮助" to "如果你或他人正处于危急状况，或存在自伤、催吐、极端节食等风险，请立即联系当地急救或心理危机支持服务，不要只依赖本应用。",
            "你的数据由你掌控" to "应用无账号，健康数据不上传；只有你主动检查更新并确认下载时才会访问 GitHub 的公开接口。卸载或清空后记录不可找回；请自行决定是否导出并妥善保管备份文件。",
        )
        InfoDoc.ABOUT -> listOf(
            "本地数据" to "食物库版本：usda-fdc-2026.12.18-v2+combo100（619 条可直接记录的条目：519 条食物 + 100 条套餐；食物源自 USDA FoodData Central 公开数据，含按食材计算的配方菜品，套餐由库内条目按克数组合）；运动 MET 值为估算。配方菜品的用油、熟重与营养值为估算假设，尚未经营养专业人员复核，正式发布前仍需完成临床/营养复核，这项依赖不因本地功能补齐而自动满足。",
            "开源组件" to "应用使用 Kotlin、Kotlinx Coroutines/Serialization、AndroidX（含 Compose、Room、DataStore、WorkManager、Navigation）等开源组件，其许可与版权归各自项目所有；分发时应随安装包保留对应许可声明。本应用不包含广告、统计或云端 SDK。",
            "隐私与权限" to "仅按需申请通知权限用于你主动开启的本地提醒和后台更新下载；经你授权后申请活动识别权限，仅在本机读取设备计步传感器估算当天步数，不上传；拒绝后仍可手动填写步数。检查更新需要网络权限，仅用于读取并在你确认后下载 GitHub 公开发布的安装包，下载完成后由你点按通知或按钮安装，不会上传健康数据。系统云备份与调试备份已关闭。",
        )
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) { AppIcon(AppGlyph.ARROW_BACK, Green700, Modifier.size(19.dp), 1.9.dp, contentDescription = "返回") }
            Spacer(Modifier.width(6.dp))
            Text(doc.title, color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        if (doc == InfoDoc.ABOUT) {
            UpdateVersionCard(updateCheck, updateWork, onCheckUpdate, onDownloadUpdate, onCancelDownload, onInstallUpdate)
            Spacer(Modifier.height(10.dp))
        }
        sections.forEach { (heading, body) ->
            SoftCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = RoundedCornerShape(16.dp), color = Paper, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Text(heading, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(5.dp))
                Text(body, color = InkSoft, fontSize = 13.sp, lineHeight = 21.sp)
            }
        }
        Text("说明版本：2026-12-18 · ${doc.title}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 24.dp))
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
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("应用版本", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）· ${BuildConfig.APPLICATION_ID}", color = InkSoft, fontSize = 13.sp)
            }
            if (idle && onCheckUpdate != null) {
                Spacer(Modifier.width(8.dp))
                ActionPill("查看更新", onClick = onCheckUpdate)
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
                Text(
                    if (updateWork.failed) "下载失败，可以稍后重试。" else "正在下载 ${updateWork.progress}%（可在后台继续）",
                    color = InkSoft, fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Line)) {
                    Box(
                        Modifier.fillMaxWidth((updateWork.progress / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                            .clip(RoundedCornerShape(50)).background(Amber),
                    )
                }
                if (onCancelDownload != null && !updateWork.failed) {
                    Spacer(Modifier.height(8.dp))
                    ActionPill("取消下载", onClick = onCancelDownload)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("暂时无法检查更新。", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    if (onCheckUpdate != null) ActionPill("重试", onClick = onCheckUpdate)
                }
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

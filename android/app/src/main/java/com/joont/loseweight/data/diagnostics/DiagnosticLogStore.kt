package com.joont.loseweight.data.diagnostics

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.joont.loseweight.BuildConfig
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.local.DiagnosticLogEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 仅保存固定技术字段，不接收聊天正文、健康数值或凭据。
 * 写入失败不会反向影响主流程。
 */
class DiagnosticLogStore(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val appVersion: String = BuildConfig.VERSION_NAME,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    suspend fun pruneExpired(nowMillis: Long = clockMillis()): Int {
        val retentionDays = settings.current().diagnosticLogRetentionDays
        val dao = db.diagnosticLogDao()
        val removed = dao.pruneBefore(DiagnosticLogPolicy.cutoffMillis(nowMillis, retentionDays))
        dao.trimToNewest(DiagnosticLogPolicy.maxEntries)
        return removed
    }

    suspend fun setRetentionDays(days: Int) {
        settings.saveDiagnosticLogRetentionDays(DiagnosticLogPolicy.sanitizeRetentionDays(days))
        pruneExpired()
    }

    suspend fun record(
        level: DiagnosticLogLevel,
        area: DiagnosticLogArea,
        code: DiagnosticLogCode,
        stage: DiagnosticLogStage,
        detail: String? = null,
        error: Throwable? = null,
    ) {
        try {
            val now = clockMillis()
            val retentionDays = settings.current().diagnosticLogRetentionDays
            val entity = DiagnosticLogEntity(
                createdAtMillis = now,
                level = level.name,
                area = area.name,
                code = code.name,
                stage = stage.name,
                detail = DiagnosticLogPolicy.sanitizeDetail(detail),
                errorType = DiagnosticLogPolicy.errorType(error),
                appVersion = DiagnosticLogPolicy.sanitizeAppVersion(appVersion),
            )
            db.withTransaction {
                val dao = db.diagnosticLogDao()
                dao.pruneBefore(DiagnosticLogPolicy.cutoffMillis(now, retentionDays))
                dao.insert(entity)
                dao.trimToNewest(DiagnosticLogPolicy.maxEntries)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // 日志是诊断辅助，任何存储故障都不能影响主流程。
        }
    }

    fun suggestedFileName(nowMillis: Long = clockMillis()): String {
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(nowMillis))
        return "loseweight-diagnostics-$stamp.jsonl"
    }

    suspend fun export(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val now = clockMillis()
            val retentionDays = settings.current().diagnosticLogRetentionDays
            val cutoff = DiagnosticLogPolicy.cutoffMillis(now, retentionDays)
            val dao = db.diagnosticLogDao()
            dao.pruneBefore(cutoff)
            dao.trimToNewest(DiagnosticLogPolicy.maxEntries)
            val entries = dao.listSince(cutoff)
                .takeLast(DiagnosticLogPolicy.maxEntries)
                .map { entity ->
                    DiagnosticLogEntry(
                        createdAtMillis = entity.createdAtMillis,
                        level = DiagnosticLogLevel.valueOf(entity.level),
                        area = DiagnosticLogArea.valueOf(entity.area),
                        code = DiagnosticLogCode.valueOf(entity.code),
                        stage = DiagnosticLogStage.valueOf(entity.stage),
                        detail = entity.detail,
                        errorType = entity.errorType,
                        appVersion = entity.appVersion,
                    )
                }
            val bytes = DiagnosticLogCodec.encode(
                appVersion = appVersion,
                exportedAtMillis = now,
                retentionDays = retentionDays,
                entries = entries,
            ).toByteArray(Charsets.UTF_8)
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: return@withContext "无法打开所选位置，系统日志未导出。"
            output.use {
                it.write(bytes)
                it.flush()
            }
            null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            "系统日志导出未完成，请确认所选位置可用并重试。"
        }
    }
}

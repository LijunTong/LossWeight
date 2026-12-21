package com.joont.loseweight.data.diagnostics

import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DiagnosticLogLevel {
    WARN,
    ERROR,
}

enum class DiagnosticLogArea {
    AI,
    BACKUP,
    UPDATE,
    DATA,
    DIAGNOSTICS,
    APP,
}

enum class DiagnosticLogStage {
    RESPONSE_PARSE,
    RESPONSE_VALIDATE,
    PROVIDER_STREAM,
    MODEL_LIST,
    CONNECTION_TEST,
    KEY_SAVE,
    CHAT_HISTORY,
    RECORD_APPLY,
    RECORD_UNDO,
    DRAFT_PREPARE,
    MENU_SAVE,
    DISH_SAVE,
    FOOD_AVOIDANCE,
    BACKUP_EXPORT,
    CSV_EXPORT,
    BACKUP_IMPORT,
    BACKUP_RESTORE,
    UPDATE_CHECK,
    UPDATE_DOWNLOAD,
    APP_INIT,
    DATA_WRITE,
    PLAN_RESET,
    REVIEW_SAVE,
    REMINDER_SYNC,
    LOG_SETTINGS,
    LOG_EXPORT,
}

enum class DiagnosticLogCode {
    AI_RESPONSE_PARSE_FAILED,
    AI_RESPONSE_VALIDATION_DEGRADED,
    AI_RESPONSE_VALIDATION_FALLBACK,
    AI_PROVIDER_FAILED,
    AI_MODELS_LOAD_FAILED,
    AI_CONNECTION_TEST_FAILED,
    AI_KEY_SAVE_FAILED,
    AI_CHAT_HISTORY_LOAD_FAILED,
    AI_CHAT_MESSAGE_DELETE_FAILED,
    AI_RECORD_APPLY_FAILED,
    AI_RECORD_UNDO_FAILED,
    AI_DRAFT_PREPARE_FAILED,
    AI_MENU_SAVE_FAILED,
    AI_DISH_SAVE_FAILED,
    AI_FOOD_AVOIDANCE_FAILED,
    BACKUP_EXPORT_FAILED,
    CSV_EXPORT_FAILED,
    BACKUP_IMPORT_FAILED,
    BACKUP_RESTORE_FAILED,
    UPDATE_CHECK_FAILED,
    UPDATE_DOWNLOAD_FAILED,
    APP_INIT_FAILED,
    DATA_WRITE_FAILED,
    PLAN_RESET_FAILED,
    REVIEW_SAVE_FAILED,
    REMINDER_SYNC_FAILED,
    APP_DATA_CLEAR_FAILED,
    LOG_RETENTION_SAVE_FAILED,
    LOG_EXPORT_FAILED,
}

data class DiagnosticLogEntry(
    val createdAtMillis: Long,
    val level: DiagnosticLogLevel,
    val area: DiagnosticLogArea,
    val code: DiagnosticLogCode,
    val stage: DiagnosticLogStage,
    val detail: String?,
    val errorType: String?,
    val appVersion: String,
)

object DiagnosticLogPolicy {
    val retentionDayOptions = listOf(7, 30, 90)
    const val defaultRetentionDays = 30
    const val maxEntries = 500
    private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000
    private const val MAX_DETAIL_LENGTH = 240
    private const val MAX_VERSION_LENGTH = 32
    private const val MAX_ERROR_TYPE_LENGTH = 64
    private val whitespace = Regex("""\s+""")

    fun sanitizeRetentionDays(value: Int?): Int =
        value?.takeIf { it in retentionDayOptions } ?: defaultRetentionDays

    fun cutoffMillis(
        nowMillis: Long,
        retentionDays: Int,
    ): Long {
        val days = sanitizeRetentionDays(retentionDays).toLong()
        val delta = days * MILLIS_PER_DAY
        return if (nowMillis < Long.MIN_VALUE + delta) Long.MIN_VALUE else nowMillis - delta
    }

    fun sanitizeDetail(value: String?): String? = value
        ?.replace(whitespace, " ")
        ?.trim()
        ?.take(MAX_DETAIL_LENGTH)
        ?.takeIf(String::isNotBlank)

    fun errorType(error: Throwable?): String? = error
        ?.javaClass
        ?.simpleName
        ?.let { sanitizeErrorType(it) }

    fun sanitizeErrorType(value: String?): String? = value
        ?.filter { it.isLetterOrDigit() || it == '_' || it == '.' || it == '$' }
        ?.take(MAX_ERROR_TYPE_LENGTH)
        ?.takeIf(String::isNotBlank)

    fun sanitizeAppVersion(value: String): String = value
        .replace(whitespace, "")
        .take(MAX_VERSION_LENGTH)
        .ifBlank { "unknown" }
}

object DiagnosticLogCodec {
    const val SCHEMA_VERSION = 1
    private const val NOTE =
        "本文件仅含本机诊断日志，不含聊天正文、健康记录、服务地址、模型名或 API Key。"
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    @Serializable
    private data class ExportHeader(
        val kind: String = "diagnostic-log-export",
        val schemaVersion: Int = SCHEMA_VERSION,
        val appVersion: String,
        val exportedAt: String,
        val retentionDays: Int,
        val maxEntries: Int,
        val note: String = NOTE,
    )

    @Serializable
    private data class ExportLine(
        val timestamp: String,
        val timestampMillis: Long,
        val level: String,
        val area: String,
        val code: String,
        val stage: String,
        val detail: String?,
        val errorType: String?,
        val appVersion: String,
    )

    fun encode(
        appVersion: String,
        exportedAtMillis: Long,
        retentionDays: Int,
        entries: List<DiagnosticLogEntry>,
    ): String = buildString {
        appendLine(
            json.encodeToString(
                ExportHeader(
                    appVersion = DiagnosticLogPolicy.sanitizeAppVersion(appVersion),
                    exportedAt = Instant.ofEpochMilli(exportedAtMillis).toString(),
                    retentionDays = DiagnosticLogPolicy.sanitizeRetentionDays(retentionDays),
                    maxEntries = DiagnosticLogPolicy.maxEntries,
                ),
            ),
        )
        entries.forEach { entry ->
            appendLine(
                json.encodeToString(
                    ExportLine(
                        timestamp = Instant.ofEpochMilli(entry.createdAtMillis).toString(),
                        timestampMillis = entry.createdAtMillis,
                        level = entry.level.name,
                        area = entry.area.name,
                        code = entry.code.name,
                        stage = entry.stage.name,
                        detail = DiagnosticLogPolicy.sanitizeDetail(entry.detail),
                        errorType = DiagnosticLogPolicy.sanitizeErrorType(entry.errorType),
                        appVersion = DiagnosticLogPolicy.sanitizeAppVersion(entry.appVersion),
                    ),
                ),
            )
        }
    }.trimEnd()
}

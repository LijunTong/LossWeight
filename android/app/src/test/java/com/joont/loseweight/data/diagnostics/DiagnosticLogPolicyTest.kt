package com.joont.loseweight.data.diagnostics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DiagnosticLogPolicyTest {
    @Test
    fun `保留期限只允许七三十九十天`() {
        assertEquals(listOf(7, 30, 90), DiagnosticLogPolicy.retentionDayOptions)
        assertEquals(30, DiagnosticLogPolicy.sanitizeRetentionDays(null))
        assertEquals(30, DiagnosticLogPolicy.sanitizeRetentionDays(14))
        assertEquals(7, DiagnosticLogPolicy.sanitizeRetentionDays(7))
        assertEquals(90, DiagnosticLogPolicy.sanitizeRetentionDays(90))
    }

    @Test
    fun `过期截止时间按整天计算且不会溢出`() {
        val now = 1_800_000_000_000L
        assertEquals(now - 7L * 24 * 60 * 60 * 1000, DiagnosticLogPolicy.cutoffMillis(now, 7))
        assertEquals(now - 90L * 24 * 60 * 60 * 1000, DiagnosticLogPolicy.cutoffMillis(now, 90))
        assertEquals(Long.MIN_VALUE, DiagnosticLogPolicy.cutoffMillis(Long.MIN_VALUE, 90))
    }

    @Test
    fun `日志明细压缩空白并截断且异常只保留类名`() {
        val detail = DiagnosticLogPolicy.sanitizeDetail("第一行\r\n第二行\t${"细".repeat(300)}")
        assertEquals("第一行 第二行 ${"细".repeat(232)}", detail)

        val errorType = DiagnosticLogPolicy.errorType(
            IllegalStateException("secret-token-and-health-value"),
        )
        assertEquals("IllegalStateException", errorType)
        assertFalse(errorType.orEmpty().contains("secret"))
    }

    @Test
    fun `JSONL 导出包含说明头与稳定字段且不携带任意附加内容`() {
        val entries = listOf(
            DiagnosticLogEntry(
                createdAtMillis = 1_700_000_000_000,
                level = DiagnosticLogLevel.WARN,
                area = DiagnosticLogArea.AI,
                code = DiagnosticLogCode.AI_RESPONSE_VALIDATION_DEGRADED,
                stage = DiagnosticLogStage.RESPONSE_VALIDATE,
                detail = "UNKNOWN_EVIDENCE",
                errorType = null,
                appVersion = "0.2.7",
            ),
            DiagnosticLogEntry(
                createdAtMillis = 1_700_000_001_000,
                level = DiagnosticLogLevel.ERROR,
                area = DiagnosticLogArea.BACKUP,
                code = DiagnosticLogCode.BACKUP_IMPORT_FAILED,
                stage = DiagnosticLogStage.BACKUP_IMPORT,
                detail = "备份文件损坏",
                errorType = "IllegalArgumentException",
                appVersion = "0.2.7",
            ),
        )

        val lines = DiagnosticLogCodec.encode(
            appVersion = "0.2.7",
            exportedAtMillis = 1_700_000_002_000,
            retentionDays = 30,
            entries = entries,
        ).lines()

        assertEquals(3, lines.size)
        val header = Json.parseToJsonElement(lines.first()).jsonObject
        assertEquals("diagnostic-log-export", header["kind"]!!.jsonPrimitive.content)
        assertEquals("1", header["schemaVersion"]!!.jsonPrimitive.content)
        assertEquals("30", header["retentionDays"]!!.jsonPrimitive.content)
        assertEquals("500", header["maxEntries"]!!.jsonPrimitive.content)

        val first = Json.parseToJsonElement(lines[1]) as JsonObject
        assertEquals("AI", first["area"]!!.jsonPrimitive.content)
        assertEquals("AI_RESPONSE_VALIDATION_DEGRADED", first["code"]!!.jsonPrimitive.content)
        assertEquals("UNKNOWN_EVIDENCE", first["detail"]!!.jsonPrimitive.content)
        assertFalse(first.containsKey("rawResponse"))
        assertFalse(first.containsKey("message"))
    }
}

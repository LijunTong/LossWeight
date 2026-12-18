package com.joont.loseweight.data.backup

import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.MealType
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 明细 CSV 只用于表格分析；完整备份仍以 JSON 为准。 */
data class CsvDocument(val fileName: String, val content: String)

object CsvExporter {
    const val BOM = "\uFEFF"
    const val FOOD_FILE = "food_entries.csv"
    const val EXERCISE_FILE = "exercise_entries.csv"
    const val WEIGHT_FILE = "weight_entries.csv"
    const val WAIST_FILE = "waist_entries.csv"

    private const val RECORD_SEPARATOR = "\r\n"
    private val timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")

    fun documents(payload: BackupPayload, zoneId: ZoneId = ZoneId.systemDefault()): List<CsvDocument> = listOf(
        document(FOOD_FILE, foodRows(payload, zoneId)),
        document(EXERCISE_FILE, exerciseRows(payload, zoneId)),
        document(WEIGHT_FILE, weightRows(payload, zoneId)),
        document(WAIST_FILE, waistRows(payload, zoneId)),
    )

    fun zip(payload: BackupPayload, zoneId: ZoneId = ZoneId.systemDefault()): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            documents(payload, zoneId).forEach { document ->
                zip.putNextEntry(ZipEntry(document.fileName))
                zip.write(document.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun document(fileName: String, rows: List<List<String>>): CsvDocument =
        CsvDocument(fileName, BOM + rows.joinToString(RECORD_SEPARATOR) { row -> row.joinToString(",") { it } } + RECORD_SEPARATOR)

    private fun foodRows(payload: BackupPayload, zoneId: ZoneId): List<List<String>> = buildList {
        add(listOf("记录ID", "日期", "记录时间", "餐次", "食物ID", "食物名称", "份量", "克数", "热量(千卡)", "蛋白质(克)", "脂肪(克)", "碳水(克)", "备注"))
        payload.foodEntries.sortedWith(compareBy({ it.loggedEpochDay }, { it.loggedAtMillis }, { it.id })).forEach { entry ->
            add(
                listOf(
                    text(entry.id), text(date(entry.loggedEpochDay)), text(timestamp(entry.loggedAtMillis, zoneId)),
                    text(mealLabel(entry.mealType)), text(entry.foodId), text(entry.nameSnapshot), text(entry.portionLabel),
                    number(entry.grams), number(entry.kcal), number(entry.proteinG), number(entry.fatG), number(entry.carbsG), text(entry.note),
                ),
            )
        }
    }

    private fun exerciseRows(payload: BackupPayload, zoneId: ZoneId): List<List<String>> = buildList {
        add(listOf("记录ID", "日期", "记录时间", "运动ID", "运动名称", "时长(分钟)", "强度", "代谢当量(MET)", "体重快照(千克)", "估算消耗(千卡)", "是否力量训练", "备注"))
        payload.exerciseEntries.sortedWith(compareBy({ it.loggedEpochDay }, { it.loggedAtMillis }, { it.id })).forEach { entry ->
            add(
                listOf(
                    text(entry.id), text(date(entry.loggedEpochDay)), text(timestamp(entry.loggedAtMillis, zoneId)),
                    text(entry.exerciseTypeId), text(entry.nameSnapshot), number(entry.durationMin), text(intensityLabel(entry.intensity)),
                    number(entry.met), number(entry.weightSnapshotKg), number(entry.kcalEstimated), text(if (entry.isStrength) "是" else "否"), text(entry.note),
                ),
            )
        }
    }

    private fun weightRows(payload: BackupPayload, zoneId: ZoneId): List<List<String>> = buildList {
        add(listOf("记录ID", "日期", "称重时间", "体重(千克)", "备注"))
        payload.weightEntries.sortedWith(compareBy({ it.epochDay }, { it.id })).forEach { entry ->
            add(
                listOf(
                    text(entry.id), text(date(entry.epochDay)), text(timestamp(entry.measuredAtMillis, zoneId)),
                    number(entry.weightKg), text(entry.note),
                ),
            )
        }
    }

    private fun waistRows(payload: BackupPayload, zoneId: ZoneId): List<List<String>> = buildList {
        add(listOf("记录ID", "日期", "记录时间", "腰围(厘米)"))
        payload.waistEntries.sortedWith(compareBy({ it.epochDay }, { it.id })).forEach { entry ->
            add(listOf(text(entry.id), text(date(entry.epochDay)), text(timestamp(entry.createdAtMillis, zoneId)), number(entry.waistCm)))
        }
    }

    private fun mealLabel(raw: String): String = MealType.entries.firstOrNull { it.name == raw }?.label ?: raw

    private fun intensityLabel(raw: String): String = ExerciseIntensity.entries.firstOrNull { it.name == raw }?.label ?: raw

    private fun date(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).toString()

    private fun timestamp(millis: Long, zoneId: ZoneId): String =
        if (millis <= 0L) "" else Instant.ofEpochMilli(millis).atZone(zoneId).format(timeFormat)

    private fun number(value: Int): String = value.toString()

    private fun number(value: Double): String =
        if (value.isFinite()) BigDecimal.valueOf(value).stripTrailingZeros().toPlainString() else ""

    /** 文本字段按 RFC 4180 转义，并避免表格软件把用户文本当公式执行。 */
    private fun text(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val guarded = if (raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) "'$raw" else raw
        val needsQuotes = guarded.any { it == ',' || it == '"' || it == '\n' || it == '\r' } ||
            guarded.first().isWhitespace() || guarded.last().isWhitespace()
        return if (needsQuotes) "\"${guarded.replace("\"", "\"\"")}\"" else guarded
    }
}

package com.joont.loseweight.data.backup

import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.WaistEntryEntity
import com.joont.loseweight.data.local.WaterEntryEntity
import com.joont.loseweight.data.local.WeightEntryEntity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.zip.ZipInputStream

class CsvExporterTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = LocalDate.of(2026, 12, 18)
    private val nextDay = LocalDate.of(2026, 12, 19)
    private val bomBytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    private fun at(value: String): Long = OffsetDateTime.parse(value).toInstant().toEpochMilli()

    private fun samplePayload(): BackupPayload = BackupPayload(
        foodEntries = listOf(
            FoodEntryEntity(
                id = "food-1", loggedEpochDay = day.toEpochDay(), mealType = "BREAKFAST", foodId = "user_oats",
                nameSnapshot = "燕麦, \"原味\"", grams = 40.0, kcal = 150, proteinG = 4.5, fatG = 2.0, carbsG = 27.0,
                portionLabel = "1 份", note = "=SUM(A1:A2)", loggedAtMillis = at("2026-12-18T08:05:00+08:00"),
                createdAtMillis = 1L, updatedAtMillis = 2L,
            ),
            FoodEntryEntity(
                id = "food-2", loggedEpochDay = day.toEpochDay(), mealType = "DINNER", foodId = null,
                nameSnapshot = "鸡胸肉", grams = 120.5, kcal = 199, proteinG = 28.0, fatG = 4.5, carbsG = 1.0,
                portionLabel = null, note = "  少油\n清水煮  ", loggedAtMillis = at("2026-12-18T19:00:00+08:00"),
                createdAtMillis = 1L, updatedAtMillis = 2L,
            ),
        ),
        exerciseEntries = listOf(
            ExerciseEntryEntity(
                id = "ex-1", loggedEpochDay = day.toEpochDay(), exerciseTypeId = "walk", nameSnapshot = "快走, 户外",
                durationMin = 30, intensity = "MODERATE", met = 4.3, weightSnapshotKg = 65.0, kcalEstimated = 140,
                isStrength = false, note = "晨间\n慢慢走", loggedAtMillis = at("2026-12-18T09:10:00+08:00"),
                createdAtMillis = 1L, updatedAtMillis = 2L,
            ),
        ),
        weightEntries = listOf(
            WeightEntryEntity(
                id = "w-1", epochDay = nextDay.toEpochDay(), weightKg = 64.35,
                measuredAtMillis = at("2026-12-19T07:30:00+08:00"), note = "空腹, 起床后", createdAtMillis = 1L, updatedAtMillis = 2L,
            ),
        ),
        waistEntries = listOf(
            WaistEntryEntity(
                id = "waist-1", epochDay = nextDay.toEpochDay(), waistCm = 78.5,
                createdAtMillis = at("2026-12-19T07:32:00+08:00"), updatedAtMillis = 2L,
            ),
        ),
        waterEntries = listOf(WaterEntryEntity("water-1", day.toEpochDay(), 250, at("2026-12-18T08:00:00+08:00"))),
    )

    @Test
    fun exportsFourChineseHeaderCsvFilesWithBomAndExpectedSnapshots() {
        val docs = CsvExporter.documents(samplePayload(), zone)

        assertEquals(
            listOf(CsvExporter.FOOD_FILE, CsvExporter.EXERCISE_FILE, CsvExporter.WEIGHT_FILE, CsvExporter.WAIST_FILE),
            docs.map { it.fileName },
        )
        docs.forEach { doc -> assertArrayEquals(bomBytes, doc.content.toByteArray(Charsets.UTF_8).copyOfRange(0, 3)) }
        assertEquals(
            "\uFEFF记录ID,日期,记录时间,餐次,食物ID,食物名称,份量,克数,热量(千卡),蛋白质(克),脂肪(克),碳水(克),备注\r\n" +
                "food-1,2026-12-18,2026-12-18T08:05:00.000+08:00,早餐,user_oats,\"燕麦, \"\"原味\"\"\",1 份,40,150,4.5,2,27,'=SUM(A1:A2)\r\n" +
                "food-2,2026-12-18,2026-12-18T19:00:00.000+08:00,晚餐,,鸡胸肉,,120.5,199,28,4.5,1,\"  少油\n清水煮  \"\r\n",
            docs[0].content,
        )
        assertEquals(
            "\uFEFF记录ID,日期,记录时间,运动ID,运动名称,时长(分钟),强度,代谢当量(MET),体重快照(千克),估算消耗(千卡),是否力量训练,备注\r\n" +
                "ex-1,2026-12-18,2026-12-18T09:10:00.000+08:00,walk,\"快走, 户外\",30,中,4.3,65,140,否,\"晨间\n慢慢走\"\r\n",
            docs[1].content,
        )
        assertEquals(
            "\uFEFF记录ID,日期,称重时间,体重(千克),备注\r\nw-1,2026-12-19,2026-12-19T07:30:00.000+08:00,64.35,\"空腹, 起床后\"\r\n",
            docs[2].content,
        )
        assertEquals(
            "\uFEFF记录ID,日期,记录时间,腰围(厘米)\r\nwaist-1,2026-12-19,2026-12-19T07:32:00.000+08:00,78.5\r\n",
            docs[3].content,
        )
    }

    @Test
    fun zipContainsExactlyTheFourCsvFilesAndNoOtherPersonalData() {
        val payload = samplePayload()
        val zipBytes = CsvExporter.zip(payload, zone)
        val entries = linkedMapOf<String, ByteArray>()

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
            }
        }

        val expected = CsvExporter.documents(payload, zone)
        assertEquals(expected.map { it.fileName }, entries.keys.toList())
        expected.forEach { doc -> assertArrayEquals(doc.content.toByteArray(Charsets.UTF_8), entries.getValue(doc.fileName)) }
        assertTrue(entries.keys.none { it.contains("water", ignoreCase = true) || it.endsWith(".json") })
    }

    @Test
    fun emptyRecordsStillExportHeadersForSpreadsheetAnalysis() {
        val docs = CsvExporter.documents(BackupPayload(), zone)

        assertTrue(docs.all { it.content.startsWith(CsvExporter.BOM) && it.content.endsWith("\r\n") })
        assertEquals(
            listOf(
                "\uFEFF记录ID,日期,记录时间,餐次,食物ID,食物名称,份量,克数,热量(千卡),蛋白质(克),脂肪(克),碳水(克),备注\r\n",
                "\uFEFF记录ID,日期,记录时间,运动ID,运动名称,时长(分钟),强度,代谢当量(MET),体重快照(千克),估算消耗(千卡),是否力量训练,备注\r\n",
                "\uFEFF记录ID,日期,称重时间,体重(千克),备注\r\n",
                "\uFEFF记录ID,日期,记录时间,腰围(厘米)\r\n",
            ),
            docs.map { it.content },
        )
    }

    @Test
    fun usesOffsetForEveryTimestampIncludingWaistAndKeepsUnknownCodes() {
        val utcDocs = CsvExporter.documents(samplePayload(), ZoneId.of("UTC"))

        assertTrue(utcDocs[0].content.contains("food-1,2026-12-18,2026-12-18T00:05:00.000Z,"))
        assertTrue(utcDocs[3].content.contains("waist-1,2026-12-19,2026-12-18T23:32:00.000Z,78.5"))

        val unknownCodes = BackupPayload(
            foodEntries = listOf(samplePayload().foodEntries.first().copy(mealType = "BRUNCH")),
            exerciseEntries = listOf(samplePayload().exerciseEntries.first().copy(intensity = "CUSTOM")),
        )
        val docs = CsvExporter.documents(unknownCodes, zone)
        assertTrue(docs[0].content.contains(",BRUNCH,"))
        assertTrue(docs[1].content.contains(",CUSTOM,"))
    }

    @Test
    fun exportsTenThousandFoodEntriesAsCompleteZipWithinTarget() {
        val start = at("2026-12-18T08:05:00+08:00")
        val payload = BackupPayload(
            foodEntries = List(10_000) { index ->
                samplePayload().foodEntries.first().copy(
                    id = "food-$index", loggedEpochDay = day.toEpochDay() + index / 50, loggedAtMillis = start + index * 1_000L, note = null,
                )
            },
        )

        val startedAtNanos = System.nanoTime()
        val zipBytes = CsvExporter.zip(payload, zone)
        val elapsedMillis = (System.nanoTime() - startedAtNanos) / 1_000_000

        assertTrue("10,000 条饮食导出耗时 ${elapsedMillis}ms，超过 3000ms 目标", elapsedMillis < 3_000)
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            val foodEntry = zip.nextEntry
            assertEquals(CsvExporter.FOOD_FILE, foodEntry.name)
            val csv = zip.readBytes().toString(Charsets.UTF_8)
            assertTrue(csv.startsWith(CsvExporter.BOM))
            assertEquals(10_001, csv.split("\r\n").count { it.isNotEmpty() })
        }
    }
}

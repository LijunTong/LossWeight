package com.joont.loseweight.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class FoodSeedAssetTest {
    private val foodsFile = listOf(
        File("src/main/assets/food/foods_v1.json"),
        File("app/src/main/assets/food/foods_v1.json"),
        File("android/app/src/main/assets/food/foods_v1.json"),
    ).first { it.exists() }
    private val manifestFile = File(foodsFile.parentFile, "manifest.json")

    @Test
    fun `新种子库仅保留基础食材与两百条AI估算菜品`() {
        val manifest = Json.parseToJsonElement(manifestFile.readText()).jsonObject
        val root = Json.parseToJsonElement(foodsFile.readText()).jsonObject
        val items = root["items"]!!.jsonArray
        assertEquals(manifest["count"]!!.jsonPrimitive.int, items.size)
        assertEquals(647, items.size)
        val categories = items.groupingBy { it.jsonObject["category"]!!.jsonPrimitive.content }.eachCount()
        assertEquals(447, categories.filterKeys { it != "CN_DISH" && it != "WEST_DISH" }.values.sum())
        assertEquals(100, categories["CN_DISH"])
        assertEquals(100, categories["WEST_DISH"])
        assertEquals(null, categories["DISH"])
        assertEquals(null, categories["COMBO"])
        items.filter { it.jsonObject["category"]!!.jsonPrimitive.content in setOf("CN_DISH", "WEST_DISH") }
            .forEach { item ->
                assertEquals("ai_estimate", item.jsonObject["source"]!!.jsonPrimitive.content)
                assertTrue(item.jsonObject["portions"]!!.jsonArray.isNotEmpty())
            }
    }

    @Test
    fun `种子清单哈希与文件一致`() {
        val manifest = Json.parseToJsonElement(manifestFile.readText()).jsonObject
        val actual = MessageDigest.getInstance("SHA-256").digest(foodsFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals(manifest["sha256"]!!.jsonPrimitive.content, actual)
    }
}

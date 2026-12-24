package com.joont.loseweight.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.joont.loseweight.domain.model.FoodIcon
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
    fun `新种子库仅保留两百条中餐西餐AI估算菜品`() {
        val manifest = Json.parseToJsonElement(manifestFile.readText()).jsonObject
        val root = Json.parseToJsonElement(foodsFile.readText()).jsonObject
        val items = root["items"]!!.jsonArray
        assertEquals(manifest["count"]!!.jsonPrimitive.int, items.size)
        assertEquals(200, items.size)
        val categories = items.groupingBy { it.jsonObject["category"]!!.jsonPrimitive.content }.eachCount()
        assertEquals(setOf("CN_DISH", "WEST_DISH"), categories.keys)
        assertEquals(100, categories["CN_DISH"])
        assertEquals(100, categories["WEST_DISH"])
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

    @Test
    fun `两百条内置食物的图标都属于已设计的类型且没有遗漏`() {
        val root = Json.parseToJsonElement(foodsFile.readText()).jsonObject
        val items = root["items"]!!.jsonArray
        val allowed = FoodIcon.entries.map { it.name }.toSet()
        items.forEach { item ->
            val icon = item.jsonObject["icon"]?.jsonPrimitive?.content
            assertTrue("${item.jsonObject["name"]} 的图标无效：$icon", icon in allowed)
            assertTrue("${item.jsonObject["name"]} 尚未分配图标", icon != FoodIcon.OTHER.name)
        }
    }
}

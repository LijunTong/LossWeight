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
    fun `新种子库包含二百八十三条规定来源和图标`() {
        val manifest = Json.parseToJsonElement(manifestFile.readText()).jsonObject
        val root = Json.parseToJsonElement(foodsFile.readText()).jsonObject
        val items = root["items"]!!.jsonArray
        assertEquals(manifest["count"]!!.jsonPrimitive.int, items.size)
        assertEquals(283, items.size)
        assertEquals("foods-2026.12.28-v7", root["version"]!!.jsonPrimitive.content)
        assertEquals(root["version"]!!.jsonPrimitive.content, manifest["version"]!!.jsonPrimitive.content)
        val categories = items.groupingBy { it.jsonObject["category"]!!.jsonPrimitive.content }.eachCount()
        assertEquals(setOf("CN_DISH", "WEST_DISH", "FRUIT", "SNACK", "BEVERAGE"), categories.keys)
        assertEquals(100, categories["CN_DISH"])
        assertEquals(106, categories["WEST_DISH"])
        assertEquals(29, categories["FRUIT"])
        assertEquals(24, categories["SNACK"])
        assertEquals(24, categories["BEVERAGE"])

        val aiItems = items.filter { it.jsonObject["source"]!!.jsonPrimitive.content == "ai_estimate" }
        assertEquals(200, aiItems.size)
        assertTrue(aiItems.all { it.jsonObject["category"]!!.jsonPrimitive.content in setOf("CN_DISH", "WEST_DISH") })

        val usdaItems = items.filter { it.jsonObject["source"]!!.jsonPrimitive.content == "usda_fdc" }
        assertEquals(77, usdaItems.size)
        assertTrue(usdaItems.all { it.jsonObject["category"]!!.jsonPrimitive.content in setOf("FRUIT", "SNACK", "BEVERAGE") })

        val recipeItems = items.filter { it.jsonObject["source"]!!.jsonPrimitive.content == "recipe_estimate" }
        assertEquals(6, recipeItems.size)
        assertTrue(recipeItems.all { it.jsonObject["category"]!!.jsonPrimitive.content == "WEST_DISH" })
        assertTrue(recipeItems.all { it.jsonObject["icon"]!!.jsonPrimitive.content == "FAST_FOOD" })
        assertTrue(recipeItems.all { it.jsonObject["portions"]!!.jsonArray.size == 1 })
        assertTrue(items.all { it.jsonObject["portions"]!!.jsonArray.isNotEmpty() })
    }

    @Test
    fun `种子清单哈希与文件一致`() {
        val manifest = Json.parseToJsonElement(manifestFile.readText()).jsonObject
        val actual = MessageDigest.getInstance("SHA-256").digest(foodsFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals(manifest["sha256"]!!.jsonPrimitive.content, actual)
    }

    @Test
    fun `二百八十三条内置食物的图标都属于已设计的类型且没有遗漏`() {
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

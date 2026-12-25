package com.joont.loseweight.data.ai

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AiPhotoPreviewStoreTest {
    @Test
    fun `缩略图在重新创建存储后仍按消息读取且文件名不含消息标识`() {
        val root = Files.createTempDirectory("ai-photo-preview-store").toFile()
        try {
            val directory = File(root, "ai_photo_previews")
            val first = AiPhotoPreviewStore(directory)
            val bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3)
            assertTrue(first.save("private-message-id", bytes))

            val files = directory.listFiles().orEmpty()
            assertEquals(1, files.size)
            assertTrue(files.single().name.endsWith(".jpg"))
            assertFalse(files.single().name.contains("private-message-id"))

            val second = AiPhotoPreviewStore(directory)
            val loaded = second.load(listOf("private-message-id", "missing"))
            assertEquals(setOf("private-message-id"), loaded.keys)
            assertArrayEquals(bytes, loaded.getValue("private-message-id"))

            assertTrue(second.delete("private-message-id"))
            assertTrue(second.load(listOf("private-message-id")).isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `拒绝空标识、空内容和超限内容并支持覆盖`() {
        val root = Files.createTempDirectory("ai-photo-preview-limit").toFile()
        try {
            val store = AiPhotoPreviewStore(File(root, "ai_photo_previews"))
            assertFalse(store.save("", byteArrayOf(1)))
            assertFalse(store.save("message", ByteArray(0)))
            assertFalse(store.save("message", ByteArray(512 * 1024 + 1)))
            assertTrue(store.load(listOf("message")).isEmpty())

            assertTrue(store.save("message", byteArrayOf(1, 2)))
            assertTrue(store.save("message", byteArrayOf(3, 4, 5)))
            assertArrayEquals(byteArrayOf(3, 4, 5), store.load(listOf("message")).getValue("message"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `清空删除全部缩略图并可重复调用`() {
        val root = Files.createTempDirectory("ai-photo-preview-clear").toFile()
        try {
            val directory = File(root, "ai_photo_previews")
            val store = AiPhotoPreviewStore(directory)
            assertTrue(store.save("one", byteArrayOf(1)))
            assertTrue(store.save("two", byteArrayOf(2)))

            assertTrue(store.clear())
            assertTrue(store.load(listOf("one", "two")).isEmpty())
            assertFalse(directory.exists())
            assertTrue(store.clear())
        } finally {
            root.deleteRecursively()
        }
    }
}

package com.joont.loseweight.data.ai

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * 聊天照片缩略图的应用私有文件存储。
 * 只保存界面回看用的 480 px JPEG；不保存原图或 1600 px 模型图，不进入备份与日志。
 */
class AiPhotoPreviewStore internal constructor(private val directory: File) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, DIRECTORY_NAME))

    fun save(messageId: String, jpegBytes: ByteArray): Boolean {
        if (messageId.isBlank() || jpegBytes.isEmpty() || jpegBytes.size > MAX_PREVIEW_BYTES) return false
        return try {
            if (!directory.exists() && !directory.mkdirs()) return false
            val target = fileFor(messageId)
            val temp = File(directory, "${target.name}.tmp")
            temp.outputStream().use { it.write(jpegBytes) }
            if (target.exists() && !target.delete()) {
                temp.delete()
                return false
            }
            if (!temp.renameTo(target)) {
                temp.delete()
                return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun load(messageIds: Collection<String>): Map<String, ByteArray> {
        val loaded = LinkedHashMap<String, ByteArray>()
        for (messageId in messageIds) {
            if (messageId.isBlank()) continue
            val file = fileFor(messageId)
            if (!file.isFile) continue
            val bytes = try {
                val length = file.length()
                if (length <= 0L || length > MAX_PREVIEW_BYTES) continue
                file.readBytes()
            } catch (_: Exception) {
                continue
            }
            if (bytes.isNotEmpty() && bytes.size <= MAX_PREVIEW_BYTES) loaded[messageId] = bytes
        }
        return loaded
    }

    fun delete(messageId: String): Boolean {
        if (messageId.isBlank()) return false
        return try {
            fileFor(messageId).delete()
        } catch (_: Exception) {
            false
        }
    }

    fun clear(): Boolean = try {
        !directory.exists() || directory.deleteRecursively()
    } catch (_: Exception) {
        false
    }

    private fun fileFor(messageId: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(messageId.toByteArray(Charsets.UTF_8))
        val name = buildString(digest.size * 2 + 4) {
            digest.forEach { byte ->
                val value = byte.toInt() and 0xFF
                append(HEX[value ushr 4])
                append(HEX[value and 0x0F])
            }
            append(".jpg")
        }
        return File(directory, name)
    }

    private companion object {
        const val DIRECTORY_NAME = "ai_photo_previews"
        const val MAX_PREVIEW_BYTES = 512 * 1024
        const val HEX = "0123456789abcdef"
    }
}

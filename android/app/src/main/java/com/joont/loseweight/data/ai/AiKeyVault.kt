package com.joont.loseweight.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface AiKeyVault {
    fun hasKey(): Boolean
    fun saveKey(value: String)
    fun readKey(): String?
    fun clear()
}

/** API Key 只以 Keystore AES-GCM 密文形式保存在应用私有目录。 */
class AndroidAiKeyVault(context: Context) : AiKeyVault {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "ai_key.bin")

    override fun hasKey(): Boolean = file.exists() && file.length() > 0L

    override fun saveKey(value: String) {
        require(value.isNotBlank()) { "API Key 不能为空" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.trim().toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val buffer = ByteBuffer.allocate(1 + Int.SIZE_BYTES + iv.size + encrypted.size)
            .put(VERSION)
            .putInt(iv.size)
            .put(iv)
            .put(encrypted)
            .array()
        val temp = File(appContext.filesDir, "ai_key.bin.tmp")
        temp.writeBytes(buffer)
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    override fun readKey(): String? = runCatching {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        val buffer = ByteBuffer.wrap(bytes)
        if (buffer.get() != VERSION) return null
        val ivSize = buffer.int
        if (ivSize !in 12..32 || buffer.remaining() <= ivSize) return null
        val iv = ByteArray(ivSize).also(buffer::get)
        val encrypted = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, existingSecretKey() ?: return null, GCMParameterSpec(128, iv))
        cipher.doFinal(encrypted).toString(Charsets.UTF_8)
    }.getOrNull()

    override fun clear() {
        file.delete()
        File(appContext.filesDir, "ai_key.bin.tmp").delete()
        runCatching {
            val keyStore = keyStore()
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    private fun secretKey(): SecretKey = existingSecretKey() ?: createSecretKey()

    private fun existingSecretKey(): SecretKey? =
        keyStore().getKey(KEY_ALIAS, null) as? SecretKey

    private fun createSecretKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "loseweight_ai_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val VERSION: Byte = 1
    }
}

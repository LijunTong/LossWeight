package com.joont.loseweight.data.backup

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.format.DateTimeParseException

/** 只认本应用 v1 JSON；先做大小、编码、白名单、校验和与字段检查，任何失败都不触碰现有数据。 */
object BackupCodec {
    const val FORMAT = "loseweight-backup"
    const val SCHEMA_VERSION = 3
    const val MAX_BYTES = 50 * 1024 * 1024
    private const val FILE_FORMAT_ERROR = "这不是可识别的「减肥」完整备份文件。"
    private const val DIGEST_ERROR = "备份完整性校验失败，文件可能损坏或被修改，未导入。"

    private val json = Json {
        ignoreUnknownKeys = false
        encodeDefaults = true
        explicitNulls = true
    }

    fun encode(payload: BackupPayload, appVersion: String, exportedAtMillis: Long = System.currentTimeMillis()): String {
        val payloadElement = json.encodeToJsonElement(BackupPayload.serializer(), payload)
        val digest = sha256Hex(canonical(payloadElement).toByteArray(StandardCharsets.UTF_8))
        val envelope = BackupEnvelope(
            appVersion = appVersion,
            exportedAt = Instant.ofEpochMilli(exportedAtMillis).toString(),
            payload = payload,
            integrity = BackupIntegrity(digestOfPayload = digest),
        )
        return json.encodeToString(envelope)
    }

    fun decode(bytes: ByteArray): BackupParseResult {
        if (bytes.isEmpty()) return BackupParseResult.Failure("备份文件是空的，未导入。")
        if (bytes.size > MAX_BYTES) return BackupParseResult.Failure("备份文件超过 50 MB 上限，未导入。")
        val text = try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            return BackupParseResult.Failure("备份文件编码无效，未导入。")
        }
        return decode(text)
    }

    fun decode(text: String): BackupParseResult {
        if (text.isBlank()) return BackupParseResult.Failure("备份文件是空的，未导入。")
        return try {
            val root = json.parseToJsonElement(text) as? JsonObject ?: return BackupParseResult.Failure(FILE_FORMAT_ERROR)
            if ((root["format"] as? JsonPrimitive)?.content != FORMAT) return BackupParseResult.Failure(FILE_FORMAT_ERROR)
            val schema = (root["schemaVersion"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return BackupParseResult.Failure(FILE_FORMAT_ERROR)
            if (schema !in 1..SCHEMA_VERSION) return BackupParseResult.Failure("备份版本不受支持（支持版本 1–$SCHEMA_VERSION），请使用匹配的应用版本，未导入。")
            val payloadElement = root["payload"] ?: return BackupParseResult.Failure(FILE_FORMAT_ERROR)
            val integrity = root["integrity"] as? JsonObject ?: return BackupParseResult.Failure(DIGEST_ERROR)
            val algorithm = (integrity["algorithm"] as? JsonPrimitive)?.content
            val declared = (integrity["digestOfPayload"] as? JsonPrimitive)?.content ?: return BackupParseResult.Failure(DIGEST_ERROR)
            if (algorithm != "SHA-256" || declared.length != 64 || !declared.all { it in "0123456789abcdefABCDEF" }) return BackupParseResult.Failure(DIGEST_ERROR)
            val actual = sha256Hex(canonical(payloadElement).toByteArray(StandardCharsets.UTF_8))
            if (!MessageDigest.isEqual(declared.lowercase().toByteArray(StandardCharsets.UTF_8), actual.toByteArray(StandardCharsets.UTF_8))) {
                return BackupParseResult.Failure(DIGEST_ERROR)
            }
            val envelope = json.decodeFromJsonElement(BackupEnvelope.serializer(), root)
            if (envelope.format != FORMAT || envelope.schemaVersion !in 1..SCHEMA_VERSION) return BackupParseResult.Failure(FILE_FORMAT_ERROR)
            if (envelope.appVersion.isBlank() || envelope.appVersion.length > 64) return BackupParseResult.Failure(FILE_FORMAT_ERROR)
            try {
                Instant.parse(envelope.exportedAt)
            } catch (e: DateTimeParseException) {
                return BackupParseResult.Failure("备份导出时间格式无效，未导入。")
            }
            val semanticError = BackupValidator.validate(envelope.payload)
            if (semanticError != null) return BackupParseResult.Failure(semanticError)
            BackupParseResult.Success(envelope)
        } catch (e: StackOverflowError) {
            BackupParseResult.Failure(FILE_FORMAT_ERROR)
        } catch (e: Exception) {
            BackupParseResult.Failure("备份文件损坏、格式不正确或包含不支持的字段，未导入。")
        }
    }

    fun preview(envelope: BackupEnvelope): BackupPreview {
        val p = envelope.payload
        return BackupPreview(envelope.exportedAt, envelope.appVersion, p.foodEntries.size, p.exerciseEntries.size, p.weightEntries.size, p.profile != null)
    }

    internal fun canonical(element: JsonElement): String = when (element) {
        is JsonObject -> element.entries.sortedBy { it.key }.joinToString(prefix = "{", postfix = "}", separator = ",") { (key, value) ->
            JsonPrimitive(key).toString() + ":" + canonical(value)
        }
        is JsonArray -> element.joinToString(prefix = "[", postfix = "]", separator = ",") { canonical(it) }
        is JsonNull -> "null"
        is JsonPrimitive -> element.toString()
    }

    private fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

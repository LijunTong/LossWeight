package com.joont.loseweight.data.backup

import com.joont.loseweight.data.AppPreferences
import com.joont.loseweight.data.local.WaterEntryEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class BackupCodecTest {
    private fun payload() = BackupPayload(
        settings = AppPreferences(displayName = "小禾", waterGoalMl = 1800, breakfastEnabled = true),
        waterEntries = listOf(WaterEntryEntity("w1", 20_000, 250, 1_700_000_000_000)),
    )

    private fun encode(): String = BackupCodec.encode(payload(), "0.1.0", 1_700_000_000_000)

    private fun objectOf(text: String) = Json.parseToJsonElement(text) as JsonObject

    private fun reseal(root: JsonObject, payload: JsonObject): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(BackupCodec.canonical(payload).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return JsonObject(
            root + ("payload" to payload) + ("integrity" to JsonObject(mapOf("algorithm" to JsonPrimitive("SHA-256"), "digestOfPayload" to JsonPrimitive(digest))))
        ).toString()
    }

    @Test fun roundTripPreservesPayloadAndPreview() {
        val result = BackupCodec.decode(encode().toByteArray(Charsets.UTF_8))
        assertTrue(result.toString(), result is BackupParseResult.Success)
        val envelope = (result as BackupParseResult.Success).envelope
        assertEquals(payload(), envelope.payload)
        assertEquals("2023-11-14T22:13:20Z", envelope.exportedAt)
        assertEquals("0.1.0", envelope.appVersion)
        assertEquals(0, BackupCodec.preview(envelope).foodEntryCount)
    }

    @Test fun tamperedPayloadFailsIntegrityEvenWithValidJson() {
        val original = encode()
        val changed = original.replace("\"waterGoalMl\":1800", "\"waterGoalMl\":2500")
        assertTrue(changed != original)
        val result = BackupCodec.decode(changed)
        assertTrue(result is BackupParseResult.Failure)
        assertTrue((result as BackupParseResult.Failure).message.contains("完整性校验失败"))
    }

    @Test fun unsupportedSchemaIsRejectedBeforeImport() {
        val changed = encode().replace("\"schemaVersion\":2", "\"schemaVersion\":3")
        val result = BackupCodec.decode(changed)
        assertTrue(result is BackupParseResult.Failure)
        assertTrue((result as BackupParseResult.Failure).message.contains("版本不受支持"))
    }

    @Test fun unknownPayloadFieldIsRejectedEvenWhenChecksumIsValid() {
        val root = objectOf(encode())
        val payload = objectOf(root["payload"].toString())
        val unknown = JsonObject(payload + ("unexpectedField" to JsonPrimitive("x")))
        val result = BackupCodec.decode(reseal(root, unknown))
        assertTrue(result is BackupParseResult.Failure)
    }

    @Test fun invalidSemanticValueIsRejectedEvenWhenChecksumIsValid() {
        val root = objectOf(encode())
        val payload = objectOf(root["payload"].toString())
        val settings = objectOf(payload["settings"].toString())
        val changedSettings = JsonObject(settings + ("waterGoalMl" to JsonPrimitive(99_999)))
        val changedPayload = JsonObject(payload + ("settings" to changedSettings))
        val result = BackupCodec.decode(reseal(root, changedPayload))
        assertTrue(result is BackupParseResult.Failure)
        assertTrue((result as BackupParseResult.Failure).message.contains("超出允许范围"))
    }

    @Test fun invalidEncodingAndGarbageNeverThrowOrReturnSuccess() {
        assertTrue(BackupCodec.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte())) is BackupParseResult.Failure)
        assertTrue(BackupCodec.decode("not json") is BackupParseResult.Failure)
        assertTrue(BackupCodec.decode("") is BackupParseResult.Failure)
    }

    @Test fun diagnosticRetentionStaysDeviceLocalAndDoesNotChangeBackupV2() {
        val encoded = BackupCodec.encode(
            BackupPayload(settings = AppPreferences(diagnosticLogRetentionDays = 90)),
            "0.2.7",
            1_700_000_000_000,
        )
        assertFalse(encoded.contains("diagnosticLogRetentionDays"))
        val decoded = BackupCodec.decode(encoded) as BackupParseResult.Success
        assertEquals(30, decoded.envelope.payload.settings.diagnosticLogRetentionDays)
    }
}

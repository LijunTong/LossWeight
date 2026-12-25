package com.joont.loseweight.ui.ai

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.ai.AiKeyVault
import com.joont.loseweight.data.ai.AiPhotoPreviewStore
import com.joont.loseweight.data.ai.AiRepository
import com.joont.loseweight.data.diagnostics.DiagnosticLogStore
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiCompletionResult
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiImageInput
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderConfig
import com.joont.loseweight.domain.ai.AiStreamEvent
import com.joont.loseweight.domain.photo.PhotoKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class AiPhotoSendTest {
    @Test
    fun photoUserMessageAppearsBeforeModelReplies() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val previewDirectory = File(context.cacheDir, "ai_photo_preview_send_test_${System.nanoTime()}")
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            runBlocking {
                val settings = SettingsStore(context)
                settings.saveAiConfiguration(
                    providerId = "custom",
                    baseUrl = "https://example.invalid/v1",
                    model = "vision-model",
                    contextScope = "DETAILED",
                    consentFingerprint = "",
                )
                val gate = CompletableDeferred<Unit>()
                val provider = object : AiProvider {
                    override suspend fun listModels(config: AiProviderConfig): AiModelsResult = error("unused")

                    override suspend fun complete(
                        config: AiProviderConfig,
                        messages: List<AiChatMessage>,
                    ): AiCompletionResult = error("unused")

                    override suspend fun completeWithImage(
                        config: AiProviderConfig,
                        prompt: String,
                        image: AiImageInput,
                    ): AiCompletionResult {
                        gate.await()
                        return AiCompletionResult.Success(
                            content = """
                                {"kind":"NUTRITION_LABEL","names":[{"text":"雪碧"}],"basis":"PER_100_ML",
                                "serving":{"description":"100毫升","volumeMlLow":100,"volumeMlHigh":100,"origin":"LABEL"},
                                "kcal":{"kind":"label","value":149,"unit":"kJ"},
                                "proteinG":{"kind":"label","value":0,"unit":"g"},
                                "fatG":{"kind":"label","value":0,"unit":"g"},
                                "carbsG":{"kind":"label","value":8.6,"unit":"g"},
                                "confidence":"HIGH"}
                            """.trimIndent(),
                            model = "vision-model",
                        )
                    }

                    override fun stream(
                        config: AiProviderConfig,
                        messages: List<AiChatMessage>,
                    ): Flow<AiStreamEvent> = emptyFlow()

                    override suspend fun test(config: AiProviderConfig): AiConnectionTestResult = error("unused")
                }
                val repository = AiRepository(
                    db = db,
                    settings = settings,
                    keyVault = object : AiKeyVault {
                        override fun hasKey(): Boolean = true
                        override fun saveKey(value: String) = Unit
                        override fun readKey(): String = "test-key"
                        override fun clear() = Unit
                    },
                    provider = provider,
                    photoPreviewStore = AiPhotoPreviewStore(previewDirectory),
                )
                val viewModel = AiAssistantViewModel(
                    repository = repository,
                    diagnostics = DiagnosticLogStore(context, db, settings),
                )
                withTimeout(10_000) { viewModel.state.first { it.hasKey && it.baseUrl.isNotBlank() } }

                val finished = CompletableDeferred<String?>()
                val preview = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(0xFF33AA55.toInt())
                }.asImageBitmap()
                viewModel.recognizePhoto(
                    kind = PhotoKind.NUTRITION_LABEL,
                    mimeType = "image/jpeg",
                    base64 = "AAAA",
                    userText = "",
                    preview = preview,
                    onFinished = { finished.complete(it) },
                )
                val whileWaiting = withTimeout(10_000) {
                    viewModel.state.first { state -> state.messages.any { it.role == "user" } }
                }
                assertTrue(whileWaiting.sending)
                assertEquals(1, whileWaiting.messages.size)
                assertTrue(whileWaiting.messages.single().text.contains("配料表"))
                val userMessageId = whileWaiting.messages.single().id
                val withPreview = withTimeout(10_000) {
                    viewModel.state.first { state -> state.photoPreviews.containsKey(userMessageId) }
                }
                assertNotNull(withPreview.photoPreviews[userMessageId])

                gate.complete(Unit)
                assertNull(withTimeout(10_000) { finished.await() })
                val afterReply = withTimeout(10_000) {
                    viewModel.state.first { state -> state.messages.any { it.role == "assistant" } }
                }
                assertEquals(2, afterReply.messages.size)
                assertTrue(afterReply.messages.any { it.role == "assistant" && it.envelope?.photo != null })

                val reloaded = AiAssistantViewModel(
                    repository = repository,
                    diagnostics = DiagnosticLogStore(context, db, settings),
                )
                val restored = withTimeout(10_000) {
                    reloaded.state.first { state ->
                        state.messages.any { it.role == "assistant" } &&
                            state.photoPreviews.containsKey(userMessageId)
                    }
                }
                val restoredPreview = restored.photoPreviews[userMessageId]
                assertNotNull(restoredPreview)
                assertEquals(64, restoredPreview?.width)
                assertEquals(48, restoredPreview?.height)
            }
        } finally {
            Dispatchers.resetMain()
            db.close()
            previewDirectory.deleteRecursively()
        }
    }
}

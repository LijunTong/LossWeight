package com.joont.loseweight.data.ai

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.local.AiMessageEntity
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiCompletionResult
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderConfig
import com.joont.loseweight.domain.ai.AiStreamEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AiRepositoryPhotoPreviewTest {
    @Test
    fun deleteAndClearChatRemoveStoredPreviewFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val root = File(context.cacheDir, "ai_photo_preview_repo_test_${System.nanoTime()}")
        try {
            val settings = SettingsStore(context)
            settings.saveAiConfiguration(
                providerId = "custom",
                baseUrl = "https://example.invalid/v1",
                model = "vision-model",
                contextScope = "DETAILED",
                consentFingerprint = "",
            )
            val store = AiPhotoPreviewStore(File(root, "ai_photo_previews"))
            val repository = AiRepository(
                db = db,
                settings = settings,
                keyVault = object : AiKeyVault {
                    override fun hasKey(): Boolean = false
                    override fun saveKey(value: String) = Unit
                    override fun readKey(): String? = null
                    override fun clear() = Unit
                },
                provider = object : AiProvider {
                    override suspend fun listModels(config: AiProviderConfig): AiModelsResult = error("unused")

                    override suspend fun complete(
                        config: AiProviderConfig,
                        messages: List<AiChatMessage>,
                    ): AiCompletionResult = error("unused")

                    override fun stream(
                        config: AiProviderConfig,
                        messages: List<AiChatMessage>,
                    ): Flow<AiStreamEvent> = emptyFlow()

                    override suspend fun test(config: AiProviderConfig): AiConnectionTestResult = error("unused")
                },
                photoPreviewStore = store,
            )
            val conversationId = repository.conversationId()
            val dao = db.aiMessageDao()
            listOf("first", "second").forEachIndexed { index, id ->
                dao.upsert(
                    AiMessageEntity(
                        id = id,
                        conversationId = conversationId,
                        role = "user",
                        text = "",
                        structuredJson = null,
                        createdAtMillis = index.toLong() + 1L,
                    ),
                )
                assertTrue(store.save(id, byteArrayOf((index + 1).toByte())))
            }

            assertTrue(repository.deleteMessage("first"))
            assertTrue(store.load(listOf("first")).isEmpty())
            assertTrue(store.load(listOf("second")).containsKey("second"))

            repository.clearMessages()
            assertTrue(store.load(listOf("second")).isEmpty())
            assertTrue(dao.getConversation(conversationId).isEmpty())
        } finally {
            db.close()
            root.deleteRecursively()
        }
    }
}

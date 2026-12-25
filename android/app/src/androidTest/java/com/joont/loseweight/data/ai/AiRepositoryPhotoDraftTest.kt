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
import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderConfig
import com.joont.loseweight.domain.ai.AiResponseKind
import com.joont.loseweight.domain.ai.AiStreamEvent
import com.joont.loseweight.domain.ai.FoodDraft
import com.joont.loseweight.domain.model.FoodSourceLabels
import com.joont.loseweight.domain.photo.MeasureOrigin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AiRepositoryPhotoDraftTest {
    @Test
    fun assistantPhotoResultCanPrepareDraftOnce() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.aiMessageDao()
            dao.upsert(
                AiMessageEntity(
                    id = "photo-result",
                    conversationId = "conversation",
                    role = "assistant",
                    text = "配料表读取",
                    structuredJson = null,
                    createdAtMillis = 1L,
                ),
            )
            val repository = AiRepository(
                db = db,
                settings = SettingsStore(context),
                keyVault = object : AiKeyVault {
                    override fun hasKey(): Boolean = false
                    override fun saveKey(value: String) = Unit
                    override fun readKey(): String? = null
                    override fun clear() = Unit
                },
                provider = object : AiProvider {
                    override suspend fun listModels(config: AiProviderConfig): AiModelsResult =
                        error("unused")

                    override suspend fun complete(
                        config: AiProviderConfig,
                        messages: List<AiChatMessage>,
                    ): AiCompletionResult = error("unused")

                    override fun stream(
                        config: AiProviderConfig,
                        messages: List<AiChatMessage>,
                    ): Flow<AiStreamEvent> = emptyFlow()

                    override suspend fun test(config: AiProviderConfig): AiConnectionTestResult =
                        error("unused")
                },
                photoPreviewStore = AiPhotoPreviewStore(context),
            )
            val draft = FoodDraft(
                date = "2026-12-25",
                meal = "加餐",
                name = "雪碧",
                grams = 330.0,
                kcal = 118.8,
                proteinG = 0.0,
                fatG = 0.0,
                carbsG = 28.4,
                photoOrigin = MeasureOrigin.LABEL,
            )

            assertNull(repository.appendPhotoMealDraft("photo-result", draft))
            val saved = dao.getById(AiRepository.photoDraftMessageId("photo-result"))
            assertNotNull(saved)
            assertEquals("assistant", saved?.role)
            assertEquals("conversation", saved?.conversationId)

            assertNull(repository.appendPhotoMealDraft("photo-result", draft))
            assertEquals(2, dao.getConversation("conversation").size)

            val renamed = draft.copy(name = "雪碧（改名）", photoOrigin = MeasureOrigin.USER_INPUT)
            val result = repository.applyDraft(
                AiRepository.photoDraftMessageId("photo-result"),
                AiEnvelope(AiResponseKind.RECORD_DRAFTS, "请确认", drafts = listOf(renamed)),
                LocalDate.of(2026, 12, 25),
            )
            assertTrue(result is AiApplyResult.Applied)
            val entry = db.foodEntryDao().getForDay(LocalDate.of(2026, 12, 25).toEpochDay()).single()
            assertEquals("雪碧（改名）", entry.nameSnapshot)
            assertEquals(FoodSourceLabels.PHOTO_MANUAL, entry.source)
        } finally {
            db.close()
        }
    }
}

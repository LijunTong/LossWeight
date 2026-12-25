package com.joont.loseweight.di

import android.content.Context
import com.joont.loseweight.BuildConfig
import com.joont.loseweight.data.HealthRepository
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.StepCounterStore
import com.joont.loseweight.data.StepSensorSource
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.update.GitHubUpdateRepository
import com.joont.loseweight.data.update.UpdateWorkController
import com.joont.loseweight.data.ai.AiRepository
import com.joont.loseweight.data.ai.AiKeyVault
import com.joont.loseweight.data.ai.AiPhotoPreviewStore
import com.joont.loseweight.data.ai.AndroidAiKeyVault
import com.joont.loseweight.data.ai.OpenAiCompatibleProvider
import com.joont.loseweight.data.diagnostics.DiagnosticLogStore
import com.joont.loseweight.domain.update.UpdateRepository

/** MVP 手动依赖注入：单 Activity、单 app 模块，不引入 DI 框架。 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val settings: SettingsStore = SettingsStore(context)
    val diagnostics: DiagnosticLogStore = DiagnosticLogStore(context.applicationContext, database, settings)
    val stepCounterStore: StepCounterStore = StepCounterStore(context.applicationContext)
    val stepSensorSource: StepSensorSource = StepSensorSource(context.applicationContext)
    private val aiKeyVault: AiKeyVault = AndroidAiKeyVault(context.applicationContext)
    private val aiPhotoPreviewStore: AiPhotoPreviewStore = AiPhotoPreviewStore(context.applicationContext)
    val repository: HealthRepository = HealthRepository(context.applicationContext, database, settings, stepCounterStore, aiKeyVault, aiPhotoPreviewStore)
    val updateRepository: UpdateRepository = GitHubUpdateRepository(BuildConfig.VERSION_NAME, context.applicationContext.cacheDir)
    val updateWorkController: UpdateWorkController = UpdateWorkController(context.applicationContext)
    val aiRepository: AiRepository = AiRepository(
        database,
        settings,
        aiKeyVault,
        OpenAiCompatibleProvider(),
        aiPhotoPreviewStore,
    )
}

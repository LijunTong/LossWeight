package com.joont.loseweight.data.update

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class UpdateWorkState(
    val enqueued: Boolean = false,
    val running: Boolean = false,
    val progress: Int = 0,
    val localPath: String? = null,
    val failed: Boolean = false,
)

/** 把 WorkManager 的后台下载状态映射成界面可直接消费的单一状态。 */
class UpdateWorkController(context: Context) {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    fun enqueue(url: String, version: String) = UpdateDownloadWorker.enqueue(appContext, url, version)

    fun cancel() = workManager.cancelUniqueWork(UpdateDownloadWorker.UNIQUE_NAME)

    val state: Flow<UpdateWorkState> = workManager.getWorkInfosForUniqueWorkFlow(UpdateDownloadWorker.UNIQUE_NAME).map { infos ->
        val info = infos.firstOrNull() ?: return@map UpdateWorkState()
        when (info.state) {
            WorkInfo.State.ENQUEUED -> UpdateWorkState(enqueued = true)
            WorkInfo.State.RUNNING -> UpdateWorkState(enqueued = true, running = true, progress = info.progress.getInt(UpdateDownloadWorker.KEY_PROGRESS, 0))
            WorkInfo.State.SUCCEEDED -> UpdateWorkState(enqueued = true, progress = 100, localPath = info.outputData.getString(UpdateDownloadWorker.KEY_LOCAL_PATH))
            WorkInfo.State.FAILED, WorkInfo.State.BLOCKED -> UpdateWorkState(enqueued = true, failed = true)
            WorkInfo.State.CANCELLED -> UpdateWorkState()
        }
    }
}

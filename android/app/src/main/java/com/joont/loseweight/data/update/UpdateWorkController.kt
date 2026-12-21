package com.joont.loseweight.data.update

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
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
    private val verifier = ApkUpdateVerifier(appContext)

    fun enqueue(url: String, version: String, sha256: String) =
        UpdateDownloadWorker.enqueue(appContext, url, version, sha256)

    fun cancel() {
        workManager.cancelUniqueWork(UpdateDownloadWorker.UNIQUE_NAME)
        // 已完成的记录不会被 cancel 清掉，prune 后才能回到「可重新检查更新」的状态。
        workManager.pruneWork()
    }

    val state: Flow<UpdateWorkState> = workManager.getWorkInfosForUniqueWorkFlow(UpdateDownloadWorker.UNIQUE_NAME).map { infos ->
        val info = infos.firstOrNull() ?: return@map UpdateWorkState()
        when (info.state) {
            WorkInfo.State.ENQUEUED -> UpdateWorkState(enqueued = true)
            WorkInfo.State.RUNNING -> UpdateWorkState(enqueued = true, running = true, progress = info.progress.getInt(UpdateDownloadWorker.KEY_PROGRESS, 0))
            WorkInfo.State.SUCCEEDED -> {
                val path = info.outputData.getString(UpdateDownloadWorker.KEY_LOCAL_PATH)
                val file = path?.let(::File)
                if (file != null && verifier.isValidUpdate(file)) {
                    UpdateWorkState(enqueued = true, progress = 100, localPath = file.absolutePath)
                } else {
                    file?.delete()
                    workManager.cancelUniqueWork(UpdateDownloadWorker.UNIQUE_NAME)
                    workManager.pruneWork()
                    UpdateWorkState()
                }
            }
            WorkInfo.State.FAILED, WorkInfo.State.BLOCKED -> UpdateWorkState(enqueued = true, failed = true)
            WorkInfo.State.CANCELLED -> UpdateWorkState()
        }
    }.flowOn(Dispatchers.IO)
}

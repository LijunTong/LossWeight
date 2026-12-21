package com.joont.loseweight.data.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.joont.loseweight.LoseWeightApp
import com.joont.loseweight.R
import com.joont.loseweight.UpdateInstallActivity
import com.joont.loseweight.data.diagnostics.DiagnosticLogArea
import com.joont.loseweight.data.diagnostics.DiagnosticLogCode
import com.joont.loseweight.data.diagnostics.DiagnosticLogLevel
import com.joont.loseweight.data.diagnostics.DiagnosticLogStage
import com.joont.loseweight.domain.update.UpdateDownloadResult
import java.io.File
import kotlinx.coroutines.CancellationException

/** 在应用退到后台后继续下载 GitHub 发布的安装包，并报告进度。 */
class UpdateDownloadWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    companion object {
        const val UNIQUE_NAME = "github_apk_download"
        const val KEY_URL = "apk_url"
        const val KEY_VERSION = "version"
        const val KEY_SHA256 = "apk_sha256"
        const val KEY_PROGRESS = "progress"
        const val KEY_LOCAL_PATH = "local_path"
        private const val CHANNEL_ID = "update_download"
        private const val PROGRESS_NOTIFICATION_ID = 4101
        private const val DONE_NOTIFICATION_ID = 4102

        fun enqueue(context: Context, url: String, version: String, sha256: String) {
            val request = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
                .setInputData(workDataOf(KEY_URL to url, KEY_VERSION to version, KEY_SHA256 to sha256))
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "更新下载", NotificationManager.IMPORTANCE_LOW),
                )
            }
        }

        private fun canNotify(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        private fun progressNotification(context: Context, version: String, progress: Int): NotificationCompat.Builder {
            ensureChannel(context)
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("正在下载更新 $version")
                .setContentText("已下载 $progress%")
                .setProgress(100, progress, false)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
        }

        /** Android 10+ 必须声明前台服务类型，否则系统会以 type none 拒绝并杀掉进程。 */
        private fun foregroundInfo(context: Context, version: String, progress: Int): ForegroundInfo {
            val notification = progressNotification(context, version, progress).build()
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ForegroundInfo(PROGRESS_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                ForegroundInfo(PROGRESS_NOTIFICATION_ID, notification)
            }
        }
    }

    override suspend fun doWork(): Result {
        val container = (applicationContext as LoseWeightApp).container
        val url = inputData.getString(KEY_URL) ?: run {
            container.diagnostics.record(
                DiagnosticLogLevel.ERROR,
                DiagnosticLogArea.UPDATE,
                DiagnosticLogCode.UPDATE_DOWNLOAD_FAILED,
                DiagnosticLogStage.UPDATE_DOWNLOAD,
                "MISSING_URL",
            )
            return Result.failure()
        }
        val version = inputData.getString(KEY_VERSION).orEmpty()
        val expectedSha256 = inputData.getString(KEY_SHA256) ?: return Result.failure()
        val context = applicationContext
        setForegroundAsync(foregroundInfo(context, version, 0))
        var lastShown = 0
        var downloadError: Throwable? = null
        val repo = container.updateRepository
        val result = try {
            repo.downloadApk(url, expectedSha256) { percent ->
                setProgressAsync(workDataOf(KEY_PROGRESS to percent))
                if (percent - lastShown >= 10 || percent == 100) {
                    lastShown = percent
                    setForegroundAsync(foregroundInfo(context, version, percent))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            downloadError = e
            UpdateDownloadResult.Failed
        }
        return when (result) {
            is UpdateDownloadResult.Ready -> {
                val file = File(result.localPath)
                if (!ApkUpdateVerifier(context).isValidUpdate(file, expectedSha256)) {
                    file.delete()
                    return Result.failure()
                }
                postCompletion(context, version, result.localPath)
                Result.success(workDataOf(KEY_LOCAL_PATH to result.localPath, KEY_VERSION to version))
            }
            UpdateDownloadResult.Failed -> {
                container.diagnostics.record(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.UPDATE,
                    DiagnosticLogCode.UPDATE_DOWNLOAD_FAILED,
                    DiagnosticLogStage.UPDATE_DOWNLOAD,
                    "DOWNLOAD_FAILED",
                    error = downloadError,
                )
                Result.failure()
            }
        }
    }

    private fun postCompletion(context: Context, version: String, localPath: String) {
        if (!canNotify(context)) return
        val intent = Intent(context, UpdateInstallActivity::class.java)
            .putExtra(UpdateInstallActivity.KEY_LOCAL_PATH, localPath)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context, DONE_NOTIFICATION_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("更新已下载")
            .setContentText("点按安装 $version")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        runCatching { NotificationManagerCompat.from(context).notify(DONE_NOTIFICATION_ID, notification) }
    }
}

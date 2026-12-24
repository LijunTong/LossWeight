package com.joont.loseweight.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.joont.loseweight.MainActivity
import com.joont.loseweight.R
import com.joont.loseweight.data.AppPreferences
import com.joont.loseweight.domain.reminder.ReminderSchedule
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** 引导里主动开启提醒后的真实结果，供界面如实告知用户，不把已保存当成系统一定能显示。 */
enum class OnboardingReminderOutcome { TEST_SHOWN, TEST_NOT_SHOWN, FAILED }

/** 本地非精确提醒：只调度用户主动开启且时间合法的类别，不申请精确闹钟权限。 */
class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext

    fun sync(prefs: AppPreferences) {
        val manager = WorkManager.getInstance(appContext)
        val dailyKinds = listOf("BREAKFAST", "LUNCH", "DINNER", "WEIGHT", "WATER")
        for (kind in dailyKinds) {
            val name = "reminder_$kind"
            val minutes = prefs.reminderMinutes(kind)
            if (prefs.isReminderEnabled(kind) && ReminderSchedule.isAllowed(minutes)) {
                val delay = ReminderSchedule.delayMillisUntilNext(System.currentTimeMillis(), ZoneId.systemDefault(), minutes)
                val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(ReminderWorker.KEY_KIND to kind))
                    .addTag(TAG_REMINDER)
                    .build()
                manager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
            } else {
                manager.cancelUniqueWork(name)
            }
        }
        val weeklyName = "weekly_review"
        if (prefs.weeklyReviewEnabled && ReminderSchedule.isAllowed(WEEKLY_MINUTES)) {
            val delay = ReminderSchedule.delayMillisUntilNext(System.currentTimeMillis(), ZoneId.systemDefault(), WEEKLY_MINUTES)
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(14, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderWorker.KEY_KIND to "WEEKLY"))
                .addTag(TAG_REMINDER)
                .build()
            manager.enqueueUniquePeriodicWork(weeklyName, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        } else {
            manager.cancelUniqueWork(weeklyName)
        }
        val waistName = "reminder_WAIST"
        if (prefs.waistEnabled && ReminderSchedule.isAllowed(prefs.waistMinutes)) {
            val delay = ReminderSchedule.delayMillisUntilNextWeekly(System.currentTimeMillis(), ZoneId.systemDefault(), prefs.waistMinutes)
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderWorker.KEY_KIND to "WAIST"))
                .addTag(TAG_REMINDER)
                .build()
            manager.enqueueUniquePeriodicWork(waistName, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        } else {
            manager.cancelUniqueWork(waistName)
        }
    }

    /** 用户刚授权并开启提醒后立即送出一条测试通知，确认系统真的能显示。 */
    fun showTestReminder(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false
        ensureReminderChannels(appContext)
        val openApp = PendingIntent.getActivity(
            appContext, 0, Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = "提醒已经准备好了。以后到点我会轻轻提醒你，不用一直记着打开应用。"
        val notification = NotificationCompat.Builder(appContext, ReminderWorker.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(appContext.getString(R.string.app_name) + " · 测试提醒")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return runCatching {
            manager.notify(TEST_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun cancelAll() {
        val manager = WorkManager.getInstance(appContext)
        manager.cancelAllWorkByTag(TAG_REMINDER)
        for (kind in listOf("BREAKFAST", "LUNCH", "DINNER", "WEIGHT", "WAIST", "WATER", "WEEKLY")) manager.cancelUniqueWork("reminder_$kind")
        manager.cancelUniqueWork("weekly_review")
        NotificationManagerCompat.from(appContext).cancelAll()
    }

    companion object {
        const val TAG_REMINDER = "local_reminder"
        const val WEEKLY_MINUTES = 10 * 60
        private const val TEST_NOTIFICATION_ID = 0x52454d31
    }
}

/** 通知文案保持固定且温和，不包含任何体重、热量或饮食记录正文。 */
class ReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: return Result.success()
        val appContext = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return Result.success()
        ensureReminderChannels(appContext)
        val isWeekly = kind == "WEEKLY"
        val body = when (kind) {
            "BREAKFAST" -> "早餐时间到了。如果还没记，花 20 秒记一下就好。"
            "LUNCH" -> "午餐时间到了。慢慢吃，按自己的节奏来。"
            "DINNER" -> "晚餐时间到了。如果今天还没记，花 20 秒记一下就好。"
            "WEIGHT" -> "如果愿意，可以记一次体重。一天的数字说明不了什么。"
            "WAIST" -> "周末了，如果方便，可以量一次腰围。数字只是一条线索。"
            "WATER" -> "记得喝点水。按自己舒服的节奏来。"
            "WEEKLY" -> "两周了，花几分钟看看这段时间的变化吧。"
            else -> return Result.success()
        }
        val openApp = PendingIntent.getActivity(
            appContext, 0, Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(appContext, if (isWeekly) CHANNEL_WEEKLY else CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(appContext.getString(R.string.app_name) + " · 温和提醒")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(kind.hashCode(), notification)
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "reminder_kind"
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_WEEKLY = "weekly_review"
    }
}

private fun ensureReminderChannels(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    val reminders = NotificationChannel(ReminderWorker.CHANNEL_REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
    reminders.description = context.getString(R.string.channel_reminders_description)
    val weekly = NotificationChannel(ReminderWorker.CHANNEL_WEEKLY, context.getString(R.string.channel_weekly_review), NotificationManager.IMPORTANCE_DEFAULT)
    weekly.description = context.getString(R.string.channel_weekly_review_description)
    manager.createNotificationChannel(reminders)
    manager.createNotificationChannel(weekly)
}

package com.joont.loseweight.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.joont.loseweight.BuildConfig
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.ai.AiPhotoPreviewStore
import com.joont.loseweight.data.withoutAiConfiguration
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.local.MetaEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

const val HEALTH_DATA_EPOCH_KEY = "health_data_epoch"

/** 文件读写只在 Dispatchers.IO；导出在内存生成，不写缓存或日志。 */
class BackupRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val aiPhotoPreviewStore: AiPhotoPreviewStore,
) {
    suspend fun collectPayload(): BackupPayload = withContext(Dispatchers.IO) {
        val safeSettings = settings.current().withoutAiConfiguration()
        db.withTransaction {
            val profileDao = db.profileDao(); val screeningDao = db.screeningDao(); val consentDao = db.consentDao()
            BackupPayload(
                profile = profileDao.get(), screening = screeningDao.get(), consent = consentDao.get(),
                plans = db.backupDao().allPlans(), planAdjustments = db.backupDao().allAdjustments(),
                favoriteFoods = db.backupDao().allFavorites(), customFoods = db.backupDao().customFoods(), customPortions = db.backupDao().customPortions(),
                recipeComponents = db.backupDao().allRecipeComponents(),
                foodEntries = db.backupDao().allFoodEntries(), exerciseEntries = db.backupDao().allExerciseEntries(),
                dailySteps = db.bodyMetricDao().getAllSteps(), weightEntries = db.weightDao().getAll(),
                waistEntries = db.backupDao().allWaistEntries(), waterEntries = db.bodyMetricDao().getAllWater(),
                settings = safeSettings,
            )
        }
    }

    suspend fun encodeCurrentBackup(nowMillis: Long = System.currentTimeMillis()): String = withContext(Dispatchers.IO) {
        BackupCodec.encode(collectPayload(), BuildConfig.VERSION_NAME, nowMillis)
    }

    fun suggestedFileName(nowMillis: Long = System.currentTimeMillis()): String =
        "loseweight-backup-${DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(nowMillis))}.loseweight.json"

    fun suggestedCsvFileName(nowMillis: Long = System.currentTimeMillis()): String =
        "loseweight-details-${DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(nowMillis))}.zip"

    /** 通过系统文件选择器保存；返回 null 表示成功，否则为可展示给用户的温和错误。 */
    suspend fun writeBackupTo(uri: Uri, nowMillis: Long = System.currentTimeMillis()): String? = withContext(Dispatchers.IO) {
        try {
            val bytes = encodeCurrentBackup(nowMillis).toByteArray(Charsets.UTF_8)
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext "无法打开所选位置，备份未导出。"
            output.use { it.write(bytes); it.flush() }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "导出未完成。请确认所选位置可用并重试；本地记录未受影响。"
        }
    }

    /** 明细包未加密，内含四份独立 CSV；不走 JSON 备份恢复。 */
    suspend fun writeCsvBundleTo(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bytes = CsvExporter.zip(collectPayload())
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext "无法打开所选位置，明细未导出。"
            output.use { it.write(bytes); it.flush() }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "CSV 导出未完成。请确认所选位置可用并重试；本地记录未受影响。"
        }
    }

    suspend fun readAndDecode(uri: Uri): BackupParseResult = withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext BackupParseResult.Failure("无法读取所选文件，未导入。")
            val bytes = input.use { readLimited(it) } ?: return@withContext BackupParseResult.Failure("备份文件超过 50 MB 上限，未导入。")
            BackupCodec.decode(bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackupParseResult.Failure("无法读取备份文件，未导入。请确认文件完整且可访问。")
        } catch (e: OutOfMemoryError) {
            BackupParseResult.Failure("备份文件过大，未导入。")
        }
    }

    private fun readLimited(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            if (out.size() + n > BackupCodec.MAX_BYTES) return null
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    /**
     * 校验都已在解析阶段完成；覆盖恢复在 Room 事务内替换用户表。
     * 设置写入失败时用恢复前的内存快照回滚数据库，避免出现“数据已是新的、设置还是旧的”。
     */
    suspend fun restore(envelope: BackupEnvelope): String? = withContext(Dispatchers.IO) {
        val p = envelope.payload
        if (BackupValidator.validate(p) != null) return@withContext "备份内容未通过校验，本地数据未改动。"
        val missingFavorite = p.favoriteFoods.any { fav -> p.customFoods.none { it.id == fav.foodId } && db.foodDao().getItem(fav.foodId)?.isBuiltin != true }
        if (missingFavorite) return@withContext "备份引用了本机不存在的食物收藏，未导入。"
        val previous = try { collectPayload() } catch (e: Exception) { return@withContext "读取当前本地数据失败，未开始恢复，请重试。" }
        val previousEpoch = runCatching { db.metaDao().get(HEALTH_DATA_EPOCH_KEY) }.getOrNull()
        try {
            db.withTransaction {
                replaceUserTables(p)
                db.metaDao().put(MetaEntity(HEALTH_DATA_EPOCH_KEY, UUID.randomUUID().toString()))
            }
            try {
                settings.replaceAll(p.settings, preserveAiConfiguration = true)
            } catch (e: Exception) {
                val rolledBack = runCatching {
                    db.withTransaction {
                        replaceUserTables(previous)
                        db.metaDao().put(MetaEntity(HEALTH_DATA_EPOCH_KEY, previousEpoch.orEmpty()))
                    }
                }.isSuccess
                return@withContext if (rolledBack) "恢复失败，本地数据已保留。请确认文件来自本应用并重试。" else "恢复失败，且未能完整回滚。请先导出当前数据，再重新打开应用检查。"
            }
            // 恢复后旧对话里的卡片和撤销日志不再对应当前数据；即使清理失败，epoch 也会拒绝旧撤销。
            runCatching { db.aiMessageDao().clearAll() }
            runCatching { aiPhotoPreviewStore.clear() }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "恢复失败，本地数据已保留。请确认文件来自本应用并重试。"
        }
    }

    private suspend fun replaceUserTables(p: BackupPayload) {
        val backup = db.backupDao()
        backup.clearFavorites(); backup.clearFoodEntries(); backup.clearRecipeComponents(); backup.clearCustomPortions(); backup.clearCustomFoods()
        backup.clearExerciseEntries(); backup.clearSteps(); backup.clearWeight(); backup.clearWaist(); backup.clearWater()
        backup.clearPlanAdjustments(); backup.clearPlans(); backup.clearScreening(); backup.clearConsent(); backup.clearProfile()
        p.profile?.let { db.profileDao().save(it) }
        p.screening?.let { db.screeningDao().save(it) }
        p.consent?.let { db.consentDao().save(it) }
        p.plans.forEach { db.planDao().insert(it) }
        p.planAdjustments.forEach { db.planAdjustmentDao().save(it) }
        if (p.customFoods.isNotEmpty()) db.foodDao().upsertItems(p.customFoods)
        if (p.customPortions.isNotEmpty()) db.foodDao().upsertPortions(p.customPortions)
        if (p.recipeComponents.isNotEmpty()) db.recipeComponentDao().upsertAll(p.recipeComponents)
        p.favoriteFoods.forEach { db.foodDao().addFavorite(it) }
        p.foodEntries.forEach { db.foodEntryDao().upsert(it) }
        p.exerciseEntries.forEach { db.exerciseDao().upsert(it) }
        p.dailySteps.forEach { db.bodyMetricDao().upsertSteps(it) }
        p.weightEntries.forEach { db.weightDao().upsert(it) }
        p.waistEntries.forEach { db.bodyMetricDao().upsertWaist(it) }
        p.waterEntries.forEach { db.bodyMetricDao().insertWater(it) }
    }
}

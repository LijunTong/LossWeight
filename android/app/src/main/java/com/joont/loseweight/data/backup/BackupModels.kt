package com.joont.loseweight.data.backup

import com.joont.loseweight.data.AppPreferences
import com.joont.loseweight.data.local.ConsentStateEntity
import com.joont.loseweight.data.local.DailyStepsEntity
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FavoriteFoodEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodItemEntity
import com.joont.loseweight.data.local.FoodPortionEntity
import com.joont.loseweight.data.local.PlanAdjustmentEntity
import com.joont.loseweight.data.local.PlanEntity
import com.joont.loseweight.data.local.RecipeComponentEntity
import com.joont.loseweight.data.local.ScreeningStateEntity
import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.data.local.WaistEntryEntity
import com.joont.loseweight.data.local.WaterEntryEntity
import com.joont.loseweight.data.local.WeightEntryEntity
import kotlinx.serialization.Serializable

/** 完整备份 v1 的严格白名单。内置食物、运动目录和内部种子标记不属于用户数据。 */
@Serializable
data class BackupPayload(
    val profile: UserProfileEntity? = null,
    val screening: ScreeningStateEntity? = null,
    val consent: ConsentStateEntity? = null,
    val plans: List<PlanEntity> = emptyList(),
    val planAdjustments: List<PlanAdjustmentEntity> = emptyList(),
    val favoriteFoods: List<FavoriteFoodEntity> = emptyList(),
    val customFoods: List<FoodItemEntity> = emptyList(),
    val customPortions: List<FoodPortionEntity> = emptyList(),
    val recipeComponents: List<RecipeComponentEntity> = emptyList(),
    val foodEntries: List<FoodEntryEntity> = emptyList(),
    val exerciseEntries: List<ExerciseEntryEntity> = emptyList(),
    val dailySteps: List<DailyStepsEntity> = emptyList(),
    val weightEntries: List<WeightEntryEntity> = emptyList(),
    val waistEntries: List<WaistEntryEntity> = emptyList(),
    val waterEntries: List<WaterEntryEntity> = emptyList(),
    val settings: AppPreferences = AppPreferences(),
)

@Serializable
data class BackupIntegrity(val algorithm: String = "SHA-256", val digestOfPayload: String)

@Serializable
data class BackupEnvelope(
    val format: String = BackupCodec.FORMAT,
    val schemaVersion: Int = BackupCodec.SCHEMA_VERSION,
    val appVersion: String,
    val exportedAt: String,
    val payload: BackupPayload,
    val integrity: BackupIntegrity,
)

sealed interface BackupParseResult {
    data class Success(val envelope: BackupEnvelope) : BackupParseResult
    data class Failure(val message: String) : BackupParseResult
}

/** 给用户看的恢复前摘要，不包含任何健康数值。 */
data class BackupPreview(
    val exportedAt: String,
    val appVersion: String,
    val foodEntryCount: Int,
    val exerciseEntryCount: Int,
    val weightEntryCount: Int,
    val hasProfile: Boolean,
)

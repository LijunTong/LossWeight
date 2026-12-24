package com.joont.loseweight.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.joont.loseweight.domain.model.FoodIcon
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "age_years") val ageYears: Int,
    @ColumnInfo(name = "height_cm") val heightCm: Double,
    @ColumnInfo(name = "sex_for_energy") val sexForEnergy: String,
    @ColumnInfo(name = "activity_level") val activityLevel: String,
    @ColumnInfo(name = "start_weight_kg") val startWeightKg: Double,
    @ColumnInfo(name = "current_weight_goal_kg") val currentWeightGoalKg: Double,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Serializable
@Entity(tableName = "screening_state")
data class ScreeningStateEntity(
    @PrimaryKey val id: Int = 1,
    val status: String,
    @ColumnInfo(name = "reason_codes") val reasonCodes: String,
    @ColumnInfo(name = "rules_version") val rulesVersion: String,
    @ColumnInfo(name = "completed_at_millis") val completedAtMillis: Long?,
)

@Serializable
@Entity(tableName = "consent_state")
data class ConsentStateEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "privacy_policy_version") val privacyPolicyVersion: String,
    @ColumnInfo(name = "user_notice_version") val userNoticeVersion: String,
    @ColumnInfo(name = "accepted_at_millis") val acceptedAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "plan",
    indices = [Index("status"), Index("effective_from_epoch_day")],
)
data class PlanEntity(
    @PrimaryKey val id: String,
    val status: String,
    @ColumnInfo(name = "start_epoch_day") val startEpochDay: Long,
    @ColumnInfo(name = "duration_weeks") val durationWeeks: Int,
    @ColumnInfo(name = "bmr_kcal") val bmrKcal: Double,
    @ColumnInfo(name = "tdee_kcal") val tdeeKcal: Double,
    @ColumnInfo(name = "deficit_kcal") val deficitKcal: Double,
    @ColumnInfo(name = "target_kcal") val targetKcal: Int,
    @ColumnInfo(name = "protein_g") val proteinG: Int,
    @ColumnInfo(name = "fat_g") val fatG: Int,
    @ColumnInfo(name = "carbs_g") val carbsG: Int,
    @ColumnInfo(name = "formula_version") val formulaVersion: String,
    @ColumnInfo(name = "parent_plan_id") val parentPlanId: String?,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
    @ColumnInfo(name = "effective_from_epoch_day") val effectiveFromEpochDay: Long,
)

@Serializable
@Entity(
    tableName = "plan_adjustment",
    indices = [Index("evaluated_on_epoch_day"), Index("status")],
)
data class PlanAdjustmentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "from_plan_id") val fromPlanId: String,
    @ColumnInfo(name = "to_plan_id") val toPlanId: String?,
    @ColumnInfo(name = "evaluated_on_epoch_day") val evaluatedOnEpochDay: Long,
    @ColumnInfo(name = "rule_code") val ruleCode: String,
    val recommendation: String,
    @ColumnInfo(name = "delta_kcal") val deltaKcal: Int,
    @ColumnInfo(name = "evidence_json") val evidenceJson: String,
    val status: String,
    @ColumnInfo(name = "user_note") val userNote: String?,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "decided_at_millis") val decidedAtMillis: Long?,
)

@Serializable
@Entity(
    tableName = "food_item",
    indices = [Index("name"), Index("category"), Index("is_archived")],
)
data class FoodItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val aliases: String,
    val category: String,
    @ColumnInfo(name = "kcal_per100g") val kcalPer100g: Double,
    @ColumnInfo(name = "protein_per100g") val proteinPer100g: Double,
    @ColumnInfo(name = "fat_per100g") val fatPer100g: Double,
    @ColumnInfo(name = "carbs_per100g") val carbsPer100g: Double,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
    val source: String?,
    @ColumnInfo(name = "source_version") val sourceVersion: String?,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
    val icon: String = FoodIcon.OTHER.name,
)

@Serializable
@Entity(
    tableName = "food_portion",
    foreignKeys = [ForeignKey(
        entity = FoodItemEntity::class,
        parentColumns = ["id"],
        childColumns = ["food_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("food_id")],
)
data class FoodPortionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "food_id") val foodId: String,
    val label: String,
    val grams: Double,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "is_default") val isDefault: Boolean,
)

@Serializable
@Entity(
    tableName = "favorite_food",
    foreignKeys = [ForeignKey(
        entity = FoodItemEntity::class,
        parentColumns = ["id"],
        childColumns = ["food_id"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class FavoriteFoodEntity(
    @PrimaryKey @ColumnInfo(name = "food_id") val foodId: String,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "food_entry",
    indices = [Index("logged_epoch_day", "meal_type"), Index("food_id")],
)
data class FoodEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "logged_epoch_day") val loggedEpochDay: Long,
    @ColumnInfo(name = "meal_type") val mealType: String,
    @ColumnInfo(name = "food_id") val foodId: String?,
    @ColumnInfo(name = "name_snapshot") val nameSnapshot: String,
    val grams: Double,
    val kcal: Int,
    @ColumnInfo(name = "protein_g") val proteinG: Double,
    @ColumnInfo(name = "fat_g") val fatG: Double,
    @ColumnInfo(name = "carbs_g") val carbsG: Double,
    @ColumnInfo(name = "portion_label") val portionLabel: String?,
    val note: String?,
    @ColumnInfo(name = "logged_at_millis") val loggedAtMillis: Long,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
    /** 入账时的来源快照；旧记录无此字段时为 null，不推断成 AI 估算。 */
    val source: String? = null,
)

@Entity(tableName = "exercise_catalog")
data class ExerciseCatalogEntity(
    @PrimaryKey val id: String,
    val name: String,
    val met: Double,
    val category: String,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean,
    @ColumnInfo(name = "source_version") val sourceVersion: String?,
)

@Serializable
@Entity(
    tableName = "exercise_entry",
    indices = [Index("logged_epoch_day")],
)
data class ExerciseEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "logged_epoch_day") val loggedEpochDay: Long,
    @ColumnInfo(name = "exercise_type_id") val exerciseTypeId: String?,
    @ColumnInfo(name = "name_snapshot") val nameSnapshot: String,
    @ColumnInfo(name = "duration_min") val durationMin: Int,
    val intensity: String,
    val met: Double,
    @ColumnInfo(name = "weight_snapshot_kg") val weightSnapshotKg: Double,
    @ColumnInfo(name = "kcal_estimated") val kcalEstimated: Int,
    @ColumnInfo(name = "is_strength") val isStrength: Boolean,
    val note: String?,
    @ColumnInfo(name = "logged_at_millis") val loggedAtMillis: Long,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Serializable
@Entity(tableName = "daily_steps")
data class DailyStepsEntity(
    @PrimaryKey @ColumnInfo(name = "epoch_day") val epochDay: Long,
    val steps: Int,
    val source: String,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Serializable
@Entity(tableName = "weight_entry", indices = [Index(value = ["epoch_day"], unique = true)])
data class WeightEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    @ColumnInfo(name = "measured_at_millis") val measuredAtMillis: Long,
    val note: String?,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Serializable
@Entity(tableName = "waist_entry", indices = [Index(value = ["epoch_day"], unique = true)])
data class WaistEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "waist_cm") val waistCm: Double,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Serializable
@Entity(tableName = "water_entry", indices = [Index("epoch_day")])
data class WaterEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "amount_ml") val amountMl: Int,
    @ColumnInfo(name = "logged_at_millis") val loggedAtMillis: Long,
)

@Serializable
@Entity(tableName = "ai_message", indices = [Index("conversation_id"), Index("created_at_millis")])
data class AiMessageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    val role: String,
    val text: String,
    @ColumnInfo(name = "structured_json") val structuredJson: String?,
    @ColumnInfo(name = "applied_at_millis") val appliedAtMillis: Long? = null,
    @ColumnInfo(name = "applied_entry_ids_json") val appliedEntryIdsJson: String? = null,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
)

@Entity(
    tableName = "ai_insight_feedback",
    primaryKeys = ["message_id", "slot"],
)
data class AiInsightFeedbackEntity(
    @ColumnInfo(name = "message_id") val messageId: String,
    val slot: String,
    @ColumnInfo(name = "draft_prepared_at_millis") val draftPreparedAtMillis: Long? = null,
    val rating: String? = null,
    @ColumnInfo(name = "rated_at_millis") val ratedAtMillis: Long? = null,
)

@Entity(tableName = "ai_food_avoidance")
data class AiFoodAvoidanceEntity(
    @ColumnInfo(name = "food_id") @PrimaryKey val foodId: String,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    @ColumnInfo(name = "source_message_id") val sourceMessageId: String?,
)

@Serializable
@Entity(
    tableName = "recipe_component",
    indices = [Index("dish_food_id"), Index("ingredient_food_id")],
)
data class RecipeComponentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "dish_food_id") val dishFoodId: String,
    @ColumnInfo(name = "ingredient_food_id") val ingredientFoodId: String?,
    @ColumnInfo(name = "name_snapshot") val nameSnapshot: String,
    val grams: Double,
    val source: String,
    @ColumnInfo(name = "source_version") val sourceVersion: String?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Entity(
    tableName = "diagnostic_log",
    indices = [Index("created_at_millis")],
)
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
    val level: String,
    val area: String,
    val code: String,
    val stage: String,
    val detail: String?,
    @ColumnInfo(name = "error_type") val errorType: String?,
    @ColumnInfo(name = "app_version") val appVersion: String,
)

data class FoodWithPortions(
    @Embedded val food: FoodItemEntity,
    @Relation(parentColumn = "id", entityColumn = "food_id")
    val portions: List<FoodPortionEntity>,
)

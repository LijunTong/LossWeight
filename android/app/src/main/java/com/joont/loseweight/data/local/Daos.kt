package com.joont.loseweight.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.joont.loseweight.domain.model.FoodUsageSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observe(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun get(): UserProfileEntity?

    @Upsert
    suspend fun save(profile: UserProfileEntity)
}

@Dao
interface ScreeningDao {
    @Query("SELECT * FROM screening_state WHERE id = 1")
    fun observe(): Flow<ScreeningStateEntity?>

    @Query("SELECT * FROM screening_state WHERE id = 1")
    suspend fun get(): ScreeningStateEntity?

    @Upsert
    suspend fun save(state: ScreeningStateEntity)
}

@Dao
interface ConsentDao {
    @Query("SELECT * FROM consent_state WHERE id = 1")
    fun observe(): Flow<ConsentStateEntity?>

    @Query("SELECT * FROM consent_state WHERE id = 1")
    suspend fun get(): ConsentStateEntity?

    @Upsert
    suspend fun save(state: ConsentStateEntity)
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plan WHERE status = 'ACTIVE' LIMIT 1")
    fun observeActive(): Flow<PlanEntity?>

    @Query("SELECT * FROM plan WHERE status = 'ACTIVE' LIMIT 1")
    suspend fun getActive(): PlanEntity?

    @Query("SELECT * FROM plan WHERE id = :id")
    suspend fun getById(id: String): PlanEntity?

    @Query(
        "SELECT * FROM plan WHERE status != 'SUPERSEDED' AND effective_from_epoch_day <= :epochDay " +
            "ORDER BY effective_from_epoch_day DESC, updated_at_millis DESC LIMIT 1",
    )
    suspend fun planForDay(epochDay: Long): PlanEntity?

    @Query("SELECT * FROM plan ORDER BY created_at_millis ASC")
    fun observeAll(): Flow<List<PlanEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(plan: PlanEntity)

    @Query(
        "UPDATE plan SET status = :status, updated_at_millis = :updatedAtMillis " +
            "WHERE id = :id AND status = :expectedStatus",
    )
    suspend fun updateStatusIfCurrent(id: String, expectedStatus: String, status: String, updatedAtMillis: Long): Int
}

@Dao
interface PlanAdjustmentDao {
    @Query("SELECT * FROM plan_adjustment ORDER BY evaluated_on_epoch_day DESC, created_at_millis DESC")
    fun observeAll(): Flow<List<PlanAdjustmentEntity>>

    @Query("SELECT * FROM plan_adjustment WHERE status = 'ACCEPTED' ORDER BY decided_at_millis DESC LIMIT 1")
    suspend fun lastAccepted(): PlanAdjustmentEntity?

    @Query("SELECT * FROM plan_adjustment WHERE status = 'PROPOSED' ORDER BY created_at_millis DESC LIMIT 1")
    suspend fun pendingProposal(): PlanAdjustmentEntity?

    @Query("SELECT * FROM plan_adjustment WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PlanAdjustmentEntity?

    @Query("SELECT * FROM plan_adjustment WHERE from_plan_id = :planId AND status = 'PROPOSED' ORDER BY created_at_millis DESC LIMIT 1")
    suspend fun pendingForPlan(planId: String): PlanAdjustmentEntity?

    @Query("SELECT * FROM plan_adjustment WHERE from_plan_id = :planId AND evaluated_on_epoch_day = :epochDay ORDER BY created_at_millis DESC LIMIT 1")
    suspend fun reviewForPlanOnDay(planId: String, epochDay: Long): PlanAdjustmentEntity?

    @Query("SELECT * FROM plan_adjustment ORDER BY evaluated_on_epoch_day DESC, created_at_millis DESC")
    suspend fun all(): List<PlanAdjustmentEntity>

    @Upsert
    suspend fun save(adjustment: PlanAdjustmentEntity)

    @Query(
        "UPDATE plan_adjustment SET status = :status, to_plan_id = :toPlanId, user_note = :note, " +
            "decided_at_millis = :decidedAtMillis WHERE id = :id AND status = :expectedStatus",
    )
    suspend fun decideIfCurrent(
        id: String,
        expectedStatus: String,
        status: String,
        toPlanId: String?,
        note: String?,
        decidedAtMillis: Long,
    ): Int
}

@Dao
interface FoodDao {
    @Transaction
    @Query("SELECT * FROM food_item WHERE is_archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeAvailable(): Flow<List<FoodWithPortions>>

    @Transaction
    @Query("SELECT * FROM food_item WHERE is_archived = 0 ORDER BY name COLLATE NOCASE")
    suspend fun getAvailable(): List<FoodWithPortions>

    @Query("SELECT * FROM food_item")
    suspend fun getAllItems(): List<FoodItemEntity>

    @Query("SELECT * FROM food_item WHERE is_archived = 0")
    suspend fun getAllAvailableItems(): List<FoodItemEntity>

    @Query("SELECT * FROM food_item WHERE id = :id")
    suspend fun getItem(id: String): FoodItemEntity?

    @Query("SELECT * FROM food_item WHERE is_archived = 0 AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findAvailableByName(name: String): FoodItemEntity?

    @Query("SELECT * FROM food_portion WHERE food_id = :foodId ORDER BY sort_order, id")
    suspend fun portionsFor(foodId: String): List<FoodPortionEntity>

    @Upsert
    suspend fun upsertItems(items: List<FoodItemEntity>)

    @Upsert
    suspend fun upsertPortions(portions: List<FoodPortionEntity>)

    @Query("DELETE FROM food_item WHERE id IN (:foodIds)")
    suspend fun deleteItems(foodIds: List<String>)

    @Query("DELETE FROM food_portion WHERE food_id IN (:foodIds)")
    suspend fun deletePortions(foodIds: List<String>)

    @Query("SELECT * FROM favorite_food ORDER BY created_at_millis DESC")
    fun observeFavorites(): Flow<List<FavoriteFoodEntity>>

    @Query("SELECT food_id FROM favorite_food")
    suspend fun favoriteIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteFoodEntity)

    @Query("DELETE FROM favorite_food WHERE food_id = :foodId")
    suspend fun removeFavorite(foodId: String)

}

@Dao
interface FoodEntryDao {
    @Query("SELECT * FROM food_entry ORDER BY logged_at_millis ASC")
    fun observeAll(): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entry WHERE logged_epoch_day BETWEEN :startDay AND :endDay ORDER BY logged_at_millis ASC")
    fun observeRange(startDay: Long, endDay: Long): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entry WHERE logged_epoch_day = :day ORDER BY logged_at_millis ASC")
    suspend fun getForDay(day: Long): List<FoodEntryEntity>

    @Query("SELECT COUNT(*) FROM food_entry")
    suspend fun count(): Int

    @Query(
        "SELECT food_id AS foodId, COUNT(*) AS usageCount, MAX(logged_at_millis) AS lastUsedMillis " +
            "FROM food_entry WHERE food_id IS NOT NULL GROUP BY food_id",
    )
    fun observeUsageSummary(): Flow<List<FoodUsageSummary>>

    @Upsert
    suspend fun upsert(entry: FoodEntryEntity)

    @Upsert
    suspend fun upsertAll(entries: List<FoodEntryEntity>)

    @Query("SELECT * FROM food_entry WHERE id = :id")
    suspend fun getById(id: String): FoodEntryEntity?

    @Query("UPDATE food_entry SET meal_type = :mealType, grams = :grams, kcal = :kcal, protein_g = :proteinG, fat_g = :fatG, carbs_g = :carbsG, portion_label = :portionLabel, updated_at_millis = :updatedAtMillis WHERE id = :id")
    suspend fun updateServing(
        id: String,
        mealType: String,
        grams: Double,
        kcal: Int,
        proteinG: Double,
        fatG: Double,
        carbsG: Double,
        portionLabel: String?,
        updatedAtMillis: Long,
    ): Int

    @Query("UPDATE food_entry SET logged_epoch_day = :loggedEpochDay, logged_at_millis = :loggedAtMillis, meal_type = :mealType, grams = :grams, kcal = :kcal, protein_g = :proteinG, fat_g = :fatG, carbs_g = :carbsG, portion_label = :portionLabel, updated_at_millis = :updatedAtMillis WHERE id = :id")
    suspend fun updateEntry(
        id: String,
        loggedEpochDay: Long,
        loggedAtMillis: Long,
        mealType: String,
        grams: Double,
        kcal: Int,
        proteinG: Double,
        fatG: Double,
        carbsG: Double,
        portionLabel: String?,
        updatedAtMillis: Long,
    ): Int

    @Query("UPDATE food_entry SET food_id = :foodId WHERE id = :id AND food_id IS NULL")
    suspend fun linkFood(id: String, foodId: String): Int

    @Query("DELETE FROM food_entry WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM food_entry WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("SELECT * FROM food_entry WHERE logged_epoch_day BETWEEN :startDay AND :endDay ORDER BY logged_epoch_day, logged_at_millis")
    suspend fun getRange(startDay: Long, endDay: Long): List<FoodEntryEntity>
}

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercise_entry ORDER BY logged_at_millis ASC")
    fun observeAllEntries(): Flow<List<ExerciseEntryEntity>>

    @Query("SELECT * FROM exercise_catalog ORDER BY category, name")
    fun observeCatalog(): Flow<List<ExerciseCatalogEntity>>

    @Query("SELECT * FROM exercise_catalog WHERE id = :id")
    suspend fun getType(id: String): ExerciseCatalogEntity?

    @Query("SELECT * FROM exercise_catalog WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findTypeByName(name: String): ExerciseCatalogEntity?

    @Upsert
    suspend fun upsertCatalog(items: List<ExerciseCatalogEntity>)

    @Query("SELECT * FROM exercise_entry WHERE logged_epoch_day BETWEEN :startDay AND :endDay ORDER BY logged_at_millis ASC")
    fun observeRange(startDay: Long, endDay: Long): Flow<List<ExerciseEntryEntity>>

    @Query("SELECT * FROM exercise_entry WHERE logged_epoch_day BETWEEN :startDay AND :endDay ORDER BY logged_epoch_day, logged_at_millis")
    suspend fun getRange(startDay: Long, endDay: Long): List<ExerciseEntryEntity>

    @Upsert
    suspend fun upsert(entry: ExerciseEntryEntity)

    @Upsert
    suspend fun upsertAll(entries: List<ExerciseEntryEntity>)

    @Query("SELECT * FROM exercise_entry WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExerciseEntryEntity?

    @Query("DELETE FROM exercise_entry WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM exercise_entry WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weight_entry ORDER BY epoch_day ASC, measured_at_millis ASC")
    fun observeAll(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entry ORDER BY epoch_day ASC, measured_at_millis ASC")
    suspend fun getAll(): List<WeightEntryEntity>

    @Query("SELECT * FROM weight_entry WHERE epoch_day = :day LIMIT 1")
    suspend fun getByDay(day: Long): WeightEntryEntity?

    @Query("SELECT * FROM weight_entry WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WeightEntryEntity?

    @Query("SELECT * FROM weight_entry ORDER BY epoch_day DESC, measured_at_millis DESC LIMIT 1")
    suspend fun getLatest(): WeightEntryEntity?

    @Upsert
    suspend fun upsert(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entry WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM weight_entry WHERE epoch_day BETWEEN :startDay AND :endDay ORDER BY epoch_day")
    suspend fun getRange(startDay: Long, endDay: Long): List<WeightEntryEntity>
}

@Dao
interface BodyMetricDao {
    @Query("SELECT * FROM waist_entry ORDER BY epoch_day ASC")
    fun observeWaist(): Flow<List<WaistEntryEntity>>

    @Query("SELECT * FROM waist_entry WHERE epoch_day = :day LIMIT 1")
    suspend fun getWaistByDay(day: Long): WaistEntryEntity?

    @Query("SELECT * FROM waist_entry WHERE id = :id LIMIT 1")
    suspend fun getWaistById(id: String): WaistEntryEntity?

    @Query("DELETE FROM waist_entry WHERE id = :id")
    suspend fun deleteWaistById(id: String)

    @Query("SELECT * FROM water_entry ORDER BY logged_at_millis")
    fun observeAllWater(): Flow<List<WaterEntryEntity>>

    @Upsert
    suspend fun upsertWaist(entry: WaistEntryEntity)

    @Query("SELECT * FROM water_entry WHERE epoch_day BETWEEN :startDay AND :endDay ORDER BY logged_at_millis ASC")
    fun observeWater(startDay: Long, endDay: Long): Flow<List<WaterEntryEntity>>

    @Query("SELECT * FROM water_entry WHERE epoch_day BETWEEN :startDay AND :endDay ORDER BY logged_at_millis ASC")
    suspend fun getWaterRange(startDay: Long, endDay: Long): List<WaterEntryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWater(entry: WaterEntryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWaterAll(entries: List<WaterEntryEntity>)

    @Delete
    suspend fun deleteWater(entry: WaterEntryEntity)

    @Query("DELETE FROM water_entry WHERE id IN (:ids)")
    suspend fun deleteWaterByIds(ids: List<String>)

    @Query("SELECT * FROM water_entry ORDER BY logged_at_millis")
    suspend fun getAllWater(): List<WaterEntryEntity>

    @Query("SELECT * FROM water_entry WHERE id = :id LIMIT 1")
    suspend fun getWaterById(id: String): WaterEntryEntity?

    @Query("UPDATE water_entry SET epoch_day = :epochDay, amount_ml = :amountMl, logged_at_millis = :loggedAtMillis WHERE id = :id")
    suspend fun updateWater(id: String, epochDay: Long, amountMl: Int, loggedAtMillis: Long): Int

    @Query("SELECT * FROM daily_steps WHERE epoch_day BETWEEN :startDay AND :endDay ORDER BY epoch_day")
    fun observeSteps(startDay: Long, endDay: Long): Flow<List<DailyStepsEntity>>

    @Upsert
    suspend fun upsertSteps(steps: DailyStepsEntity)

    @Query("SELECT * FROM daily_steps WHERE epoch_day = :epochDay LIMIT 1")
    suspend fun getStepsByDay(epochDay: Long): DailyStepsEntity?

    @Query("DELETE FROM daily_steps WHERE epoch_day = :epochDay")
    suspend fun deleteStepsByDay(epochDay: Long)

    @Query("SELECT * FROM daily_steps ORDER BY epoch_day")
    suspend fun getAllSteps(): List<DailyStepsEntity>
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Upsert
    suspend fun put(entry: MetaEntity)

    @Query("SELECT * FROM meta")
    suspend fun getAll(): List<MetaEntity>
}

@Dao
interface AiMessageDao {
    @Query(
        "SELECT * FROM (" +
            "SELECT * FROM ai_message WHERE conversation_id = :conversationId " +
            "ORDER BY created_at_millis DESC, id DESC LIMIT :limit" +
            ") ORDER BY created_at_millis ASC, id ASC",
    )
    fun observeRecentConversation(conversationId: String, limit: Int): Flow<List<AiMessageEntity>>

    @Query("SELECT * FROM ai_message WHERE conversation_id = :conversationId ORDER BY created_at_millis ASC, id ASC")
    suspend fun getConversation(conversationId: String): List<AiMessageEntity>

    @Query(
        "SELECT * FROM ai_message WHERE conversation_id = :conversationId AND " +
            "(created_at_millis < :beforeMillis OR (created_at_millis = :beforeMillis AND id < :beforeId)) " +
            "ORDER BY created_at_millis DESC, id DESC LIMIT :limit",
    )
    suspend fun getConversationBefore(
        conversationId: String,
        beforeMillis: Long,
        beforeId: String,
        limit: Int,
    ): List<AiMessageEntity>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM ai_message WHERE conversation_id = :conversationId AND " +
            "(created_at_millis < :beforeMillis OR (created_at_millis = :beforeMillis AND id < :beforeId)))",
    )
    suspend fun hasConversationBefore(conversationId: String, beforeMillis: Long, beforeId: String): Boolean

    @Upsert suspend fun upsert(message: AiMessageEntity)

    @Query("SELECT * FROM ai_message WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiMessageEntity?

    @Query("DELETE FROM ai_message WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query(
        "UPDATE ai_message SET applied_at_millis = :appliedAtMillis, applied_entry_ids_json = :entryIdsJson " +
            "WHERE id = :id AND applied_at_millis IS NULL",
    )
    suspend fun markApplied(id: String, appliedAtMillis: Long, entryIdsJson: String): Int

    @Query("DELETE FROM ai_message")
    suspend fun clearAll()

    @Query("DELETE FROM ai_message WHERE conversation_id = :conversationId")
    suspend fun clearConversation(conversationId: String)
}

@Dao
interface AiInsightFeedbackDao {
    @Query("SELECT * FROM ai_insight_feedback")
    fun observeAll(): Flow<List<AiInsightFeedbackEntity>>

    @Query("SELECT * FROM ai_insight_feedback WHERE message_id = :messageId AND slot = :slot LIMIT 1")
    suspend fun get(messageId: String, slot: String): AiInsightFeedbackEntity?

    @Upsert
    suspend fun upsert(entity: AiInsightFeedbackEntity)

    @Query("DELETE FROM ai_insight_feedback WHERE message_id = :messageId")
    suspend fun deleteForMessage(messageId: String)

    @Query("DELETE FROM ai_insight_feedback")
    suspend fun clearAll()
}

@Dao
interface AiFoodAvoidanceDao {
    @Query("SELECT food_id FROM ai_food_avoidance")
    suspend fun getAllFoodIds(): List<String>

    @Upsert
    suspend fun upsert(entity: AiFoodAvoidanceEntity)

    @Query("DELETE FROM ai_food_avoidance")
    suspend fun clearAll()
}

@Dao
interface RecipeComponentDao {
    @Query("SELECT * FROM recipe_component WHERE dish_food_id = :dishFoodId ORDER BY sort_order ASC, id ASC")
    suspend fun getForDish(dishFoodId: String): List<RecipeComponentEntity>

    @Query("SELECT * FROM recipe_component WHERE dish_food_id = :dishFoodId ORDER BY sort_order ASC, id ASC")
    fun observeForDish(dishFoodId: String): Flow<List<RecipeComponentEntity>>

    @Upsert suspend fun upsertAll(items: List<RecipeComponentEntity>)

    @Query("DELETE FROM recipe_component WHERE dish_food_id = :dishFoodId")
    suspend fun clearForDish(dishFoodId: String)

    @Query("SELECT * FROM recipe_component ORDER BY dish_food_id, sort_order, id")
    suspend fun getAll(): List<RecipeComponentEntity>

    @Query("DELETE FROM recipe_component")
    suspend fun clearAll()
}

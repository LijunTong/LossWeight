package com.joont.loseweight.data.local

import androidx.room.Dao
import androidx.room.Query

/** 仅供完整备份读取用户数据与覆盖恢复清空用户表；内置食物与运动目录是应用资源，不由备份覆盖。 */
@Dao
interface BackupDao {
    @Query("SELECT * FROM plan ORDER BY created_at_millis, id") suspend fun allPlans(): List<PlanEntity>
    @Query("SELECT * FROM plan_adjustment ORDER BY created_at_millis, id") suspend fun allAdjustments(): List<PlanAdjustmentEntity>
    @Query("SELECT * FROM food_item WHERE is_builtin = 0 ORDER BY id") suspend fun customFoods(): List<FoodItemEntity>
    @Query("SELECT p.* FROM food_portion p INNER JOIN food_item f ON f.id = p.food_id WHERE f.is_builtin = 0 ORDER BY p.food_id, p.sort_order, p.id") suspend fun customPortions(): List<FoodPortionEntity>
    @Query("SELECT * FROM recipe_component ORDER BY dish_food_id, sort_order, id") suspend fun allRecipeComponents(): List<RecipeComponentEntity>
    @Query("SELECT * FROM favorite_food ORDER BY created_at_millis, food_id") suspend fun allFavorites(): List<FavoriteFoodEntity>
    @Query("SELECT * FROM food_entry ORDER BY logged_at_millis, id") suspend fun allFoodEntries(): List<FoodEntryEntity>
    @Query("SELECT * FROM exercise_entry ORDER BY logged_at_millis, id") suspend fun allExerciseEntries(): List<ExerciseEntryEntity>
    @Query("SELECT * FROM waist_entry ORDER BY epoch_day, id") suspend fun allWaistEntries(): List<WaistEntryEntity>

    @Query("DELETE FROM favorite_food") suspend fun clearFavorites()
    @Query("DELETE FROM food_entry") suspend fun clearFoodEntries()
    @Query("DELETE FROM food_portion WHERE food_id IN (SELECT id FROM food_item WHERE is_builtin = 0)") suspend fun clearCustomPortions()
    @Query("DELETE FROM recipe_component") suspend fun clearRecipeComponents()
    @Query("DELETE FROM food_item WHERE is_builtin = 0") suspend fun clearCustomFoods()
    @Query("DELETE FROM exercise_entry") suspend fun clearExerciseEntries()
    @Query("DELETE FROM daily_steps") suspend fun clearSteps()
    @Query("DELETE FROM weight_entry") suspend fun clearWeight()
    @Query("DELETE FROM waist_entry") suspend fun clearWaist()
    @Query("DELETE FROM water_entry") suspend fun clearWater()
    @Query("DELETE FROM plan_adjustment") suspend fun clearPlanAdjustments()
    @Query("DELETE FROM plan") suspend fun clearPlans()
    @Query("DELETE FROM screening_state") suspend fun clearScreening()
    @Query("DELETE FROM consent_state") suspend fun clearConsent()
    @Query("DELETE FROM user_profile") suspend fun clearProfile()
}

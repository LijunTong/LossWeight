package com.joont.loseweight.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiProviderPreset
import com.joont.loseweight.domain.ai.AiUserPreferences
import com.joont.loseweight.data.diagnostics.DiagnosticLogPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

@Serializable
data class SavedMealItem(
    val foodId: String,
    val name: String,
    val grams: Double,
    val portionLabel: String? = null,
)

@Serializable
data class SavedMealCombo(
    val id: String,
    val name: String,
    val items: List<SavedMealItem> = emptyList(),
)

private val mealComboJson = Json { ignoreUnknownKeys = true }
private const val MAX_MEAL_COMBOS = 30
internal const val MAX_MEAL_COMBO_ITEMS = 30

internal fun sanitizeMealCombos(values: List<SavedMealCombo>): List<SavedMealCombo> =
    values.take(MAX_MEAL_COMBOS).mapNotNull { combo ->
        val name = combo.name.trim().take(30)
        val items = combo.items.take(MAX_MEAL_COMBO_ITEMS).mapNotNull { item ->
            if (item.foodId.isBlank() || item.grams !in 1.0..2000.0 || item.grams.isNaN()) null
            else item.copy(name = item.name.trim().take(60), portionLabel = item.portionLabel?.trim()?.take(20)?.takeIf(String::isNotBlank))
        }
        if (combo.id.isBlank() || name.isBlank() || items.isEmpty()) null
        else SavedMealCombo(combo.id.take(64), name, items)
    }

internal fun encodeMealCombos(values: List<SavedMealCombo>): String =
    mealComboJson.encodeToString(sanitizeMealCombos(values))

internal fun decodeMealCombos(raw: String?): List<SavedMealCombo> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { sanitizeMealCombos(mealComboJson.decodeFromString<List<SavedMealCombo>>(raw)) }
        .getOrDefault(emptyList())
}

@Serializable
data class AppPreferences(
    val displayName: String = "",
    val breakfastEnabled: Boolean = false,
    val breakfastMinutes: Int = 8 * 60,
    val lunchEnabled: Boolean = false,
    val lunchMinutes: Int = 12 * 60 + 15,
    val dinnerEnabled: Boolean = false,
    val dinnerMinutes: Int = 18 * 60 + 30,
    val weightEnabled: Boolean = false,
    val weightMinutes: Int = 9 * 60,
    val waistEnabled: Boolean = false,
    val waistMinutes: Int = 9 * 60,
    val waterEnabled: Boolean = false,
    val waterMinutes: Int = 10 * 60,
    val weeklyReviewEnabled: Boolean = false,
    val waterGoalMl: Int = 1500,
    val waterServingMl: Int = 250,
    val foodCategory: String = "CN_DISH",
    val stepGoal: Int = 6000,
    val exerciseGoalMinutes: Int = 30,
    val themeMode: String = ThemeMode.SYSTEM,
    val themePalette: String = ThemePalette.AMBER,
    val backupReminderDismissed: Boolean = false,
    val mealCombos: List<SavedMealCombo> = emptyList(),
    val aiProvider: String = AiProviderPreset.CUSTOM.id,
    val aiBaseUrl: String = "",
    val aiModel: String = "",
    val aiModelCatalogJson: String = "",
    val aiContextScope: String = AiContextScope.DETAILED.name,
    val aiFoodCandidatesEnabled: Boolean = false,
    val aiPreferencesEnabled: Boolean = true,
    val aiPreferencesJson: String = "",
    val aiConsentFingerprint: String = "",
    val aiConversationId: String = "default",
    @Transient
    val diagnosticLogRetentionDays: Int = DiagnosticLogPolicy.defaultRetentionDays,
) {
    fun isReminderEnabled(kind: String): Boolean = when (kind) {
        "BREAKFAST" -> breakfastEnabled
        "LUNCH" -> lunchEnabled
        "DINNER" -> dinnerEnabled
        "WEIGHT" -> weightEnabled
        "WAIST" -> waistEnabled
        "WATER" -> waterEnabled
        "WEEKLY" -> weeklyReviewEnabled
        else -> false
    }

    fun reminderMinutes(kind: String): Int = when (kind) {
        "BREAKFAST" -> breakfastMinutes
        "LUNCH" -> lunchMinutes
        "DINNER" -> dinnerMinutes
        "WEIGHT" -> weightMinutes
        "WAIST" -> waistMinutes
        "WATER" -> waterMinutes
        "WEEKLY" -> 10 * 60
        else -> 0
    }

    fun enabledReminderCount(): Int = listOf(breakfastEnabled, lunchEnabled, dinnerEnabled, weightEnabled, waistEnabled, waterEnabled, weeklyReviewEnabled).count { it }
}

/** 备份与明细导出不包含 API Key，也不携带设备相关的 AI 配置。 */
fun AppPreferences.withoutAiConfiguration(): AppPreferences = copy(
    aiProvider = AppPreferences().aiProvider,
    aiBaseUrl = "",
    aiModel = "",
    aiModelCatalogJson = "",
    aiContextScope = AppPreferences().aiContextScope,
    aiFoodCandidatesEnabled = false,
    aiPreferencesEnabled = AppPreferences().aiPreferencesEnabled,
    aiPreferencesJson = "",
    aiConsentFingerprint = "",
    aiConversationId = AppPreferences().aiConversationId,
)

/** 外观模式：跟随系统 / 浅色 / 深色。存成字符串，备份恢复时未知值回退到跟随系统。 */
object ThemeMode {
    const val SYSTEM = "SYSTEM"
    const val LIGHT = "LIGHT"
    const val DARK = "DARK"
    val all = listOf(SYSTEM, LIGHT, DARK)
    fun label(value: String): String = when (value) {
        LIGHT -> "浅色"
        DARK -> "深色"
        else -> "跟随系统"
    }
    fun sanitize(value: String?): String = value?.takeIf { it in all } ?: SYSTEM
}

/** 配色主题：琥珀（默认）与七套预设，外加由 `CUSTOM_XXXXXX` 保存的自定义主色。 */
object ThemePalette {
    const val AMBER = "AMBER"
    const val CLAY = "CLAY"
    const val TEAL = "TEAL"
    const val SAGE = "SAGE"
    const val OCEAN = "OCEAN"
    const val GRAPE = "GRAPE"
    const val BERRY = "BERRY"
    const val PINE = "PINE"
    const val CUSTOM_PREFIX = "CUSTOM_"
    const val DEFAULT_CUSTOM_ARGB = 0x5C6BC0
    val presets = listOf(AMBER, CLAY, TEAL, SAGE, OCEAN, GRAPE, BERRY, PINE)
    val all = presets
    val defaultCustom: String = encodeCustom(DEFAULT_CUSTOM_ARGB)
    fun encodeCustom(argb: Int): String = CUSTOM_PREFIX + (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
    fun hex(argb: Int): String = (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
    fun customArgb(value: String?): Int? {
        if (value == null || !value.startsWith(CUSTOM_PREFIX)) return null
        val hex = value.removePrefix(CUSTOM_PREFIX)
        if (hex.length != 6 || hex.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
        return hex.toInt(16)
    }
    fun isCustom(value: String): Boolean = customArgb(value) != null
    fun label(value: String): String = when (value) {
        CLAY -> "陶土"
        TEAL -> "青绿"
        SAGE -> "鼠尾草"
        OCEAN -> "海盐蓝"
        GRAPE -> "葡萄紫"
        BERRY -> "莓果粉"
        PINE -> "松针绿"
        else -> if (isCustom(value)) "自定义" else "琥珀"
    }
    fun sanitize(value: String?): String {
        if (value != null && value in presets) return value
        val custom = customArgb(value)
        return if (custom != null) encodeCustom(custom) else AMBER
    }
}

/** 设置只存偏好，不存健康记录；提醒时间以当天 0 点起的分钟数保存。 */
class SettingsStore(private val context: Context) {
    private object Keys {
        val displayName = stringPreferencesKey("display_name")
        val breakfastEnabled = booleanPreferencesKey("breakfast_enabled")
        val breakfastMinutes = intPreferencesKey("breakfast_minutes")
        val lunchEnabled = booleanPreferencesKey("lunch_enabled")
        val lunchMinutes = intPreferencesKey("lunch_minutes")
        val dinnerEnabled = booleanPreferencesKey("dinner_enabled")
        val dinnerMinutes = intPreferencesKey("dinner_minutes")
        val weightEnabled = booleanPreferencesKey("weight_enabled")
        val weightMinutes = intPreferencesKey("weight_minutes")
        val waistEnabled = booleanPreferencesKey("waist_enabled")
        val waistMinutes = intPreferencesKey("waist_minutes")
        val waterEnabled = booleanPreferencesKey("water_enabled")
        val waterMinutes = intPreferencesKey("water_minutes")
        val weeklyReviewEnabled = booleanPreferencesKey("weekly_review_enabled")
        val waterGoalMl = intPreferencesKey("water_goal_ml")
        val waterServingMl = intPreferencesKey("water_serving_ml")
        val foodCategory = stringPreferencesKey("food_category")
        val stepGoal = intPreferencesKey("step_goal")
        val exerciseGoalMinutes = intPreferencesKey("exercise_goal_minutes")
        val themeMode = stringPreferencesKey("theme_mode")
        val themePalette = stringPreferencesKey("theme_palette")
        val backupReminderDismissed = booleanPreferencesKey("backup_reminder_dismissed")
        val mealCombosJson = stringPreferencesKey("meal_combos_json")
        val aiProvider = stringPreferencesKey("ai_provider")
        val aiBaseUrl = stringPreferencesKey("ai_base_url")
        val aiModel = stringPreferencesKey("ai_model")
        val aiModelCatalogJson = stringPreferencesKey("ai_model_catalog_json")
        val aiContextScope = stringPreferencesKey("ai_context_scope")
        val aiContextScopePreferenceVersion = intPreferencesKey("ai_context_scope_preference_version")
        val aiFoodCandidatesEnabled = booleanPreferencesKey("ai_food_candidates_enabled")
        val aiPreferencesEnabled = booleanPreferencesKey("ai_preferences_enabled")
        val aiPreferencesJson = stringPreferencesKey("ai_preferences_json")
        val aiConsentFingerprint = stringPreferencesKey("ai_consent_fingerprint")
        val aiConversationId = stringPreferencesKey("ai_conversation_id")
        val diagnosticLogRetentionDays = intPreferencesKey("diagnostic_log_retention_days")
        val aiSessionId = stringPreferencesKey("ai_session_id")
    }

    val preferences: Flow<AppPreferences> = context.settingsDataStore.data
        .catch { error -> if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error }
        .map { p ->
            val defaults = AppPreferences()
            val storedPreferences = AiUserPreferences.decode(p[Keys.aiPreferencesJson])
            AppPreferences(
                displayName = p[Keys.displayName] ?: defaults.displayName,
                breakfastEnabled = p[Keys.breakfastEnabled] ?: defaults.breakfastEnabled,
                breakfastMinutes = p[Keys.breakfastMinutes] ?: defaults.breakfastMinutes,
                lunchEnabled = p[Keys.lunchEnabled] ?: defaults.lunchEnabled,
                lunchMinutes = p[Keys.lunchMinutes] ?: defaults.lunchMinutes,
                dinnerEnabled = p[Keys.dinnerEnabled] ?: defaults.dinnerEnabled,
                dinnerMinutes = p[Keys.dinnerMinutes] ?: defaults.dinnerMinutes,
                weightEnabled = p[Keys.weightEnabled] ?: defaults.weightEnabled,
                weightMinutes = p[Keys.weightMinutes] ?: defaults.weightMinutes,
                waistEnabled = p[Keys.waistEnabled] ?: defaults.waistEnabled,
                waistMinutes = p[Keys.waistMinutes] ?: defaults.waistMinutes,
                waterEnabled = p[Keys.waterEnabled] ?: defaults.waterEnabled,
                waterMinutes = p[Keys.waterMinutes] ?: defaults.waterMinutes,
                weeklyReviewEnabled = p[Keys.weeklyReviewEnabled] ?: defaults.weeklyReviewEnabled,
                waterGoalMl = (p[Keys.waterGoalMl] ?: defaults.waterGoalMl).coerceIn(500, 5000),
                waterServingMl = (p[Keys.waterServingMl] ?: defaults.waterServingMl).coerceIn(50, 1000),
                foodCategory = p[Keys.foodCategory].takeIf { it in setOf("CN_DISH", "WEST_DISH", "DISH", "OTHER", "") } ?: defaults.foodCategory,
                stepGoal = (p[Keys.stepGoal] ?: defaults.stepGoal).coerceIn(1000, 50000),
                exerciseGoalMinutes = (p[Keys.exerciseGoalMinutes] ?: defaults.exerciseGoalMinutes).coerceIn(5, 300),
                themeMode = ThemeMode.sanitize(p[Keys.themeMode]),
                themePalette = ThemePalette.sanitize(p[Keys.themePalette]),
                backupReminderDismissed = p[Keys.backupReminderDismissed] ?: defaults.backupReminderDismissed,
                mealCombos = decodeMealCombos(p[Keys.mealCombosJson]),
                aiProvider = AiProviderPreset.fromId(p[Keys.aiProvider])?.id ?: AiProviderPreset.CUSTOM.id,
                aiBaseUrl = p[Keys.aiBaseUrl].orEmpty().take(500),
                aiModel = p[Keys.aiModel].orEmpty().take(200),
                aiModelCatalogJson = p[Keys.aiModelCatalogJson].orEmpty().take(100_000),
                aiContextScope = resolveAiContextScope(
                    value = p[Keys.aiContextScope],
                    savedVersion = p[Keys.aiContextScopePreferenceVersion] ?: 0,
                ),
                aiFoodCandidatesEnabled = p[Keys.aiFoodCandidatesEnabled] ?: defaults.aiFoodCandidatesEnabled,
                aiPreferencesEnabled = p[Keys.aiPreferencesEnabled] ?: defaults.aiPreferencesEnabled,
                aiPreferencesJson = AiUserPreferences.encode(storedPreferences),
                aiConsentFingerprint = p[Keys.aiConsentFingerprint].orEmpty().take(200),
                aiConversationId = p[Keys.aiConversationId]?.takeIf(String::isNotBlank) ?: "default",
                diagnosticLogRetentionDays = DiagnosticLogPolicy.sanitizeRetentionDays(p[Keys.diagnosticLogRetentionDays]),
            )
    }

    suspend fun current(): AppPreferences = preferences.first()
    suspend fun aiSessionId(): String {
        var sessionId = ""
        edit { prefs ->
            sessionId = prefs[Keys.aiSessionId]?.takeIf { it.startsWith("ses_") }
                ?: "ses_${UUID.randomUUID()}"
            prefs[Keys.aiSessionId] = sessionId
        }
        return sessionId
    }
    suspend fun saveDisplayName(value: String) = edit { it[Keys.displayName] = value.trim().take(20) }
    suspend fun saveReminder(kind: String, enabled: Boolean, minutes: Int) = edit {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        when (kind) {
            "BREAKFAST" -> { it[Keys.breakfastEnabled] = enabled; it[Keys.breakfastMinutes] = clamped }
            "LUNCH" -> { it[Keys.lunchEnabled] = enabled; it[Keys.lunchMinutes] = clamped }
            "DINNER" -> { it[Keys.dinnerEnabled] = enabled; it[Keys.dinnerMinutes] = clamped }
            "WEIGHT" -> { it[Keys.weightEnabled] = enabled; it[Keys.weightMinutes] = clamped }
            "WAIST" -> { it[Keys.waistEnabled] = enabled; it[Keys.waistMinutes] = clamped }
            "WATER" -> { it[Keys.waterEnabled] = enabled; it[Keys.waterMinutes] = clamped }
        }
    }
    /** 首次引导只打开用户选中的项，保留已有时间和未选中的关闭状态。 */
    suspend fun enableReminders(kinds: Set<String>) = edit { prefs ->
        if ("BREAKFAST" in kinds) prefs[Keys.breakfastEnabled] = true
        if ("LUNCH" in kinds) prefs[Keys.lunchEnabled] = true
        if ("DINNER" in kinds) prefs[Keys.dinnerEnabled] = true
        if ("WEIGHT" in kinds) prefs[Keys.weightEnabled] = true
        if ("WAIST" in kinds) prefs[Keys.waistEnabled] = true
        if ("WATER" in kinds) prefs[Keys.waterEnabled] = true
        if ("WEEKLY" in kinds) prefs[Keys.weeklyReviewEnabled] = true
    }
    suspend fun saveWeeklyReview(enabled: Boolean) = edit { it[Keys.weeklyReviewEnabled] = enabled }
    suspend fun saveGoals(waterMl: Int, steps: Int, exerciseMinutes: Int, waterServingMl: Int) = edit {
        it[Keys.waterGoalMl] = waterMl.coerceIn(500, 5000)
        it[Keys.waterServingMl] = waterServingMl.coerceIn(50, 1000)
        it[Keys.stepGoal] = steps.coerceIn(1000, 50000)
        it[Keys.exerciseGoalMinutes] = exerciseMinutes.coerceIn(5, 300)
    }
    suspend fun saveWaterServing(ml: Int) = edit { it[Keys.waterServingMl] = ml.coerceIn(50, 1000) }
    suspend fun saveFoodCategory(category: String?) = edit {
        it[Keys.foodCategory] = category?.takeIf { value -> value in setOf("CN_DISH", "WEST_DISH", "DISH", "OTHER") } ?: ""
    }
    suspend fun saveThemeMode(value: String) = edit { it[Keys.themeMode] = ThemeMode.sanitize(value) }
    suspend fun saveThemePalette(value: String) = edit { it[Keys.themePalette] = ThemePalette.sanitize(value) }
    suspend fun dismissBackupReminder() = edit { it[Keys.backupReminderDismissed] = true }
    suspend fun saveMealCombos(values: List<SavedMealCombo>) = edit {
        it[Keys.mealCombosJson] = encodeMealCombos(values)
    }
    suspend fun saveAiConfiguration(
        providerId: String,
        baseUrl: String,
        model: String,
        contextScope: String,
        consentFingerprint: String,
    ) = edit {
        val normalizedProvider = AiProviderPreset.fromId(providerId)?.id ?: AiProviderPreset.CUSTOM.id
        val normalizedBaseUrl = baseUrl.trim().trimEnd('/').take(500)
        val previousProvider = it[Keys.aiProvider] ?: AppPreferences().aiProvider
        val previousBaseUrl = it[Keys.aiBaseUrl].orEmpty().trim().trimEnd('/')
        if (previousBaseUrl.isNotBlank() && (previousProvider != normalizedProvider || previousBaseUrl != normalizedBaseUrl)) {
            it[Keys.aiConversationId] = "endpoint-${UUID.randomUUID()}"
        }
        it[Keys.aiProvider] = normalizedProvider
        it[Keys.aiBaseUrl] = normalizedBaseUrl
        it[Keys.aiModel] = model.trim().take(200)
        it[Keys.aiContextScope] = sanitizeAiContextScope(contextScope)
        it[Keys.aiContextScopePreferenceVersion] = AI_CONTEXT_SCOPE_PREFERENCE_VERSION
        it[Keys.aiConsentFingerprint] = consentFingerprint.trim().take(200)
    }
    suspend fun saveAiModelCatalog(value: String) = edit {
        it[Keys.aiModelCatalogJson] = value.take(100_000)
    }
    suspend fun saveAiFoodCandidatesEnabled(enabled: Boolean) = edit {
        it[Keys.aiFoodCandidatesEnabled] = enabled
    }
    suspend fun saveAiContextScope(value: String) = edit {
        it[Keys.aiContextScope] = sanitizeAiContextScope(value)
        it[Keys.aiContextScopePreferenceVersion] = AI_CONTEXT_SCOPE_PREFERENCE_VERSION
    }
    suspend fun saveAiPreferences(value: AiUserPreferences, enabled: Boolean) = edit {
        it[Keys.aiPreferencesEnabled] = enabled
        it[Keys.aiPreferencesJson] = AiUserPreferences.encode(value)
    }
    suspend fun saveDiagnosticLogRetentionDays(days: Int) = edit {
        it[Keys.diagnosticLogRetentionDays] = DiagnosticLogPolicy.sanitizeRetentionDays(days)
    }
    suspend fun replaceAll(value: AppPreferences, preserveAiConfiguration: Boolean = false) = edit {
        val keptProvider = it[Keys.aiProvider]
        val keptBaseUrl = it[Keys.aiBaseUrl]
        val keptModel = it[Keys.aiModel]
        val keptCatalog = it[Keys.aiModelCatalogJson]
        val keptScope = it[Keys.aiContextScope]
        val keptScopeVersion = it[Keys.aiContextScopePreferenceVersion]
        val keptFoodCandidates = it[Keys.aiFoodCandidatesEnabled]
        val keptPreferencesEnabled = it[Keys.aiPreferencesEnabled]
        val keptPreferencesJson = it[Keys.aiPreferencesJson]
        val keptConsent = it[Keys.aiConsentFingerprint]
        val keptConversationId = it[Keys.aiConversationId]
        val keptSession = it[Keys.aiSessionId]
        it.clear()
        it[Keys.displayName] = value.displayName.take(20)
        it[Keys.breakfastEnabled] = value.breakfastEnabled
        it[Keys.breakfastMinutes] = value.breakfastMinutes.coerceIn(0, 1439)
        it[Keys.lunchEnabled] = value.lunchEnabled
        it[Keys.lunchMinutes] = value.lunchMinutes.coerceIn(0, 1439)
        it[Keys.dinnerEnabled] = value.dinnerEnabled
        it[Keys.dinnerMinutes] = value.dinnerMinutes.coerceIn(0, 1439)
        it[Keys.weightEnabled] = value.weightEnabled
        it[Keys.weightMinutes] = value.weightMinutes.coerceIn(0, 1439)
        it[Keys.waistEnabled] = value.waistEnabled
        it[Keys.waistMinutes] = value.waistMinutes.coerceIn(0, 1439)
        it[Keys.waterEnabled] = value.waterEnabled
        it[Keys.waterMinutes] = value.waterMinutes.coerceIn(0, 1439)
        it[Keys.weeklyReviewEnabled] = value.weeklyReviewEnabled
        it[Keys.waterGoalMl] = value.waterGoalMl.coerceIn(500, 5000)
        it[Keys.waterServingMl] = value.waterServingMl.coerceIn(50, 1000)
        it[Keys.foodCategory] = value.foodCategory.takeIf { it in setOf("CN_DISH", "WEST_DISH", "DISH", "OTHER", "") } ?: "CN_DISH"
        it[Keys.stepGoal] = value.stepGoal.coerceIn(1000, 50000)
        it[Keys.exerciseGoalMinutes] = value.exerciseGoalMinutes.coerceIn(5, 300)
        it[Keys.themeMode] = ThemeMode.sanitize(value.themeMode)
        it[Keys.themePalette] = ThemePalette.sanitize(value.themePalette)
        it[Keys.backupReminderDismissed] = value.backupReminderDismissed
        it[Keys.mealCombosJson] = encodeMealCombos(value.mealCombos)
        it[Keys.aiPreferencesEnabled] = value.aiPreferencesEnabled
        it[Keys.aiPreferencesJson] = AiUserPreferences.encode(AiUserPreferences.decode(value.aiPreferencesJson))
        it[Keys.diagnosticLogRetentionDays] = DiagnosticLogPolicy.sanitizeRetentionDays(value.diagnosticLogRetentionDays)
        if (preserveAiConfiguration) {
            keptProvider?.let { saved -> it[Keys.aiProvider] = saved }
            keptBaseUrl?.let { saved -> it[Keys.aiBaseUrl] = saved }
            keptModel?.let { saved -> it[Keys.aiModel] = saved }
            keptCatalog?.let { saved -> it[Keys.aiModelCatalogJson] = saved }
            keptScope?.let { saved -> it[Keys.aiContextScope] = saved }
            keptScopeVersion?.let { saved -> it[Keys.aiContextScopePreferenceVersion] = saved }
            keptFoodCandidates?.let { saved -> it[Keys.aiFoodCandidatesEnabled] = saved }
            it[Keys.aiPreferencesEnabled] = keptPreferencesEnabled ?: true
            it[Keys.aiPreferencesJson] = keptPreferencesJson.orEmpty()
            keptConsent?.let { saved -> it[Keys.aiConsentFingerprint] = saved }
            keptConversationId?.let { saved -> it[Keys.aiConversationId] = saved }
            keptSession?.let { saved -> it[Keys.aiSessionId] = saved }
        } else {
            it[Keys.aiProvider] = AiProviderPreset.fromId(value.aiProvider)?.id ?: AiProviderPreset.CUSTOM.id
            it[Keys.aiBaseUrl] = value.aiBaseUrl.trim().trimEnd('/').take(500)
            it[Keys.aiModel] = value.aiModel.trim().take(200)
            it[Keys.aiModelCatalogJson] = value.aiModelCatalogJson.take(100_000)
            it[Keys.aiContextScope] = sanitizeAiContextScope(value.aiContextScope)
            it[Keys.aiContextScopePreferenceVersion] = AI_CONTEXT_SCOPE_PREFERENCE_VERSION
            it[Keys.aiFoodCandidatesEnabled] = value.aiFoodCandidatesEnabled
            it[Keys.aiConsentFingerprint] = value.aiConsentFingerprint.trim().take(200)
            it[Keys.aiConversationId] = value.aiConversationId.takeIf { id -> id.isNotBlank() } ?: "default"
        }
    }
    private suspend fun edit(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { block(it) }
    }
}

internal fun sanitizeAiContextScope(value: String?): String = when (value) {
    AiContextScope.STANDARD.name -> AiContextScope.STANDARD.name
    AiContextScope.DETAILED.name -> AiContextScope.DETAILED.name
    else -> AiContextScope.DETAILED.name
}

internal const val AI_CONTEXT_SCOPE_PREFERENCE_VERSION = 1

internal fun resolveAiContextScope(value: String?, savedVersion: Int): String =
    if (savedVersion < AI_CONTEXT_SCOPE_PREFERENCE_VERSION && value == AiContextScope.STANDARD.name) {
        AiContextScope.DETAILED.name
    } else {
        sanitizeAiContextScope(value)
    }

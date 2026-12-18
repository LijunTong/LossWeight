package com.joont.loseweight.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.joont.loseweight.domain.rules.StepCounterBaseline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.stepCounterDataStore by preferencesDataStore(name = "step_counter")

/**
 * 计步基线只描述本设备开机以来的累计起点，换设备无意义。
 * 因此独立于 settings 偏好存储，不进入用户备份。
 */
class StepCounterStore(private val context: Context) {
    private object Keys {
        val epochDay = longPreferencesKey("baseline_epoch_day")
        val dayStartTotal = floatPreferencesKey("baseline_day_start_total")
        val lastTotal = floatPreferencesKey("baseline_last_total")
    }

    val baseline: Flow<StepCounterBaseline?> = context.stepCounterDataStore.data.map { prefs ->
        val day = prefs[Keys.epochDay]
        val start = prefs[Keys.dayStartTotal]
        val last = prefs[Keys.lastTotal]
        if (day == null || start == null || last == null) {
            null
        } else {
            StepCounterBaseline(day, start, last)
        }
    }

    suspend fun currentBaseline(): StepCounterBaseline? = baseline.first()

    suspend fun saveBaseline(value: StepCounterBaseline) = context.stepCounterDataStore.edit { prefs ->
        prefs[Keys.epochDay] = value.epochDay
        prefs[Keys.dayStartTotal] = value.dayStartTotal
        prefs[Keys.lastTotal] = value.lastTotal
    }

    suspend fun clear() = context.stepCounterDataStore.edit { it.clear() }
}

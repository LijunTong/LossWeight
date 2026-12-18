package com.joont.loseweight.data

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** TYPE_STEP_COUNTER 是设备开机以来的累计步数；本类只负责读取，折算交给领域层。 */
class StepSensorSource(context: Context) {
    private val appContext = context.applicationContext
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepCounter = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    val isAvailable: Boolean get() = stepCounter != null

    /** Android 13+ 读取计步传感器需 ACTIVITY_RECOGNITION 运行时权限。 */
    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /** 传感器存在且已授权时才可自动计步；否则保留手动输入降级。 */
    fun canAutoCount(): Boolean = isAvailable && hasPermission()

    /** 无传感器或无权读取时不发射任何值，上层据此保留手动输入降级。 */
    fun cumulativeSteps(): Flow<Float> = callbackFlow {
        val manager = sensorManager
        val sensor = stepCounter
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                    trySend(event.values[0])
                }
            }
            override fun onAccuracyChanged(p0: Sensor?, p1: Int) = Unit
        }
        val registered = try {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }
        if (!registered) {
            close()
            return@callbackFlow
        }
        awaitClose { manager.unregisterListener(listener) }
    }
}

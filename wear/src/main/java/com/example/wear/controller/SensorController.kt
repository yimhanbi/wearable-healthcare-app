package com.example.wear.controller

import android.content.Context
import androidx.lifecycle.LiveData
import com.example.wear.controller.helper.PPGProcessor
import com.example.wear.controller.helper.SamsungHealthManager
import com.example.wear.model.SensorData
import com.example.wear.model.SensorModel

class SensorController(private val context: Context) {

    private val model = SensorModel()
    private val ppgProcessor = PPGProcessor()
    private var healthManager: SamsungHealthManager? = null

    private var isTracking = false
    private var isConnected = false

    /** 센서 추적 시작 */
    fun startTracking() {
        if (isTracking) return

        healthManager = SamsungHealthManager(
            context,
            onHeartRateReceived = { model.updateHeartRate(it) },
            onAccelerometerReceived = {_, _, _ -> },
            onTemperatureReceived = { objectTemp, ambientTemp -> model.updateTemperature(objectTemp, ambientTemp) },
            onPPGReceived = { handlePPGData(it) },
            onConnectionFailed = {
                isTracking = false
                isConnected = false
            },
            onConnectionSuccess = {
                isTracking = true
                isConnected = true
            }
        ).also { it.connect() }
    }

    /** PPG 데이터 처리 */
    private fun handlePPGData(ppgValues: List<Double>) {
        if (ppgValues.isEmpty()) return

        val validValues = ppgValues.filter { it > 0 }
        if (validValues.size < ppgValues.size * 0.8) return

        if (ppgValues.size >= 100) {
            val (ppgAvg, heartRate) = ppgProcessor.processAndCalculateHeartRate(ppgValues, 25.0, System.currentTimeMillis())
            if (heartRate in 40..200) model.updateHeartRate(heartRate)
            ppgAvg?.let { model.updatePPGAvg(it) }
        }

        if (ppgValues.size >= 500) {
            val (_, respiratoryRate) = ppgProcessor.processAndCalculateRespirationRate(ppgValues, 25.0, System.currentTimeMillis())
            if (respiratoryRate in 8..40) model.updatePPG(respiratoryRate)
        }
    }

    /** 센서 추적 중단 */
    fun stopTracking() {
        if (!isTracking) return
        healthManager?.disconnect()
        healthManager = null
        isTracking = false
        isConnected = false
    }

    // Public API
    fun getSensorData(): LiveData<SensorData> = model.sensorData
    fun getDataHistory(): List<SensorData> = model.getDataHistory()
    fun getDataCount(): Int = model.getDataCount()
    fun clearDataHistory() = model.clearHistory()
    fun isGreenLedSensorEnabled(): Boolean = isConnected && isTracking
    fun isCurrentlyTracking(): Boolean = isTracking

    /** 리소스 정리 */
    fun onDestroy() {
        stopTracking()
        healthManager = null
    }
}

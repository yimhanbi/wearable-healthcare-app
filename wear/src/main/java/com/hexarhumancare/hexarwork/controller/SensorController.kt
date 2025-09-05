package com.hexarhumancare.hexarwork.controller

import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import com.hexarhumancare.hexarwork.controller.helper.PPGProcessor
import com.hexarhumancare.hexarwork.controller.helper.SamsungHealthManager
import com.hexarhumancare.hexarwork.controller.helper.WearableDataSender
import com.hexarhumancare.hexarwork.model.SensorData
import com.hexarhumancare.hexarwork.model.SensorModel

class SensorController(private val context: Context) {

    private val model = SensorModel()
    private val ppgProcessor = PPGProcessor()
    private val wearableDataSender = WearableDataSender(context)
    private var healthManager: SamsungHealthManager? = null

    private var isTracking = false
    private var isConnected = false

    /** 센서 추적 시작 */
    fun startTracking() {
        if (isTracking) return

        healthManager = SamsungHealthManager(
            context,
            onHeartRateReceived = { hr ->
                model.updateHeartRate(hr)
                sendAggregatedData()
            },
            onAccelerometerReceived = { _, _, _ -> },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                val clampedObjectTemp = objectTemp.coerceIn(15f, 35f)
                val clampedAmbientTemp = ambientTemp.coerceIn(-20f, 60f)
                model.updateTemperature(clampedObjectTemp, clampedAmbientTemp)
                sendAggregatedData()
            },
            onPPGReceived = { ppgValues ->
                handlePPGData(ppgValues)
                sendAggregatedData()
            },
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
        if (validValues.size < ppgValues.size * 0.5) return

        // 심박수 계산
        if (ppgValues.size >= 50) {
            val (ppgAvg, heartRate) = ppgProcessor.processAndCalculateHeartRate(ppgValues)
            if (heartRate in 40..200) model.updateHeartRate(heartRate)
            ppgAvg?.let { model.updatePPGAvg(it) }
        }

        // 호흡수 계산
        if (ppgValues.size >= 250) { // 최소 10초~20초 분량 권장
            val (_, rr) = ppgProcessor.processAndCalculateRespirationRate(ppgValues)
            if (rr in 8..40) model.updatePPG(rr)
        }
    }

    /** HR, RR, 체온 데이터를 한 번에 모바일로 전송 */
    private fun sendAggregatedData() {
        val current = model.getCurrentData()
        val sensorData = SensorData(
            heartRate = current.heartRate,
            objectTemperature = current.objectTemperature,
            ambientTemperature = current.ambientTemperature,
            respiratoryRate = current.respiratoryRate,
            ppgAvg = current.ppgAvg,
            timestamp = System.currentTimeMillis()
        )
        wearableDataSender.sendToMobile(sensorData)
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

package com.example.wear.controller

import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import com.example.wear.controller.helper.PPGProcessor
import com.example.wear.controller.helper.SamsungHealthManager
import com.example.wear.controller.helper.WearableDataSender
import com.example.wear.model.SensorData
import com.example.wear.model.SensorModel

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
            onHeartRateReceived = { 
                Log.d("SensorController", "심박수 수신: $it")
                model.updateHeartRate(it)
                
                // 모바일로 심박수 데이터 전송
                val sensorData = SensorData(
                    heartRate = it,
                    objectTemperature = model.sensorData.value?.objectTemperature ?: -1f,
                    ambientTemperature = model.sensorData.value?.ambientTemperature ?: -1f,
                    respiratoryRate = model.sensorData.value?.respiratoryRate ?: -1,
                    ppgAvg = model.sensorData.value?.ppgAvg ?: -1f,
                    timestamp = System.currentTimeMillis()
                )
                wearableDataSender.sendToMobile(sensorData)
                Log.i("SensorController", "심박수 데이터를 모바일로 전송: $it")
            },
            onAccelerometerReceived = {_, _, _ -> },
            onTemperatureReceived = { objectTemp, ambientTemp -> 
                Log.d("SensorController", "체온 수신: Object=$objectTemp, Ambient=$ambientTemp")
                
                // 온도 값 검증 및 로깅
                if (objectTemp < -50f || objectTemp > 100f) {
                    Log.w("SensorController", "⚠️ 체온 값이 비정상 범위: $objectTemp°C")
                }
                if (ambientTemp < -50f || ambientTemp > 100f) {
                    Log.w("SensorController", "⚠️ 주변온도 값이 비정상 범위: $ambientTemp°C")
                }
                
                // 정상 범위로 클리핑 (인체 온도 범위)
                val clampedObjectTemp = objectTemp.coerceIn(20f, 45f)
                val clampedAmbientTemp = ambientTemp.coerceIn(-20f, 60f)
                
                Log.i("SensorController", "온도 처리: 원본(Object=$objectTemp, Ambient=$ambientTemp) → 클리핑(Object=$clampedObjectTemp, Ambient=$clampedAmbientTemp)")
                
                model.updateTemperature(clampedObjectTemp, clampedAmbientTemp)
                
                // 모바일로 체온 데이터 전송
                val sensorData = SensorData(
                    heartRate = model.sensorData.value?.heartRate ?: -1,
                    objectTemperature = clampedObjectTemp,
                    ambientTemperature = clampedAmbientTemp,
                    respiratoryRate = model.sensorData.value?.respiratoryRate ?: -1,
                    ppgAvg = model.sensorData.value?.ppgAvg ?: -1f,
                    timestamp = System.currentTimeMillis()
                )
                wearableDataSender.sendToMobile(sensorData)
                Log.i("SensorController", "체온 데이터를 모바일로 전송: Object=$clampedObjectTemp, Ambient=$clampedAmbientTemp")
            },
            onPPGReceived = { 
                Log.i("SensorController", "SamsungHealthManager에서 PPG 데이터 수신: ${it.size}개")
                handlePPGData(it) 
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
        if (ppgValues.isEmpty()) {
            Log.w("SensorController", "PPG 데이터가 비어있음")
            return
        }

        Log.i("SensorController", "PPG 데이터 수신: ${ppgValues.size}개, 첫 번째 값: ${ppgValues.firstOrNull()}")

        val validValues = ppgValues.filter { it > 0 }
        Log.d("SensorController", "유효한 PPG 값: ${validValues.size}/${ppgValues.size} (${(validValues.size.toDouble() / ppgValues.size * 100).toInt()}%)")
        
        // 데이터 검증 기준을 완화 (50% 이상이면 진행)
        if (validValues.size < ppgValues.size * 0.5) {
            Log.w("SensorController", "PPG 데이터 품질이 낮음: ${validValues.size}/${ppgValues.size}")
            return
        }

        // 심박수 계산 (더 자주)
        if (ppgValues.size >= 50) {
            try {
                val (ppgAvg, heartRate) = ppgProcessor.processAndCalculateHeartRate(ppgValues, 25.0, System.currentTimeMillis())
                if (heartRate in 40..200) {
                    Log.i("SensorController", "심박수 계산 완료: $heartRate")
                    model.updateHeartRate(heartRate)
                } else {
                    Log.w("SensorController", "심박수가 범위를 벗어남: $heartRate (40-200)")
                }
                ppgAvg?.let { 
                    Log.d("SensorController", "PPG 평균 계산 완료: $it")
                    model.updatePPGAvg(it) 
                }
            } catch (e: Exception) {
                Log.e("SensorController", "심박수 계산 중 오류: ${e.message}")
            }
        }

        // 호흡수 계산 (더 자주)
        if (ppgValues.size >= 200) { // 250 → 200으로 조정 (8초 분량)
            try {
                val (_, respiratoryRate) = ppgProcessor.processAndCalculateRespirationRate(ppgValues, 25.0, System.currentTimeMillis())
                
                Log.d("SensorController", "호흡수 계산 결과: $respiratoryRate brpm")
                
                if (respiratoryRate in 8..40) {
                    Log.i("SensorController", "✅ 호흡수 계산 완료: $respiratoryRate brpm (정상 범위)")
                    model.updatePPG(respiratoryRate)
                } else {
                    Log.w("SensorController", "⚠️ 호흡수가 범위를 벗어남: $respiratoryRate brpm (정상: 8-40)")
                    
                    // 범위를 벗어난 경우에도 로깅하고 저장 (디버깅용)
                    if (respiratoryRate > 0) {
                        Log.d("SensorController", "범위를 벗어난 호흡수도 저장: $respiratoryRate brpm")
                        model.updatePPG(respiratoryRate)
                    }
                }
            } catch (e: Exception) {
                Log.e("SensorController", "호흡수 계산 중 오류: ${e.message}")
                e.printStackTrace()
            }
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

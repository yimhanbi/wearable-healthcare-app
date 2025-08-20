package com.example.wear.controller

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.LiveData
import com.example.wear.controller.helper.PPGProcessor
import com.example.wear.controller.helper.SamsungHealthManager
import com.example.wear.model.SensorData
import com.example.wear.model.SensorModel
import java.util.*

class SensorController(private val context: Context) {

    private val TAG = "SensorController"
    private val model = SensorModel()
    private val ppgProcessor = PPGProcessor()
    private var healthManager: SamsungHealthManager? = null
    private val handler = Handler(Looper.getMainLooper())

    // 상태 관리
    private var isTracking = false
    private var isConnected = false

    /**
     * 센서 데이터 추적 시작
     */
    fun startTracking() {
        Log.d(TAG, "센서 데이터 추적 시작")

        if (isTracking) {
            Log.w(TAG, "이미 추적 중입니다")
            return
        }

        try {
            connectToSamsungHealth()
        } catch (e: Exception) {
            Log.e(TAG, "센서 연결 실패: ${e.message}")
            notifyConnectionFailure()
        }
    }

    /**
     * Samsung Health SDK 연결
     */
    private fun connectToSamsungHealth() {
        Log.i(TAG, "Samsung Health SDK 연결 시작")

        healthManager = SamsungHealthManager(
            context = context,
            onHeartRateReceived = { heartRate ->
                Log.d(TAG, "심박수 데이터: $heartRate BPM")
                model.updateHeartRate(heartRate)
            },
            onAccelerometerReceived = { x, y, z ->
                Log.d(TAG, "가속도계 데이터: x=$x, y=$y, z=$z")
                // 필요시 가속도계 데이터 처리
            },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                Log.d(TAG, "온도 데이터: 체온=${objectTemp}°C, 주변=${ambientTemp}°C")
                model.updateTemperature(objectTemp, ambientTemp)
            },
            onPPGReceived = { ppgValues ->
                handlePPGData(ppgValues)
            },
            onConnectionFailed = {
                Log.e(TAG, "Samsung Health 연결 실패")
                isConnected = false
                isTracking = false
                notifyConnectionFailure()
            },
            onConnectionSuccess = {
                Log.i(TAG, "Samsung Health 연결 성공")
                isConnected = true
                isTracking = true

                // 트래커 상태 확인
                healthManager?.checkTrackerStatus()
            }
        )

        healthManager?.connect()
    }

    /**
     * PPG 데이터 처리
     */
    private fun handlePPGData(ppgValues: List<Double>) {
        Log.d(TAG, "PPG 데이터 수신: ${ppgValues.size}개 샘플")

        if (ppgValues.isEmpty()) {
            Log.w(TAG, "PPG 데이터가 비어있습니다")
            return
        }

        try {
            // PPG 데이터 품질 확인
            val validValues = ppgValues.filter { it > 0 }
            if (validValues.size < ppgValues.size * 0.8) {
                Log.w(TAG, "PPG 데이터 품질 부족: ${validValues.size}/${ppgValues.size}")
                return
            }

            // 심박수 계산 (충분한 데이터가 있을 때만)
            if (ppgValues.size >= 100) { // 4초 분량 (25Hz 기준)
                try {
                    val currentTime = System.currentTimeMillis()
                    val (ppgAvg, heartRate) = ppgProcessor.processAndCalculateHeartRate(
                        ppgValues, 25.0, currentTime
                    )

                    if (heartRate > 0 && heartRate in 40..200) {
                        model.updateHeartRate(heartRate)
                        Log.i(TAG, "PPG에서 심박수 계산: $heartRate BPM")
                    }

                    if (ppgAvg != null) {
                        model.updatePPGAvg(ppgAvg)
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "심박수 계산 실패: ${e.message}")
                }
            }

            // 호흡수 계산 (더 많은 데이터가 필요)
            if (ppgValues.size >= 500) { // 20초 분량
                try {
                    val currentTime = System.currentTimeMillis()
                    val (respAvg, respiratoryRate) = ppgProcessor.processAndCalculateRespirationRate(
                        ppgValues, 25.0, currentTime
                    )

                    if (respiratoryRate > 0 && respiratoryRate in 8..40) {
                        model.updatePPG(respiratoryRate)
                        Log.i(TAG, "PPG에서 호흡수 계산: $respiratoryRate brpm")
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "호흡수 계산 실패: ${e.message}")
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "PPG 데이터 처리 실패: ${e.message}")
        }
    }

    /**
     * 연결 실패 알림
     */
    private fun notifyConnectionFailure() {
        Log.e(TAG, "센서 연결 실패")
        // UI에 알림하거나 추가 처리 로직
    }

    /**
     * 센서 데이터 추적 중단
     */
    fun stopTracking() {
        Log.d(TAG, "센서 데이터 추적 중단")

        if (!isTracking) {
            Log.w(TAG, "추적이 이미 중단된 상태입니다")
            return
        }

        try {
            healthManager?.disconnect()
            healthManager = null

            handler.removeCallbacksAndMessages(null)
            isTracking = false
            isConnected = false

            Log.i(TAG, "센서 추적 중단 완료")

        } catch (e: Exception) {
            Log.e(TAG, "센서 추적 중단 중 오류: ${e.message}")
        }
    }

    // Public API
    fun getSensorData(): LiveData<SensorData> = model.sensorData

    fun getDataHistory(): List<SensorData> = model.getDataHistory()

    fun getDataCount(): Int = model.getDataCount()

    fun clearDataHistory() {
        model.clearHistory()
        Log.d(TAG, "센서 데이터 히스토리 초기화 완료")
    }

    fun isGreenLedSensorEnabled(): Boolean = isConnected && isTracking

    fun isCurrentlyTracking(): Boolean = isTracking

    /**
     * 리소스 정리
     */
    fun onDestroy() {
        Log.d(TAG, "SensorController 리소스 정리")

        try {
            if (isTracking) {
                stopTracking()
            }

            healthManager?.disconnect()
            healthManager = null
            handler.removeCallbacksAndMessages(null)

            Log.i(TAG, "SensorController 리소스 정리 완료")

        } catch (e: Exception) {
            Log.e(TAG, "리소스 정리 중 오류: ${e.message}")
        }
    }
}
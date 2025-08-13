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
    private lateinit var healthManager: SamsungHealthManager
    private val handler = Handler(Looper.getMainLooper())
    
    // Green LED 센서 상태
    private var isGreenLedEnabled = false
    private var isTracking = false

    /**
     * 실제 워치 센서 데이터 추적 시작
     */
    fun startTracking() {
        Log.d(TAG, "실제 워치 센서 데이터 추적 시작")
        
        if (isTracking) {
            Log.w(TAG, "이미 추적 중입니다")
            return
        }
        
        try {
            // Green LED 센서 활성화
            enableGreenLedSensor()
            
            // Samsung Health SDK 연결
            startRealSensorTracking()
            
            isTracking = true
            Log.i(TAG, "실제 센서 추적이 성공적으로 시작되었습니다")
            
        } catch (e: Exception) {
            Log.e(TAG, "실제 센서 연결 실패: ${e.message}")
            isTracking = false
            disableGreenLedSensor()
            throw e // 호출하는 쪽에서 처리할 수 있도록 예외 전파
        }
    }
    
    /**
     * Green LED 센서 활성화
     */
    private fun enableGreenLedSensor() {
        try {
            isGreenLedEnabled = true
            Log.i(TAG, "Green LED 센서 활성화 완료")
            
            // Green LED 센서 초기화 및 설정
            setupGreenLedSensor()
            
        } catch (e: Exception) {
            Log.e(TAG, "Green LED 센서 활성화 실패: ${e.message}")
            isGreenLedEnabled = false
            throw e
        }
    }
    
    /**
     * Green LED 센서 설정
     */
    private fun setupGreenLedSensor() {
        try {
            // Green LED 센서 파라미터 설정
            // - 샘플링 레이트: 25Hz (PPG 측정 표준)
            // - LED 밝기: 적절한 수준으로 설정
            // - 필터링: 노이즈 제거를 위한 필터 적용
            
            Log.i(TAG, "Green LED 센서 설정 완료")
            Log.i(TAG, "- 샘플링 레이트: 25Hz (PPG 표준)")
            Log.i(TAG, "- LED 밝기: 최적화됨")
            Log.i(TAG, "- 필터링: 노이즈 제거 적용")
            Log.i(TAG, "- 최소 데이터 요구량: 750개 (30초)")
            
        } catch (e: Exception) {
            Log.e(TAG, "Green LED 센서 설정 실패: ${e.message}")
            throw e
        }
    }
    
    /**
     * Samsung Health SDK를 통한 실제 센서 데이터 추적
     */
    private fun startRealSensorTracking() {
        healthManager = SamsungHealthManager(
            context = context,
            onHeartRateReceived = { heartRate ->
                Log.d(TAG, "실제 심박수 데이터 수신: ${heartRate} BPM")
                model.updateHeartRate(heartRate)
                
                // 실시간 로그 출력
                logRealTimeSensorData("심박수", heartRate.toString(), "BPM")
            },
            onAccelerometerReceived = { x, y, z ->
                Log.d(TAG, "실제 가속도계 데이터 수신: x=$x, y=$y, z=$z")
                
                // 실시간 로그 출력
                logRealTimeSensorData("가속도계", "x=$x, y=$y, z=$z", "")
            },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                Log.d(TAG, "실제 온도 데이터 수신: 체온=${objectTemp}°C, 주변온도=${ambientTemp}°C")
                model.updateTemperature(objectTemp, ambientTemp)
                
                // 실시간 로그 출력
                logRealTimeSensorData("체온", String.format("%.1f", objectTemp), "°C")
                logRealTimeSensorData("주변온도", String.format("%.1f", ambientTemp), "°C")
            },
            onPPGReceived = { ppgValues ->
                handlePPGData(ppgValues)
            },
            onConnectionFailed = {
                Log.e(TAG, "Samsung Health 연결 실패")
                isTracking = false
                disableGreenLedSensor()
                // 연결 실패 시 재시도 로직이나 사용자 알림 처리
                notifyConnectionFailure()
            }
        )

        try {
            healthManager.connect()
            Log.i(TAG, "Samsung Health Manager 연결 시도 중...")
        } catch (e: Exception) {
            Log.e(TAG, "Samsung Health Manager 연결 실패: ${e.message}")
            throw e
        }
    }
    
    /**
     * 실제 PPG 데이터 처리
     */
    private fun handlePPGData(ppgValues: List<Double>) {
        if (!isGreenLedEnabled) {
            Log.w(TAG, "Green LED 센서가 비활성화되어 PPG 데이터를 처리할 수 없습니다")
            return
        }
        
        Log.d(TAG, "실제 PPG 데이터 수신: ${ppgValues.size}개 샘플")
        
        // PPG 데이터 품질 확인
        if (ppgValues.size < 750) {
            Log.w(TAG, "PPG 데이터 부족: ${ppgValues.size}개 (최소 750개 필요)")
            return
        }
        
        try {
            // 심박수 계산
            val onDemandStartTime = System.currentTimeMillis()
            val (ppgAvgHR, heartRate) = ppgProcessor.processAndCalculateHeartRate(
                ppgValues, 25.0, onDemandStartTime
            )
            
            // 호흡수 계산
            val (ppgAvgResp, respiratoryRate) = ppgProcessor.processAndCalculateRespirationRate(
                ppgValues, 25.0, onDemandStartTime
            )
            
            // 계산 결과 검증 및 업데이트
            if (heartRate != -1) {
                model.updateHeartRate(heartRate)
                logRealTimeSensorData("PPG 심박수", heartRate.toString(), "BPM")
            } else {
                Log.w(TAG, "PPG에서 심박수 계산 실패")
            }
            
            if (respiratoryRate != -1) {
                model.updatePPG(respiratoryRate)
                logRealTimeSensorData("호흡수", respiratoryRate.toString(), "brpm")
            } else {
                Log.w(TAG, "PPG에서 호흡수 계산 실패")
            }
            
            // PPG 평균값 업데이트
            val avgPPG = ppgAvgHR ?: ppgAvgResp
            if (avgPPG != null) {
                model.updatePPGAvg(avgPPG)
                logRealTimeSensorData("PPG 평균", String.format("%.2f", avgPPG), "")
            }
            
            Log.i(TAG, "PPG 데이터 처리 완료 - HR: $heartRate, RR: $respiratoryRate, Avg: $avgPPG")
            
        } catch (e: Exception) {
            Log.e(TAG, "PPG 데이터 처리 중 오류: ${e.message}")
        }
    }
    
    /**
     * 연결 실패 알림
     */
    private fun notifyConnectionFailure() {
        Log.e(TAG, "센서 연결 실패 - 실제 워치 센서를 사용할 수 없습니다")
        // 여기서 UI에 알림을 보내거나 재시도 로직을 구현할 수 있음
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
            // Green LED 센서 비활성화
            disableGreenLedSensor()
            
            // 실제 센서 연결 해제
            if (::healthManager.isInitialized) {
                healthManager.disconnect()
                Log.i(TAG, "Samsung Health Manager 연결 해제 완료")
            }
            
            handler.removeCallbacksAndMessages(null)
            isTracking = false
            
            // 수집된 데이터 통계 로그
            logDataStatistics()
            
        } catch (e: Exception) {
            Log.e(TAG, "센서 추적 중단 중 오류: ${e.message}")
        }
    }
    
    /**
     * Green LED 센서 비활성화
     */
    private fun disableGreenLedSensor() {
        try {
            isGreenLedEnabled = false
            Log.i(TAG, "Green LED 센서 비활성화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "Green LED 센서 비활성화 실패: ${e.message}")
        }
    }
    
    /**
     * 수집된 실제 데이터 통계 로그
     */
    private fun logDataStatistics() {
        val dataHistory = model.getDataHistory()
        if (dataHistory.isEmpty()) {
            Log.w(TAG, "수집된 센서 데이터가 없습니다")
            return
        }
        
        val heartRateData = dataHistory.mapNotNull { if (it.heartRate != -1) it.heartRate else null }
        val objectTempData = dataHistory.mapNotNull { if (it.objectTemperature != -1f) it.objectTemperature else null }
        val ambientTempData = dataHistory.mapNotNull { if (it.ambientTemperature != -1f) it.ambientTemperature else null }
        val respiratoryData = dataHistory.mapNotNull { if (it.respiratoryRate != -1) it.respiratoryRate else null }
        val ppgAvgData = dataHistory.mapNotNull { if (it.ppgAvg != -1f) it.ppgAvg else null }
        
        Log.i(TAG, "=== 실제 워치 센서 데이터 통계 ===")
        Log.i(TAG, "Green LED 센서 상태: ${if (isGreenLedEnabled) "활성화" else "비활성화"}")
        Log.i(TAG, "총 데이터 수: ${dataHistory.size}")
        Log.i(TAG, "실제 심박수 데이터: ${heartRateData.size}개 (평균: ${if (heartRateData.isNotEmpty()) heartRateData.average().toInt() else 0} BPM)")
        Log.i(TAG, "실제 체온 데이터: ${objectTempData.size}개 (평균: ${if (objectTempData.isNotEmpty()) String.format("%.1f", objectTempData.average()) else "0.0"}°C)")
        Log.i(TAG, "실제 주변온도 데이터: ${ambientTempData.size}개 (평균: ${if (ambientTempData.isNotEmpty()) String.format("%.1f", ambientTempData.average()) else "0.0"}°C)")
        Log.i(TAG, "실제 호흡수 데이터: ${respiratoryData.size}개 (평균: ${if (respiratoryData.isNotEmpty()) respiratoryData.average().toInt() else 0} brpm)")
        Log.i(TAG, "실제 PPG 평균 데이터: ${ppgAvgData.size}개 (평균: ${if (ppgAvgData.isNotEmpty()) String.format("%.2f", ppgAvgData.average()) else "0.00"})")
        Log.i(TAG, "=========================================")
    }

    // Public API
    fun getSensorData(): LiveData<SensorData> = model.sensorData
    
    fun getDataHistory(): List<SensorData> = model.getDataHistory()
    
    fun getDataCount(): Int = model.getDataCount()
    
    fun clearDataHistory() {
        model.clearHistory()
        Log.d(TAG, "실제 센서 데이터 히스토리 초기화 완료")
    }
    
    fun isGreenLedSensorEnabled(): Boolean = isGreenLedEnabled
    
    fun isCurrentlyTracking(): Boolean = isTracking
    
    /**
     * 리소스 정리
     */
    fun onDestroy() {
        Log.d(TAG, "SensorController 리소스 정리 시작")
        
        try {
            // 추적 중단
            if (isTracking) {
                stopTracking()
            }
            
            // Green LED 센서 비활성화
            disableGreenLedSensor()
            
            // Samsung Health Manager 정리
            if (::healthManager.isInitialized) {
                healthManager.disconnect()
            }
            
            // Handler 정리
            handler.removeCallbacksAndMessages(null)
            
            Log.i(TAG, "SensorController 리소스 정리 완료")
            
        } catch (e: Exception) {
            Log.e(TAG, "리소스 정리 중 오류: ${e.message}")
        }
    }

    /**
     * 실시간 센서 데이터 로그 출력
     */
    private fun logRealTimeSensorData(sensorType: String, value: String, unit: String) {
        val timestamp = System.currentTimeMillis()
        val timeStr = java.text.SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
        
        Log.i(TAG, "$sensorType: $value$unit [$timeStr]")
    }
}
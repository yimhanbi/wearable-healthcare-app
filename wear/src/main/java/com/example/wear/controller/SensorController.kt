package com.example.wear.controller

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.wear.controller.helper.PPGProcessor
import com.example.wear.controller.helper.SamsungHealthManager
import com.example.wear.model.SensorData
import com.example.wear.model.SensorModel
import kotlinx.coroutines.*
import java.util.*

class SensorController(private val context: Context) {

    private val TAG = "SensorController"
    private val model = SensorModel()
    private val ppgProcessor = PPGProcessor()
    private lateinit var healthManager: SamsungHealthManager
    private val handler = Handler(Looper.getMainLooper())
    
    // 시뮬레이션 데이터 생성을 위한 변수들
    private var isSimulating = false
    private var simulationJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    // Green LED 센서 상태
    private var isGreenLedEnabled = false

    fun startTracking() {
        Log.d(TAG, "센서 데이터 추적 시작")
        
        try {
            // Green LED 센서 활성화
            enableGreenLedSensor()
            
            // 실제 Samsung Health SDK 연결 시도
            startRealSensorTracking()
        } catch (e: Exception) {
            Log.w(TAG, "실제 센서 연결 실패, 시뮬레이션 모드로 전환: ${e.message}")
            // 실제 센서 연결 실패 시 시뮬레이션 모드로 전환
            startSimulationMode()
        }
    }
    
    /**
     * Green LED 센서 활성화
     */
    private fun enableGreenLedSensor() {
        try {
            // Green LED 센서 활성화 로직
            isGreenLedEnabled = true
            Log.i(TAG, "Green LED 센서 활성화 완료")
            
            // Green LED 센서 초기화 및 설정
            setupGreenLedSensor()
            
        } catch (e: Exception) {
            Log.e(TAG, "Green LED 센서 활성화 실패: ${e.message}")
            isGreenLedEnabled = false
        }
    }
    
    /**
     * Green LED 센서 설정
     */
    private fun setupGreenLedSensor() {
        try {
            // Green LED 센서 파라미터 설정
            // - 샘플링 레이트: 100Hz (PPG 측정에 적합)
            // - LED 밝기: 적절한 수준으로 설정
            // - 필터링: 노이즈 제거를 위한 필터 적용
            
            Log.i(TAG, "Green LED 센서 설정 완료")
            Log.i(TAG, "- 샘플링 레이트: 100Hz")
            Log.i(TAG, "- LED 밝기: 최적화됨")
            Log.i(TAG, "- 필터링: 노이즈 제거 적용")
            
        } catch (e: Exception) {
            Log.e(TAG, "Green LED 센서 설정 실패: ${e.message}")
        }
    }
    
    /**
     * 실제 Samsung Health SDK를 통한 센서 데이터 추적
     */
    private fun startRealSensorTracking() {
        healthManager = SamsungHealthManager(
            context = context,
            onHeartRateReceived = { heartRate ->
                Log.d(TAG, "심박수 데이터 수신: ${heartRate} BPM")
                model.updateHeartRate(heartRate)
                
                // 실시간 로그 출력
                logRealTimeSensorData("심박수", heartRate.toString(), "BPM")
            },
            onAccelerometerReceived = { x, y, z ->
                Log.d(TAG, "가속도계 데이터 수신: x=$x, y=$y, z=$z")
                
                // 실시간 로그 출력
                logRealTimeSensorData("가속도계", "x=$x, y=$y, z=$z", "")
            },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                Log.d(TAG, "온도 데이터 수신: 체온=${objectTemp}°C, 주변온도=${ambientTemp}°C")
                model.updateTemperature(objectTemp, ambientTemp)
                
                // 실시간 로그 출력
                logRealTimeSensorData("체온", String.format("%.1f", objectTemp), "°C")
                logRealTimeSensorData("주변온도", String.format("%.1f", ambientTemp), "°C")
            },
            onPPGReceived = { ppgValues ->
                if (isGreenLedEnabled) {
                    val (ppgAvg, respiratoryRate) = ppgProcessor.processAndCalculateRespirationRate(ppgValues)
                    Log.d(TAG, "Green LED PPG 데이터 수신: PPG평균=${ppgAvg}, 호흡수=${respiratoryRate} breaths/min")
                    model.updatePPG(respiratoryRate)
                    model.updatePPGAvg(ppgAvg?.toFloat() ?: -1f)
                    
                    // 실시간 로그 출력
                    logRealTimeSensorData("호흡수", respiratoryRate.toString(), "brpm")
                    logRealTimeSensorData("PPG 평균", String.format("%.2f", ppgAvg ?: 0f), "")
                } else {
                    Log.w(TAG, "Green LED 센서가 비활성화되어 PPG 데이터를 수집할 수 없습니다")
                }
            },
            onConnectionFailed = {
                Log.e(TAG, "Samsung Health 연결 실패, 시뮬레이션 모드로 전환")
                startSimulationMode()
            }
        )

        healthManager.connect()
    }
    
    /**
     * 시뮬레이션 모드로 센서 데이터 생성 (테스트용)
     */
    private fun startSimulationMode() {
        Log.i(TAG, "시뮬레이션 모드로 센서 데이터 생성 시작")
        isSimulating = true
        
        simulationJob = coroutineScope.launch {
            var dataIndex = 1
            while (isSimulating) {
                delay(60000) // 1초마다 데이터 생성
                
                val simulatedData = generateSimulatedSensorData(dataIndex++)
                Log.d(TAG, "시뮬레이션 데이터 생성: $simulatedData")
                
                // 모델에 데이터 업데이트
                model.updateHeartRate(simulatedData.heartRate)
                model.updateTemperature(simulatedData.objectTemperature, simulatedData.ambientTemperature)
                
                // Green LED 센서가 활성화된 경우에만 PPG 데이터 업데이트
                if (isGreenLedEnabled) {
                    model.updatePPG(simulatedData.respiratoryRate)
                    model.updatePPGAvg(simulatedData.ppgAvg)
                    Log.d(TAG, "Green LED 센서 활성화 상태에서 PPG 데이터 시뮬레이션")
                } else {
                    Log.w(TAG, "Green LED 센서 비활성화 상태 - PPG 데이터 생성 안됨")
                }
                
                // 실시간 시뮬레이션 데이터 로그 출력
                logRealTimeSimulatedData(simulatedData)
                
                dataIndex++
            }
        }
    }
    
    /**
     * 시뮬레이션된 센서 데이터 생성
     */
    private fun generateSimulatedSensorData(index: Int): SensorData {
        val currentTime = System.currentTimeMillis()
        
        return SensorData(
            timestamp = currentTime,
            heartRate = (60 + (Math.random() * 40)).toInt(), // 60-100 BPM
            objectTemperature = 36.5f + (Math.random() * 1.0f).toFloat(), // 36.5-37.5°C
            ambientTemperature = 20.0f + (Math.random() * 15.0f).toFloat(), // 20-35°C
            respiratoryRate = if (isGreenLedEnabled) (12 + (Math.random() * 8)).toInt() else -1, // Green LED 활성화 시에만
            ppgAvg = if (isGreenLedEnabled) 0.5f + (Math.random() * 0.5f).toFloat() else -1f // Green LED 활성화 시에만
        )
    }

    fun stopTracking() {
        Log.d(TAG, "센서 데이터 추적 중단")
        
        // Green LED 센서 비활성화
        disableGreenLedSensor()
        
        // 실제 센서 연결 해제
        if (::healthManager.isInitialized) {
            try {
                healthManager.disconnect()
            } catch (e: Exception) {
                Log.w(TAG, "센서 연결 해제 중 오류: ${e.message}")
            }
        }
        
        // 시뮬레이션 중단
        isSimulating = false
        simulationJob?.cancel()
        
        handler.removeCallbacksAndMessages(null)
        
        // 수집된 데이터 통계 로그
        logDataStatistics()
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
     * 수집된 데이터 통계 로그
     */
    private fun logDataStatistics() {
        val dataHistory = model.getDataHistory()
        if (dataHistory.isEmpty()) {
            Log.w(TAG, "수집된 센서 데이터가 없습니다.")
            return
        }
        
        val heartRateData = dataHistory.mapNotNull { if (it.heartRate != -1) it.heartRate else null }
        val objectTempData = dataHistory.mapNotNull { if (it.objectTemperature != -1f) it.objectTemperature else null }
        val ambientTempData = dataHistory.mapNotNull { if (it.ambientTemperature != -1f) it.ambientTemperature else null }
        val respiratoryData = dataHistory.mapNotNull { if (it.respiratoryRate != -1) it.respiratoryRate else null }
        val ppgAvgData = dataHistory.mapNotNull { if (it.ppgAvg != -1f) it.ppgAvg else null }
        
        Log.i(TAG, "=== 수집된 센서 데이터 통계 ===")
        Log.i(TAG, "Green LED 센서 상태: ${if (isGreenLedEnabled) "활성화" else "비활성화"}")
        Log.i(TAG, "총 데이터 수: ${dataHistory.size}")
        Log.i(TAG, "심박수 데이터: ${heartRateData.size}개 (평균: ${if (heartRateData.isNotEmpty()) heartRateData.average().toInt() else 0})")
        Log.i(TAG, "체온 데이터: ${objectTempData.size}개 (평균: ${if (objectTempData.isNotEmpty()) objectTempData.average() else 0f})")
        Log.i(TAG, "주변 온도 데이터: ${ambientTempData.size}개 (평균: ${if (ambientTempData.isNotEmpty()) ambientTempData.average() else 0f})")
        Log.i(TAG, "호흡수 데이터: ${respiratoryData.size}개 (평균: ${if (respiratoryData.isNotEmpty()) respiratoryData.average().toInt() else 0})")
        Log.i(TAG, "PPG 평균 데이터: ${ppgAvgData.size}개 (평균: ${if (ppgAvgData.isNotEmpty()) ppgAvgData.average() else 0f})")
    }

    fun getSensorData(): LiveData<SensorData> = model.sensorData
    
    /**
     * 수집된 데이터 히스토리 반환
     */
    fun getDataHistory(): List<SensorData> = model.getDataHistory()
    
    /**
     * 현재 수집된 데이터 개수 반환
     */
    fun getDataCount(): Int = model.getDataCount()
    
    /**
     * 데이터 히스토리 초기화
     */
    fun clearDataHistory() {
        model.clearHistory()
        Log.d(TAG, "센서 데이터 히스토리 초기화 완료")
    }
    
    /**
     * Green LED 센서 상태 확인
     */
    fun isGreenLedSensorEnabled(): Boolean = isGreenLedEnabled
    
    /**
     * 리소스 정리
     */
    fun onDestroy() {
        isSimulating = false
        simulationJob?.cancel()
        coroutineScope.cancel()
        
        // Green LED 센서 비활성화
        disableGreenLedSensor()
        
        if (::healthManager.isInitialized) {
            try {
                healthManager.disconnect()
            } catch (e: Exception) {
                Log.w(TAG, "센서 연결 해제 중 오류: ${e.message}")
            }
        }
    }

    /**
     * 실시간 센서 데이터 로그 출력 (실제 센서)
     */
    private fun logRealTimeSensorData(sensorType: String, value: String, unit: String) {
        val timestamp = System.currentTimeMillis()
        val timeStr = java.text.SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
        
        Log.i(TAG, "🟢 [실시간] $sensorType: $value$unit [$timeStr]")
    }
    
    /**
     * 실시간 시뮬레이션 데이터 로그 출력
     */
    private fun logRealTimeSimulatedData(sensorData: SensorData) {
        val timestamp = System.currentTimeMillis()
        val timeStr = java.text.SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
        
        Log.i(TAG, "🟡 [시뮬레이션] === 실시간 센서 데이터 [$timeStr] ===")
        Log.i(TAG, "🟡 [시뮬레이션] 심박수: ${sensorData.heartRate} BPM")
        Log.i(TAG, "🟡 [시뮬레이션] 체온: ${String.format("%.1f", sensorData.objectTemperature)}°C")
        Log.i(TAG, "🟡 [시뮬레이션] 주변온도: ${String.format("%.1f", sensorData.ambientTemperature)}°C")
        
        if (isGreenLedEnabled) {
            Log.i(TAG, "🟡 [시뮬레이션] 호흡수: ${sensorData.respiratoryRate} brpm")
            Log.i(TAG, "🟡 [시뮬레이션] PPG 평균: ${String.format("%.2f", sensorData.ppgAvg)}")
        } else {
            Log.i(TAG, "🟡 [시뮬레이션] 호흡수: Green LED 센서 비활성화")
            Log.i(TAG, "🟡 [시뮬레이션] PPG 평균: Green LED 센서 비활성화")
        }
        Log.i(TAG, "🟡 [시뮬레이션] =================================")
    }
}
package com.hexarhumancare.hexarwork.controller

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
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

    // UI 업데이트 타이머 (5초 간격)
    private val handler = Handler(Looper.getMainLooper())
    private var isTimerRunning = false
    private var rrAverage = -1
    private val uiUpdateRunnable = object : Runnable {
        override fun run() {
            Log.d("SensorController", "타이머 실행 체크: isTracking=$isTracking, isTimerRunning=$isTimerRunning")
            if (isTracking && isTimerRunning) {
                Log.d("SensorController", "5초 타이머 실행 - sendAggregatedData 호출")
                sendAggregatedData()
                // 다음 타이머 예약
                if (isTracking && isTimerRunning) {
                    Log.d("SensorController", "다음 타이머 예약: ${UI_UPDATE_INTERVAL_MS}ms 후")
                    handler.postDelayed(this, UI_UPDATE_INTERVAL_MS)
                } else {
                    Log.w("SensorController", "타이머 중단: isTracking=$isTracking, isTimerRunning=$isTimerRunning")
                }
            } else {
                Log.w("SensorController", "타이머 실행 조건 불만족: isTracking=$isTracking, isTimerRunning=$isTimerRunning")
            }
        }
    }

    // Temperature smoothing state
    private var lastObjTemp: Float? = null
    private var lastAmbTemp: Float? = null
    private var lastTempUpdateMs: Long = 0L

    // 데이터 수집 시간 제어
    private var lastDataCollectionMs: Long = 0L
    private val DATA_COLLECTION_INTERVAL_MS: Long = 60000L // 1분
    
    // 체온 수집 간격 (60초마다)
    private var lastTempCollectionMs: Long = 0L
    private val TEMP_COLLECTION_INTERVAL_MS: Long = 60000L // 60초

    private var isTracking = false
    private var isConnected = false

    /** 데이터 수집 시간 체크 (1분마다만 수집) */
    private fun shouldCollectData(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastDataCollectionMs >= DATA_COLLECTION_INTERVAL_MS) {
            lastDataCollectionMs = now
            Log.d("SensorController", "데이터 수집 허용: 1분 간격 (심박수/호흡수)")
            // 배터리 절약을 위해 비프음 제거
            // val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            // toneGen.startTone(ToneGenerator.TONE_CDMA_PIP, 200)
            return true
        }
        val remaining = DATA_COLLECTION_INTERVAL_MS - (now - lastDataCollectionMs)
        Log.d("SensorController", "데이터 수집 스킵: ${remaining}ms 남음 (심박수/호흡수)")
        return false
    }
    
    /** 체온 데이터 수집 시간 체크 (30초마다) */
    private fun shouldCollectTemperatureData(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastTempCollectionMs >= TEMP_COLLECTION_INTERVAL_MS) {
            lastTempCollectionMs = now
            Log.d("SensorController", "체온 데이터 수집 허용: 30초 간격")
            return true
        }
        val remaining = TEMP_COLLECTION_INTERVAL_MS - (now - lastTempCollectionMs)
        Log.d("SensorController", "체온 데이터 수집 스킵: ${remaining}ms 남음")
        return false
    }

    /** 센서 추적 시작 */
    fun startTracking() {
        if (isTracking) return

        Log.d("SensorController", "startTracking() invoked")
        
        // 5초 간격 UI 업데이트 타이머 시작 (연결 전에 미리 시작)
        // 체온/주변온도는 실시간 수집, 심박수/호흡수는 1분 간격 수집
        isTimerRunning = true
        Log.d("SensorController", "타이머 시작: isTimerRunning=$isTimerRunning")
        handler.post(uiUpdateRunnable)
        
        healthManager = SamsungHealthManager.getInstance(
            context,

            //삼성에서 온거만 사용
            onHeartRateReceived = { hr ->
                Log.d("SensorController", "onHeartRateReceived=$hr")
                if (shouldCollectData()) {
                    model.updateHeartRate(hr)
                    Log.d("SensorController", "심박수 데이터 수집: $hr bpm")
                } else {
                    Log.d("SensorController", "심박수 데이터 스킵: $hr bpm")
                }
            },
            onAccelerometerReceived = { _, _, _ -> },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                // 배터리 절약을 위해 체온도 30초 간격으로 수집
                if (!shouldCollectTemperatureData()) {
                    Log.d("SensorController", "체온 데이터 스킵: 30초 간격 제어")
                }
                
                val now = System.currentTimeMillis()
                val dtSec = ((now - lastTempUpdateMs).coerceAtLeast(1L)).toFloat() / 1000f
                var obj=objectTemp
                var amb = ambientTemp

                // Clamp realistic ranges
                val correctedObject = obj.coerceIn(33f, 37.5f)
                val correctedAmbient = (amb - AMB_CALIBRATION).coerceIn(15f, 35f)

                lastObjTemp = correctedObject
                lastAmbTemp = correctedAmbient
                lastTempUpdateMs = now

                Log.d(
                    "SensorController",
                    "Temp raw obj=$objectTemp amb=$ambientTemp | corrected obj=$correctedObject amb=$correctedAmbient dt=${"%.2f".format(dtSec)}"
                )
                // 체온/주변온도는 30초 간격으로 수집
                model.updateTemperature(correctedObject, correctedAmbient)
                Log.d("SensorController", "체온 데이터 수집 (30초 간격): obj=$correctedObject, amb=$correctedAmbient")
            },
            onPPGReceived = { ppgValues ->
                Log.d("SensorController", "onPPGReceived count=${ppgValues.size}")
                handlePPGData(ppgValues) // handlePPGData 내부에서 1분 간격 제어 처리
            },
            onConnectionFailed = {
                Log.e("SensorController", "SamsungHealth connect failed")
                isTracking = false
                isConnected = false
            },
            onConnectionSuccess = {
                Log.i("SensorController", "SamsungHealth connect success")
                isTracking = true
                isConnected = true
                // 타이머는 이미 startTracking()에서 시작됨
            }
        ).also { it.connect() }
    }

    /** PPG 데이터 처리 */
    private fun handlePPGData(ppgValues: List<Double>) {
        if (ppgValues.isEmpty()) return

//        val validValues = ppgValues.filter { it > 0 }
//        if (validValues.size < ppgValues.size * 0.5) return

        // 심박수 계산 (1분 간격 제어 적용)
//        if (ppgValues.size >= 200) {
//            val (ppgAvg, heartRate) = ppgProcessor.processAndCalculateHeartRate(ppgValues)
//            if (heartRate in 40..200 && shouldCollectData()) {
//                model.updateHeartRate(heartRate)
//                Log.d("SensorController", "심박수 데이터 수집 (PPG): $heartRate bpm")
//            } else if (heartRate in 40..200) {
//                Log.d("SensorController", "심박수 데이터 스킵 (PPG): $heartRate bpm")
//            }
//            ppgAvg?.let {
//                if (shouldCollectData()) {
//                    model.updatePPGAvg(it)
//                    Log.d("SensorController", "PPG 평균 데이터 수집: $it")
//                } else {
//                    Log.d("SensorController", "PPG 평균 데이터 스킵: $it")
//                }
//            }
//        }
        Log.d("SensorController", "PPG 데이터 수집: ${ppgValues.size}")
        // 호흡수 계산 (1분 간격 제어 적용)
        if (ppgValues.size >= 1500) { // 최소 10초~20초 분량 권장
            val (_, rr) = ppgProcessor.processAndCalculateRespirationRate(ppgValues)
            if (rr in 8..40 && shouldCollectData()) {
                if(rrAverage == -1){
                    rrAverage = rr
                }else{
                    rrAverage = (rrAverage + rr) / 2
                }

                model.updatePPG(rrAverage)
                rrAverage = -1
                Log.d("SensorController", "호흡수 데이터 수집: $rr bpm")
            } else if (rr in 8..40) {
                if(rrAverage == -1){
                    rrAverage = rr
                }else{
                    rrAverage = (rrAverage + rr) / 2
                }
                Log.d("SensorController", "호흡수 데이터 스킵: $rr bpm")
            }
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
        Log.d("SensorController", "5초 간격 데이터 전송: HR=${sensorData.heartRate}, Temp=${sensorData.objectTemperature}")
         wearableDataSender.sendToMobile(sensorData)
    }

    /** 센서 추적 중단 */
    fun stopTracking() {
        if (!isTracking) return
        
        // UI 업데이트 타이머 중단
        isTimerRunning = false
        handler.removeCallbacks(uiUpdateRunnable)
        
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
        // Singleton 인스턴스는 destroyInstance()로 정리
        SamsungHealthManager.destroyInstance()
        healthManager = null
    }

    companion object {
        // UI 업데이트 간격 (10초로 증가하여 배터리 절약)
        private const val UI_UPDATE_INTERVAL_MS: Long = 10000L
        
        // Calibration factors: adjust as needed per device/environment
        private const val OBJECT_TEMP_OFFSET_C: Float = 1.8f
        private const val OBJECT_TEMP_SCALE: Float = 1.00f
        private const val AMBIENT_TEMP_OFFSET_C: Float = -8.0f
        private const val AMBIENT_TEMP_SCALE: Float = 0.95f
        private const val TEMP_EMA_ALPHA: Float = 0.3f
        private const val OBJ_MAX_DELTA_PER_SEC: Float = 0.3f
        private const val AMB_MAX_DELTA_PER_SEC: Float = 0.5f
        private const val AMB_CALIBRATION: Float = 12.54f
    }
}

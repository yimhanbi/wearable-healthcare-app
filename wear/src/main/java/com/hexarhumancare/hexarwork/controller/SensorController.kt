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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel
import kotlin.math.max

class SensorController(private val context: Context) {

    private val model = SensorModel()
    private val ppgProcessor = PPGProcessor()
    private val wearableDataSender = WearableDataSender(context)
    private var healthManager: SamsungHealthManager? = null


    //HR 1분 버퍼
    private val hrBuffer = mutableListOf<Int>()

    // Coroutine scope for asynchronous operations
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    // UI 업데이트 타이머 (5초 간격)
    private val handler = Handler(Looper.getMainLooper())
    private var isTimerRunning = false
    private var rrAverage = -1
    private val uiUpdateRunnable = object : Runnable {
        override fun run() {
            Log.d("SensorController", "타이머 실행 체크: isTracking=$isTracking, isTimerRunning=$isTimerRunning")
            if (isTracking && isTimerRunning) {
//                Log.d("SensorController", "5초 타이머 실행 - sendAggregatedData 호출")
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

    //샘플 카운터 (1분 간 수집 횟수 체크용)
    private var hrSampleCount = 0
    private var ppgSampleCount = 0
    private var tempSampleCount = 0


    //PPG 카운터 (1분당 PPG 콜백 횟수)
    private var ppgCallbackCount = 0

    //1분 동안 수집된 총 PPG 샘플 개수
    private var ppgRawSampleCount = 0


    //HR 카운터 (1분 동안 HR 콜백 횟수)
    private var hrCallbackCount = 0
    private var hrRawSampleCount = 0

    // 데이터 수집 시간 제어(HR,PPG)
    private var lastDataCollectionMs: Long = 0L
    private val DATA_COLLECTION_INTERVAL_MS: Long = 60000L // 60초

    // 체온 수집 간격 (60초마다)
    private var lastTempCollectionMs: Long = 0L
    private val TEMP_COLLECTION_INTERVAL_MS: Long = 60000L // 60초

    private var isTracking = false
    private var isConnected = false



    //HR 이동평균 (window) 5,20,60,120
    private val hrMA5 = MovingWindow(5)
    private val hrMA20 = MovingWindow(20)
    private val hrMA60 = MovingWindow(60)
    private val hrMA120  = MovingWindow(120)


    //PPG 이동 평균 (window) 5,20,60,120
    private val ppgMA5 = MovingWindow(5)
    private val ppgMA20 = MovingWindow(20)
    private val ppgMA60 = MovingWindow(60)
    private val ppgMA120 = MovingWindow(120)






    /** 데이터 수집 시간 체크 (1분마다만 수집) */
    private fun shouldCollectData(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastDataCollectionMs >= DATA_COLLECTION_INTERVAL_MS) {

            lastDataCollectionMs = now


            //HR 평균 계산
            val hrAvg = if (hrBuffer.isNotEmpty()){
                hrBuffer.sum() / hrBuffer.size
            }else{
                Log.w("SensorController", "1분 동안 HR 입력 업음 > onDemand HR 실행 ")
                requestOnDemandHR()
                -1
            }

            Log.w(
                "SensorController",
                "=== [1분 HR 평균] HR_AVG=$hrAvg, HR_Count=${hrBuffer.size} ==="
            )

            if(hrAvg > 0){
                sendHeartRateToServer(hrAvg)
            }

            hrBuffer.clear()
            lastDataCollectionMs = now

//            Log.d("SensorController", "데이터 수집 허용: 1분 간격 (심박수/호흡수)")
            // 배터리 절약을 위해 비프음 제거
            // val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
            // toneGen.startTone(ToneGenerator.TONE_CDMA_PIP, 200)
            return true
        }
//        val remaining = DATA_COLLECTION_INTERVAL_MS - (now - lastDataCollectionMs)
//        Log.d("SensorController", "데이터 수집 스킵: ${remaining}ms 남음 (심박수/호흡수)")
        return false
    }

    private fun sendHeartRateToServer(avgHr: Int){
        Log.i ("SensorController","서버로 전송 > HR=$avgHr")
    }


    private fun requestOnDemandHR() {
        try {
            healthManager?.requestHeartRateOnDemand()
            Log.w("SensorController", "onDemand HR 요청 실행")
        } catch (e: Exception) {
            Log.e("SensorController", "onDemand HR 요청 실패", e)
        }
    }

    private fun shouldCollectTemperatureData(): Boolean {
        val now = System.currentTimeMillis()

        if (now - lastTempCollectionMs >= TEMP_COLLECTION_INTERVAL_MS) {
            lastTempCollectionMs = now


            Log.w(
                "SensorController",
                "=== [1분 온도 요약] Temp=$tempSampleCount 회 ==="
            )

            tempSampleCount = 0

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


                hrBuffer.add(hr)

                hrCallbackCount++
                hrRawSampleCount++



                val ma5 = hrMA5.add(hr.toDouble())
                val ma20 = hrMA20.add(hr.toDouble())
                val ma60 = hrMA60.add(hr.toDouble())
                val ma120 = hrMA120.add(hr.toDouble())

                Log.d("HR-MA",
                    "HR=$hr | MA5=$ma5 | MA20=$ma20 | MA60=$ma60 | MA120=$ma120"
                )

                Log.d(
                    "SensorController",
                    "[HR] callback= $hrCallbackCount, value=$hr, rawTotal= $hrRawSampleCount"
                )

                model.updateHeartRate(hr)


//                Log.d("SensorController", "onHeartRateReceived=$hr")
//                model.updateHeartRate(hr)


                /*if (shouldCollectData()) {
                    //model.updateHeartRate(hr)
                    Log.d("SensorController", "심박수 데이터 수집: $hr bpm")
                } else {
                    Log.d("SensorController", "심박수 데이터 스킵: $hr bpm")
                }*/
            },
            onAccelerometerReceived = { _, _, _ -> },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                tempSampleCount++
                Log.d("SensorController", "[TEMP] 샘플 수집 obj=$objectTemp amb=$ambientTemp (tempCount=$tempSampleCount)")
//                // 배터리 절약을 위해 체온도 30초 간격으로 수집
//                if (!shouldCollectTemperatureData()) {
//                    Log.d("SensorController", "체온 데이터 스킵: 30초 간격 제어")
//                }

                val now = System.currentTimeMillis()
                val dtSec = ((now - lastTempUpdateMs).coerceAtLeast(1L)).toFloat() / 1000f
                var obj=objectTemp
                var amb = ambientTemp

                // Clamp realistic ranges
                val correctedObject = obj.coerceIn(33f, 37.5f)
                val correctedAmbient = (amb - AMB_CALIBRATION).coerceIn(15f, 35f)
                val adjustedObject = correctedObject + 0.1f * (correctedObject - correctedAmbient)

                lastObjTemp = adjustedObject
                lastAmbTemp = correctedAmbient
                lastTempUpdateMs = now

                Log.d(
                    "SensorController",
                    "Temp raw obj=$objectTemp amb=$ambientTemp | corrected obj=$correctedObject amb=$correctedAmbient | adjusted obj=$adjustedObject dt=${"%.2f".format(dtSec)}"
                )
                // 체온/주변온도는 60초 간격으로 수집
                model.updateTemperature(adjustedObject, correctedAmbient)
                Log.d("SensorController", "체온 데이터 수집 (60초 간격): obj=$adjustedObject, amb=$correctedAmbient")
            },
            onPPGReceived = { ppgValues ->

                ppgCallbackCount++
                ppgSampleCount++
                ppgRawSampleCount += ppgValues.size


                var ma5 =0.0
                var ma20 = 0.0
                var ma60 = 0.0
                var ma120 = 0.0

                for ( v in ppgValues){
                    ma5 = ppgMA5.add(v)
                    ma20 = ppgMA20.add(v)
                    ma60 = ppgMA60.add(v)
                    ma120 = ppgMA120.add(v)

                }

                Log.d("PPG-MA",
                    "PPG MA5=$ma5 | MA20=$ma20 | MA60=$ma60 | MA120=$ma120"
                )

                //상세 로그 출력
                Log.d(
                    "SensorController",
                    "[PPG] callback = $ppgCallbackCount, 샘플 수집 count=${ppgValues.size}, rawTotal= $ppgRawSampleCount"
                )
                handlePPGData(ppgValues)
//                Log.d("SensorController", "onPPGReceived count=${ppgValues.size}")
//                handlePPGData(ppgValues) // handlePPGData 내부에서 1분 간격 제어 처리
            },
            onConnectionFailed = {
                Log.e("SensorController", "SamsungHealth connect failed")
                isTracking = false
                isConnected = false
            },
            _onConnectionSuccess = {
                Log.i("SensorController", "SamsungHealth connect success")
                isTracking = true
                isConnected = true
                // 타이머는 이미 startTracking()에서 시작됨
            }
        ).also { it.connect() }
    }

    /** PPG 데이터 처리 - 비동기 실행 */
    private fun handlePPGData(ppgValues: List<Double>) {
        if (ppgValues.isEmpty()) return

        Log.d("SensorController", "PPG 데이터 비동기 처리 시작: ${ppgValues.size}")

        coroutineScope.launch {
            try {
                processPPGDataAsync(ppgValues)
            } catch (e: Exception) {
                Log.e("SensorController", "PPG 데이터 처리 중 오류 발생", e)
            }
        }

    }

    /** PPG 데이터 비동기 처리 내부 함수 */
    private suspend fun processPPGDataAsync(ppgValues: List<Double>) = withContext(Dispatchers.IO) {
        // 호흡수 계산 (다중 방법론 기반 고급 알고리즘, 1분 간격 제어 적용)
        if (ppgValues.size >= 1500) { // 최소 10초~20초 분량 권장
            val (_, rr) = ppgProcessor.processAndCalculateRespirationRate(ppgValues)

            // UI 스레드에서 모델 업데이트
            withContext(Dispatchers.Main) {
                if (rr in 8..40) {
                    if(rrAverage == -1){
                        rrAverage = rr
                    }else{
                        rrAverage = (rrAverage + rr) / 2
                    }

                    model.updatePPG(rrAverage)
                    rrAverage = -1
                    Log.d("SensorController", "호흡수 데이터 수집 (다중방법론): $rr bpm")
                } else if (rr in 8..40) {
                    if(rrAverage == -1){
                        rrAverage = rr
                    }else{
                        rrAverage = (rrAverage + rr) / 2
                    }
                    Log.d("SensorController", "호흡수 데이터 스킵 (다중방법론): $rr bpm")
                } else {
                    Log.w("SensorController", "호흡수 추정 실패 또는 범위 초과: $rr bpm")
                }
            }
        } else {
            Log.d("SensorController", "PPG 데이터 부족으로 처리 스킵: ${ppgValues.size} < 1500")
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
        // Coroutine scope 취소
        coroutineScope.coroutineContext.cancel()
        // Singleton 인스턴스는 destroyInstance()로 정리
        SamsungHealthManager.destroyInstance()
        healthManager = null
    }

    class MovingWindow(private val size : Int) {
        private val window = ArrayDeque<Double>()
        private var sum = 0.0

        fun add(value: Double): Double {
            sum += value
            window.addLast(value)

            if (window.size > size ) {
                val removed = window.removeFirst()
                sum -= removed
            }

            return getMean()
        }

        fun getMean(): Double {
            return if (window.isEmpty()) 0.0 else sum / window.size
        }
    }

    companion object {
        // UI 업데이트 간격
        private const val UI_UPDATE_INTERVAL_MS: Long = 60000L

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

package com.example.wear.controller.helper

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.samsung.android.service.health.tracking.HealthTrackingService
import com.samsung.android.service.health.tracking.ConnectionListener
import com.samsung.android.service.health.tracking.HealthTrackerException
import com.samsung.android.service.health.tracking.HealthTracker
import com.samsung.android.service.health.tracking.data.DataPoint
import com.samsung.android.service.health.tracking.data.ValueKey
import com.samsung.android.service.health.tracking.data.HealthTrackerType
import com.samsung.android.service.health.tracking.data.PpgType

class SamsungHealthManager(
    private val context: Context,
    private val onHeartRateReceived: (Int) -> Unit,
    private val onAccelerometerReceived: (Int, Int, Int) -> Unit,
    private val onTemperatureReceived: (Float, Float) -> Unit,
    private val onPPGReceived: (List<Double>) -> Unit,
    private val onConnectionFailed: () -> Unit,
    private val onConnectionSuccess: () -> Unit
) {
    private val TAG = "SamsungHealthManager"
    private lateinit var healthTrackingService: HealthTrackingService
    private val handler = Handler(Looper.getMainLooper())

    // 트래커 인스턴스들을 저장하여 관리
    private var heartRateTracker: HealthTracker? = null
    private var accelerometerTracker: HealthTracker? = null
    private var temperatureTracker: HealthTracker? = null
    private var ppgTracker: HealthTracker? = null

    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.i(TAG, "Samsung Health SDK 연결 성공")
            handler.post { onConnectionSuccess() }
            initializeTrackers()
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            Log.e(TAG, "Samsung Health SDK 연결 실패")
            Log.e(TAG, "오류: ${e?.message ?: "알 수 없는 오류"}")
            Log.e(TAG, "오류 코드: ${e?.errorCode ?: "N/A"}")
            handler.post { onConnectionFailed() }
        }

        override fun onConnectionEnded() {
            Log.i(TAG, "Samsung Health SDK 연결 종료")
        }
    }

    fun connect() {
        try {
            Log.i(TAG, "Samsung Health SDK 연결 시도")
            healthTrackingService = HealthTrackingService(connectionListener, context)
            healthTrackingService.connectService()
        } catch (e: Exception) {
            Log.e(TAG, "연결 시도 중 오류: ${e.message}")
            onConnectionFailed()
        }
    }

    fun disconnect() {
        Log.i(TAG, "Samsung Health SDK 연결 해제")
        stopAllTrackers()
        handler.removeCallbacksAndMessages(null)

        if (::healthTrackingService.isInitialized) {
            try {
                healthTrackingService.disconnectService()
            } catch (e: Exception) {
                Log.e(TAG, "연결 해제 중 오류: ${e.message}")
            }
        }
    }

    private fun stopAllTrackers() {
        try {
            heartRateTracker?.unsetEventListener()
            accelerometerTracker?.unsetEventListener()
            temperatureTracker?.unsetEventListener()
            ppgTracker?.unsetEventListener()
            Log.i(TAG, "모든 트래커 정지 완료")
        } catch (e: Exception) {
            Log.e(TAG, "트래커 정지 중 오류: ${e.message}")
        }
    }

    private fun initializeTrackers() {
        try {
            Log.i(TAG, "트래커 초기화 시작")

            val capabilities = healthTrackingService.trackingCapability
            val supported = capabilities.getSupportHealthTrackerTypes()
            Log.i(TAG, "지원되는 트래커: $supported")

            // PPG 트래커 우선 설정 (Green LED를 위해)
            if (supported.contains(HealthTrackerType.PPG_CONTINUOUS)) {
                Log.i(TAG, "PPG 트래커 지원됨")
                setupPPGTracker()
            } else {
                Log.w(TAG, "PPG 트래커 미지원")
            }

            // 심박수 트래커
            if (supported.contains(HealthTrackerType.HEART_RATE_CONTINUOUS)) {
                Log.i(TAG, "심박수 트래커 지원됨")
                setupHeartRateTracker()
            }

            // 가속도계 트래커
            if (supported.contains(HealthTrackerType.ACCELEROMETER_CONTINUOUS)) {
                Log.i(TAG, "가속도계 트래커 지원됨")
                setupAccelerometerTracker()
            }

            // 온도 트래커
            if (supported.contains(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)) {
                Log.i(TAG, "온도 트래커 지원됨")
                setupTemperatureTracker()
            }

            Log.i(TAG, "트래커 초기화 완료")

        } catch (e: Exception) {
            Log.e(TAG, "트래커 초기화 실패: ${e.message}")
        }
    }

    private fun setupPPGTracker() {
        try {
            Log.i(TAG, "PPG 트래커 설정 시작")

            ppgTracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.PPG_CONTINUOUS,
                setOf(PpgType.GREEN)
            )

            ppgTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    try {
                        val ppgValues = data.mapNotNull { dataPoint ->
                            (dataPoint.getValue(ValueKey.PpgSet.PPG_GREEN) as? Number)?.toDouble()
                        }

                        if (ppgValues.isNotEmpty()) {
                            Log.d(TAG, "PPG 데이터 수신: ${ppgValues.size}개 샘플")
                            handler.post { onPPGReceived(ppgValues) }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "PPG 데이터 파싱 오류: ${e.message}")
                    }
                }

                override fun onFlushCompleted() {
                    Log.d(TAG, "PPG 플러시 완료")
                }

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "PPG 트래커 오류: $error")
                }
            })

            // 트래커 시작 시도 - 여러 방법으로 시도
            startTracker(ppgTracker, "PPG")

        } catch (e: Exception) {
            Log.e(TAG, "PPG 트래커 설정 실패: ${e.message}")
        }
    }

    private fun setupHeartRateTracker() {
        try {
            Log.i(TAG, "심박수 트래커 설정 시작")

            heartRateTracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.HEART_RATE_CONTINUOUS
            )

            heartRateTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val heartRate = dataPoint.getValue(ValueKey.HeartRateSet.HEART_RATE)
                            Log.d(TAG, "심박수 데이터: $heartRate bpm")
                            handler.post { onHeartRateReceived(heartRate) }
                        } catch (e: Exception) {
                            Log.e(TAG, "심박수 데이터 파싱 오류: ${e.message}")
                        }
                    }
                }

                override fun onFlushCompleted() {}

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "심박수 트래커 오류: $error")
                }
            })

            startTracker(heartRateTracker, "심박수")

        } catch (e: Exception) {
            Log.e(TAG, "심박수 트래커 설정 실패: ${e.message}")
        }
    }

    private fun setupAccelerometerTracker() {
        try {
            accelerometerTracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.ACCELEROMETER_CONTINUOUS
            )

            accelerometerTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val x = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_X)
                            val y = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Y)
                            val z = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Z)
                            handler.post { onAccelerometerReceived(x, y, z) }
                        } catch (e: Exception) {
                            Log.e(TAG, "가속도 데이터 파싱 오류: ${e.message}")
                        }
                    }
                }

                override fun onFlushCompleted() {}
                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "가속도계 트래커 오류: $error")
                }
            })

            startTracker(accelerometerTracker, "가속도계")

        } catch (e: Exception) {
            Log.e(TAG, "가속도계 트래커 설정 실패: ${e.message}")
        }
    }

    private fun setupTemperatureTracker() {
        try {
            temperatureTracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS
            )

            temperatureTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val objectTemp = dataPoint.getValue(ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE)
                            val ambientTemp = dataPoint.getValue(ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE)
                            handler.post { onTemperatureReceived(objectTemp, ambientTemp) }
                        } catch (e: Exception) {
                            Log.e(TAG, "온도 데이터 파싱 오류: ${e.message}")
                        }
                    }
                }

                override fun onFlushCompleted() {}
                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "온도 트래커 오류: $error")
                }
            })

            startTracker(temperatureTracker, "온도")

        } catch (e: Exception) {
            Log.e(TAG, "온도 트래커 설정 실패: ${e.message}")
        }
    }

    /**
     * 트래커 시작 - 다양한 방법으로 시도
     */
    private fun startTracker(tracker: HealthTracker?, trackerName: String) {
        tracker?.let {
            try {
                // 방법 1: start() 메서드 시도
                val startMethod = it.javaClass.getMethod("start")
                startMethod.invoke(it)
                Log.i(TAG, "$trackerName 트래커 시작됨 (start 메서드)")
                return
            } catch (e: NoSuchMethodException) {
                Log.d(TAG, "$trackerName 트래커: start() 메서드 없음")
            } catch (e: Exception) {
                Log.w(TAG, "$trackerName 트래커 start() 호출 실패: ${e.message}")
            }

            try {
                // 방법 2: enable() 메서드 시도
                val enableMethod = it.javaClass.getMethod("enable")
                enableMethod.invoke(it)
                Log.i(TAG, "$trackerName 트래커 활성화됨 (enable 메서드)")
                return
            } catch (e: NoSuchMethodException) {
                Log.d(TAG, "$trackerName 트래커: enable() 메서드 없음")
            } catch (e: Exception) {
                Log.w(TAG, "$trackerName 트래커 enable() 호출 실패: ${e.message}")
            }

            // 방법 3: setEventListener()만으로 자동 시작되는 경우
            Log.i(TAG, "$trackerName 트래커 EventListener 설정 완료 - 자동 시작 기대")

            // PPG 트래커의 경우 특별히 로그 출력
            if (trackerName == "PPG") {
                Log.i(TAG, "GREEN LED가 켜져야 합니다!")
            }
        }
    }

    /**
     * 트래커 상태 확인 (디버깅용)
     */
    fun checkTrackerStatus() {
        try {
            Log.i(TAG, "=== 트래커 상태 확인 ===")
            Log.i(TAG, "PPG: ${ppgTracker != null}")
            Log.i(TAG, "심박수: ${heartRateTracker != null}")
            Log.i(TAG, "가속도계: ${accelerometerTracker != null}")
            Log.i(TAG, "온도: ${temperatureTracker != null}")

            // PPG 트래커가 있다면 상세 정보 출력
            ppgTracker?.let { tracker ->
                Log.i(TAG, "PPG 트래커 클래스: ${tracker.javaClass.name}")
                Log.i(TAG, "사용 가능한 메서드들:")
                tracker.javaClass.methods.forEach { method ->
                    if (method.name.contains("start", true) ||
                        method.name.contains("enable", true) ||
                        method.name.contains("begin", true)) {
                        Log.i(TAG, "  - ${method.name}")
                    }
                }
            }
            Log.i(TAG, "=======================")
        } catch (e: Exception) {
            Log.e(TAG, "트래커 상태 확인 실패: ${e.message}")
        }
    }
}
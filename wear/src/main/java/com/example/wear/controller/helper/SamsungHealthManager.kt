package com.example.wear.controller.helper

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.samsung.android.service.health.tracking.*
import com.samsung.android.service.health.tracking.data.*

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

    private var heartRateTracker: HealthTracker? = null
    private var accelerometerTracker: HealthTracker? = null
    private var temperatureTracker: HealthTracker? = null
    private var ppgTracker: HealthTracker? = null

    /** 공통 TrackerEventListener 설정 함수 */
    private fun <T> HealthTracker.setListener(
        extract: (DataPoint) -> T?,
        callback: (T) -> Unit
    ) {
        this.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(data: List<DataPoint>) {
                data.firstOrNull()?.let { dp ->
                    extract(dp)?.let { value ->
                        handler.post { callback(value) }
                    }
                }
            }

            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {
                Log.e(TAG, "트래커 오류: $error")
            }
        })
    }

    /** SDK 연결 */
    fun connect() {
        try {
            Log.i(TAG, "Samsung Health SDK 연결 시도")
            healthTrackingService = HealthTrackingService(connectionListener, context)
            healthTrackingService.connectService()
        } catch (e: HealthTrackerException) {
            Log.e(TAG, "연결 실패: 코드=${e.errorCode}, 메시지=${e.message}")
            handler.post { onConnectionFailed() }
        } catch (e: Exception) {
            Log.e(TAG, "연결 실패: ${e.message}")
            handler.post { onConnectionFailed() }
        }
    }

    /** SDK 연결 해제 */
    fun disconnect() {
        stopAllTrackers()
        handler.removeCallbacksAndMessages(null)
        if (::healthTrackingService.isInitialized) {
            try { healthTrackingService.disconnectService() } catch (e: Exception) {
                Log.e(TAG, "연결 해제 중 오류: ${e.message}")
            }
        }
    }

    private fun stopAllTrackers() {
        heartRateTracker?.unsetEventListener()
        accelerometerTracker?.unsetEventListener()
        ppgTracker?.unsetEventListener()
        heartRateTracker = null
        accelerometerTracker = null
        ppgTracker = null
        Log.i(TAG, "모든 Continuous 트래커 정지 완료")
    }

    /** ConnectionListener */
    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.i(TAG, "SDK 연결 성공")
            handler.post { onConnectionSuccess() }
            initializeTrackers()
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            val code = e?.errorCode ?: -1
            val message = e?.message ?: "Unknown"
            Log.e(TAG, "SDK 연결 실패: 코드=$code, 메시지=$message")
            handler.post { onConnectionFailed() }
        }

        override fun onConnectionEnded() {
            Log.i(TAG, "SDK 연결 종료")
        }
    }

    /** 트래커 초기화 */
    private fun initializeTrackers() {
        try {
            val supported = healthTrackingService.trackingCapability.getSupportHealthTrackerTypes()
            Log.i(TAG, "지원 트래커: $supported")

            if (supported.contains(HealthTrackerType.HEART_RATE_CONTINUOUS)) setupHeartRateTracker()
            if (supported.contains(HealthTrackerType.ACCELEROMETER_CONTINUOUS)) setupAccelerometerTracker()
            if (supported.contains(HealthTrackerType.PPG_CONTINUOUS)) setupPPGTracker()

            // 체온/주변 온도 (On-Demand)
            if (supported.contains(HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND)) setupTemperatureTracker()

            // 일부 SDK 버전은 setEventListener 만으로 스트리밍이 시작됨
        } catch (e: Exception) {
            Log.e(TAG, "트래커 초기화 실패: ${e.message}")
        }
    }

    /** Continuous HeartRate */
    private fun setupHeartRateTracker() {
        heartRateTracker = healthTrackingService.getHealthTracker(HealthTrackerType.HEART_RATE_CONTINUOUS)
        heartRateTracker?.setListener(
            { it.getValue(ValueKey.HeartRateSet.HEART_RATE) },
            onHeartRateReceived
        )
    }

    /** Continuous Accelerometer */
    private fun setupAccelerometerTracker() {
        accelerometerTracker = healthTrackingService.getHealthTracker(HealthTrackerType.ACCELEROMETER_CONTINUOUS)
        accelerometerTracker?.setListener(
            {
                Triple(
                    it.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_X),
                    it.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Y),
                    it.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Z)
                )
            },
            { (x, y, z) -> onAccelerometerReceived(x, y, z) }
        )
    }

    /** On-Demand Temperature */
    private fun setupTemperatureTracker() {
        temperatureTracker = healthTrackingService.getHealthTracker(HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND)
        temperatureTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                dataPoints.firstOrNull()?.let { dp ->
                    val objTemp = dp.getValue(ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE)
                    val ambTemp = dp.getValue(ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE)
                    handler.post { onTemperatureReceived(objTemp, ambTemp) }
                }
            }

            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {
                Log.e(TAG, "온도 트래커 오류: $error")
            }
        })
    }

    /** Continuous PPG (Green) */
    private fun setupPPGTracker() {
        ppgTracker = healthTrackingService.getHealthTracker(
            HealthTrackerType.PPG_CONTINUOUS,
            setOf(PpgType.GREEN)
        )
        ppgTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                val ppgValues = dataPoints.mapNotNull { dp ->
                    (dp?.getValue(ValueKey.PpgSet.PPG_GREEN) as? Number)?.toDouble()
                }
                if (ppgValues.isNotEmpty()) {
                    handler.post { onPPGReceived(ppgValues) }
                }
            }

            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {
                Log.e(TAG, "PPG 오류: $error")
            }
        })
    }

    
}

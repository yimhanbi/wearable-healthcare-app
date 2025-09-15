package com.hexarhumancare.hexarwork.controller.helper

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
    private var retryCount: Int = 0
    private val maxRetryCount: Int = 5
    private val baseRetryDelayMs: Long = 500

    private var heartRateTracker: HealthTracker? = null
    private var accelerometerTracker: HealthTracker? = null
    private var temperatureTracker: HealthTracker? = null
    private var ppgTracker: HealthTracker? = null

    private val ppgDataBuffer = mutableListOf<Double>()

    /** SDK 연결 */
    fun connect() {
        try {
            Log.d(TAG, "connect() - creating HealthTrackingService")
            healthTrackingService = HealthTrackingService(connectionListener, context)
            Log.d(TAG, "connect() - calling connectService()")
            healthTrackingService.connectService()
            retryCount = 0
        } catch (e: Exception) {
            Log.e(TAG, "연결 실패: ${e.javaClass.simpleName}: ${e.message}")
            Log.e(TAG, "연결 실패 stacktrace:\n${e.stackTraceToString()}")
            scheduleReconnect()
            handler.post { onConnectionFailed() }
        }
    }

    /** SDK 연결 해제 */
    fun disconnect() {
        stopAllTrackers()
        handler.removeCallbacksAndMessages(null)
        synchronized(ppgDataBuffer) { ppgDataBuffer.clear() }

        if (::healthTrackingService.isInitialized) {
            try { healthTrackingService.disconnectService() } catch (_: Exception) {}
        }
    }

    private fun stopAllTrackers() {
        heartRateTracker?.unsetEventListener()
        accelerometerTracker?.unsetEventListener()
        temperatureTracker?.unsetEventListener()
        ppgTracker?.unsetEventListener()
        heartRateTracker = null
        accelerometerTracker = null
        temperatureTracker = null
        ppgTracker = null
    }

    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.i(TAG, "onConnectionSuccess - HealthTrackingService connected")
            Log.d(TAG, "Calling onConnectionSuccess callback")
            handler.post { 
                Log.d(TAG, "Executing onConnectionSuccess callback")
                onConnectionSuccess() 
            }
            try { requestAndInitialize() } catch (e: Exception) {
                Log.e(TAG, "requestAndInitialize error: ${e.message}")
            }
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            Log.e(TAG, "onConnectionFailed: ${e?.message}")
            // Detach any existing listeners before attempting reconnect
            stopAllTrackers()
            if (e != null) {
                try {
                    Log.e(TAG, "onConnectionFailed stacktrace:\n${e.stackTraceToString()}")
                } catch (_: Exception) {}
            }
            // Reconnect with backoff (single scheduling)
            scheduleReconnect()
            handler.post { onConnectionFailed() }
        }

        override fun onConnectionEnded() {
            Log.w(TAG, "onConnectionEnded")
            // Ensure trackers are stopped so re-connect won't double-register
            stopAllTrackers()
        }
    }

    private fun scheduleReconnect() {
        if (retryCount >= maxRetryCount) {
            Log.e(TAG, "Max reconnect attempts reached. Giving up.")
            return
        }
        val delay = baseRetryDelayMs shl retryCount.coerceAtMost(10)
        Log.w(TAG, "Scheduling reconnect attempt #${retryCount + 1} in ${delay}ms")
        retryCount += 1
        handler.postDelayed({
            try {
                if (::healthTrackingService.isInitialized) {
                    try { healthTrackingService.disconnectService() } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
            connect()
        }, delay)
    }

    /** 트래커 초기화 및 스트리밍 시작 */
    private fun requestAndInitialize() {
        Log.d(TAG, "requestAndInitialize called")
        if (!::healthTrackingService.isInitialized) {
            Log.w(TAG, "HealthTrackingService not initialized")
            return
        }
        initializeTrackers()
    }

    private fun initializeTrackers() {
        val supported = try {
            healthTrackingService.trackingCapability.getSupportHealthTrackerTypes()
        } catch (e: Exception) {
            Log.e(TAG, "getSupportHealthTrackerTypes failed: ${e.javaClass.simpleName}: ${e.message}")
            Log.e(TAG, "stacktrace:\n${e.stackTraceToString()}")
            emptySet<HealthTrackerType>()
        }
        Log.i(TAG, "Supported trackers: ${supported.joinToString()}")

        if (supported.contains(HealthTrackerType.HEART_RATE_CONTINUOUS)) {
            Log.d(TAG, "Initializing HEART_RATE_CONTINUOUS")
            setupHeartRateTracker()
        } else Log.w(TAG, "HEART_RATE_CONTINUOUS not supported")

        if (supported.contains(HealthTrackerType.ACCELEROMETER_CONTINUOUS)) {
            Log.d(TAG, "Initializing ACCELEROMETER_CONTINUOUS")
            setupAccelerometerTracker()
        } else Log.w(TAG, "ACCELEROMETER_CONTINUOUS not supported")

        if (supported.contains(HealthTrackerType.PPG_CONTINUOUS)) {
            Log.d(TAG, "Initializing PPG_CONTINUOUS (GREEN)")
            setupPPGTracker()
        } else Log.w(TAG, "PPG_CONTINUOUS not supported")

        if (supported.contains(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)) {
            Log.d(TAG, "Initializing SKIN_TEMPERATURE_CONTINUOUS")
            setupTemperatureTracker()
        } else Log.w(TAG, "SKIN_TEMPERATURE_CONTINUOUS not supported")
    }

    /** Continuous HeartRate */
    private fun setupHeartRateTracker() {
        try {
            heartRateTracker = healthTrackingService.getHealthTracker(HealthTrackerType.HEART_RATE_CONTINUOUS)
            Log.d(TAG, "HeartRate tracker 생성 성공: $heartRateTracker")
        } catch (e: Exception) {
            Log.e(TAG, "getHealthTracker(HEART_RATE_CONTINUOUS) failed: ${e.javaClass.simpleName}: ${e.message}")
            return
        }
        heartRateTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                Log.d(TAG, "HeartRate onDataReceived 호출됨, 데이터 포인트 수: ${dataPoints.size}")
                dataPoints.firstOrNull()?.let { dp ->
                    val hr = dp.getValue(ValueKey.HeartRateSet.HEART_RATE)
                    Log.d(TAG, "HR onDataReceived: $hr")
                    
                    // 심박수 유효성 검사
                    if (hr > 0 && hr in 40..200) {
                        Log.i(TAG, "유효한 심박수 데이터: $hr bpm")
                        handler.post { onHeartRateReceived(hr) }
                    } else {
                        Log.w(TAG, "무효한 심박수 데이터: $hr bpm (웨어러블 착용 상태 확인 필요)")
                    }
                } ?: Log.w(TAG, "HeartRate 데이터 포인트가 null입니다")
            }
            override fun onFlushCompleted() {
                Log.d(TAG, "HeartRate onFlushCompleted")
            }
            override fun onError(error: HealthTracker.TrackerError?) {
                Log.e(TAG, "HeartRate tracker error: $error")
            }
        })
        Log.d(TAG, "HeartRate 이벤트 리스너 설정 완료")
    }

    /** Continuous Accelerometer */
    private fun setupAccelerometerTracker() {
        try {
            accelerometerTracker = healthTrackingService.getHealthTracker(HealthTrackerType.ACCELEROMETER_CONTINUOUS)
        } catch (e: Exception) {
            Log.e(TAG, "getHealthTracker(ACCELEROMETER_CONTINUOUS) failed: ${e.javaClass.simpleName}: ${e.message}")
            return
        }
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

    /** Continuous Temperature */
    private fun setupTemperatureTracker() {
        try {
            temperatureTracker = healthTrackingService.getHealthTracker(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)
        } catch (e: Exception) {
            Log.e(TAG, "getHealthTracker(SKIN_TEMPERATURE_CONTINUOUS) failed: ${e.javaClass.simpleName}: ${e.message}")
            return
        }
        temperatureTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                dataPoints.firstOrNull()?.let { dp ->
                    val objTemp = dp.getValue(ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE)
                    val ambTemp = dp.getValue(ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE)
                    Log.d(TAG, "Temp onDataReceived: object=$objTemp, ambient=$ambTemp")
                    handler.post { onTemperatureReceived(objTemp, ambTemp) }
                }
            }
            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {
                Log.e(TAG, "Temperature tracker error: $error")
            }
        })
    }

    /** Continuous PPG */
    private fun setupPPGTracker() {
        Log.d(TAG, "Creating PPG tracker (GREEN)")
        try {
            ppgTracker = healthTrackingService.getHealthTracker(HealthTrackerType.PPG_CONTINUOUS, setOf(PpgType.GREEN))
        } catch (e: Exception) {
            Log.e(TAG, "getHealthTracker(PPG_CONTINUOUS, GREEN) failed: ${e.javaClass.simpleName}: ${e.message}")
            return
        }
        ppgTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                val values = dataPoints.mapNotNull { (it?.getValue(ValueKey.PpgSet.PPG_GREEN) as? Number)?.toDouble() }
                Log.d(TAG, "PPG onDataReceived: count=${values.size}")
                if (values.isNotEmpty()) {
                    synchronized(ppgDataBuffer) {
                        ppgDataBuffer.addAll(values)
                        if (ppgDataBuffer.size > 1500) repeat(ppgDataBuffer.size - 1500) { ppgDataBuffer.removeAt(0) }
                        handler.post { onPPGReceived(ppgDataBuffer.toList()) }
                    }
                }
            }
            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {
                Log.e(TAG, "PPG tracker error: $error")
            }
        })
    }

    /** 범용 TrackerEventListener 설정 */
    private fun <T> HealthTracker.setListener(extract: (DataPoint) -> T?, callback: (T) -> Unit) {
        this.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(data: List<DataPoint>) {
                data.firstOrNull()?.let { dp -> extract(dp)?.let { handler.post { callback(it) } } }
            }
            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {}
        })
    }
}

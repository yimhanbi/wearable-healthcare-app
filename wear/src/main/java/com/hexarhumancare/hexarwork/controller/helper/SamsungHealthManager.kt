package com.hexarhumancare.hexarwork.controller.helper

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.samsung.android.service.health.tracking.*
import com.samsung.android.service.health.tracking.data.*
import kotlin.concurrent.timer
import java.util.Timer


class   SamsungHealthManager private constructor(
    private val context: Context,
    private val onHeartRateReceived: (Int) -> Unit,
    private val onAccelerometerReceived: (Int, Int, Int) -> Unit,
    private val onTemperatureReceived: (Float, Float) -> Unit,
    private val onPPGReceived: (List<Double>) -> Unit,
    private val onConnectionFailed: () -> Unit,
    private val _onConnectionSuccess: () -> Unit
) {
    companion object {
        @Volatile
        private var INSTANCE: SamsungHealthManager? = null
        
        fun getInstance(
            context: Context,
            onHeartRateReceived: (Int) -> Unit,
            onAccelerometerReceived: (Int, Int, Int) -> Unit,
            onTemperatureReceived: (Float, Float) -> Unit,
            onPPGReceived: (List<Double>) -> Unit,
            onConnectionFailed: () -> Unit,
            _onConnectionSuccess: () -> Unit
        ): SamsungHealthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SamsungHealthManager(
                    context,
                    onHeartRateReceived,
                    onAccelerometerReceived,
                    onTemperatureReceived,
                    onPPGReceived,
                    onConnectionFailed,
                    _onConnectionSuccess
                ).also { INSTANCE = it }
            }
        }
        
        fun destroyInstance() {
            synchronized(this) {
                INSTANCE?.disconnect()
                INSTANCE = null
            }
        }
    }

    private val TAG = "SamsungHealthManager"
    private lateinit var healthTrackingService: HealthTrackingService
    private val handler = Handler(Looper.getMainLooper())
    private var retryCount: Int = 0
    private val maxRetryCount: Int = 5
    private val baseRetryDelayMs: Long = 500

    // Tracker 상태 관리
    private var isConnected = false
    private var isInitializing = false
    private var isHeartRateTrackerInitialized = false
    private var isAccelerometerTrackerInitialized = false
    private var isTemperatureTrackerInitialized = false
    private var isPpgTrackerInitialized = false

    private var heartRateTracker: HealthTracker? = null
    private var accelerometerTracker: HealthTracker? = null
    private var temperatureTracker: HealthTracker? = null
    private var ppgTracker: HealthTracker? = null


    private val ppgDataBuffer = mutableListOf<Double>()

    private var hrFlushTimer: Timer? = null

    /** SDK 연결 */
    fun connect() {
        if (isConnected || isInitializing) {
            Log.d(TAG, "Already connected or initializing, skipping connect()")
            return
        }
        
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
        Log.d(TAG, "disconnect() called")
        stopAllTrackers()
        resetTrackerStates()
        handler.removeCallbacksAndMessages(null)
        synchronized(ppgDataBuffer) { ppgDataBuffer.clear() }

        if (::healthTrackingService.isInitialized) {
            try { healthTrackingService.disconnectService() } catch (_: Exception) {}
        }
    }
    
    /** Tracker 상태 초기화 */
    private fun resetTrackerStates() {
        isConnected = false
        isInitializing = false
        isHeartRateTrackerInitialized = false
        isAccelerometerTrackerInitialized = false
        isTemperatureTrackerInitialized = false
        isPpgTrackerInitialized = false
        Log.d(TAG, "Tracker states reset")
    }

    private fun stopAllTrackers() {
        Log.d(TAG, "Stopping all trackers")
        heartRateTracker?.unsetEventListener()
        accelerometerTracker?.unsetEventListener()
        temperatureTracker?.unsetEventListener()
        ppgTracker?.unsetEventListener()
        heartRateTracker = null
        accelerometerTracker = null
        temperatureTracker = null
        ppgTracker = null
        Log.d(TAG, "All trackers stopped")
    }

    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.i(TAG, "onConnectionSuccess - HealthTrackingService connected")
            isConnected = true
            isInitializing = false
            Log.d(TAG, "Calling onConnectionSuccess callback")
            handler.post { 
                Log.d(TAG, "Executing onConnectionSuccess callback")
                _onConnectionSuccess()
            }
            try { requestAndInitialize() } catch (e: Exception) {
                Log.e(TAG, "requestAndInitialize error: ${e.message}")
            }
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            Log.e(TAG, "onConnectionFailed: ${e?.message}")
            isConnected = false
            isInitializing = false
            // Detach any existing listeners before attempting reconnect
            stopAllTrackers()
            resetTrackerStates()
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
            isConnected = false
            isInitializing = false
            // Ensure trackers are stopped so re-connect won't double-register
            stopAllTrackers()
            resetTrackerStates()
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
            // 상태 초기화 후 재연결
            resetTrackerStates()
            connect()
        }, delay)
    }

    /** 트래커 초기화 및 스트리밍 시작 */
    private fun requestAndInitialize() {
        if (isInitializing) {
            Log.d(TAG, "Already initializing, skipping requestAndInitialize")
            return
        }
        
        Log.d(TAG, "requestAndInitialize called")
        if (!::healthTrackingService.isInitialized) {
            Log.w(TAG, "HealthTrackingService not initialized")
            return
        }
        
        isInitializing = true
        try {
            initializeTrackers()
        } catch (e: Exception) {
            Log.e(TAG, "initializeTrackers error: ${e.message}")
        } finally {
            isInitializing = false
        }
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


    private fun startHeartRateFlushTimer() {
        if (hrFlushTimer != null){
            Log.w(TAG, "HR flush timer already running")
            return
        }

        hrFlushTimer = timer(period = 60000){
            if(!isConnected || heartRateTracker == null) {
                Log.w(TAG, "HR flush timer stopped: disconnected or tracker null ")
                this.cancel()
                hrFlushTimer = null
                return@timer
            }

            try {
                Log.w(TAG,"[HR] 60초 주기 flush 실행")
                heartRateTracker?.flush()
            } catch (e: Exception){
                Log.e(TAG, "HR flush error: ${e.message}",e)
                this.cancel()
                hrFlushTimer = null
            }
        }
    }

    /** On-Demand HeartRate */
    private fun setupHeartRateTracker() {
        if (isHeartRateTrackerInitialized) {
            Log.d(TAG, "HeartRate tracker already initialized, skipping")
            return
        }
        
        try {
            heartRateTracker = healthTrackingService.getHealthTracker(HealthTrackerType.HEART_RATE)
            Log.d(TAG, "HeartRate tracker 생성 성공 (On-Demand): $heartRateTracker")
        } catch (e: Exception) {
            Log.e(TAG, "getHealthTracker(HEART_RATE) failed: ${e.javaClass.simpleName}: ${e.message}")
            return
        }

        heartRateTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                Log.d(TAG, "HeartRate onDataReceived 호출됨, 데이터 포인트 수: ${dataPoints.size}")
                dataPoints.firstOrNull()?.let { dp ->

                    val hr = dp.getValue(ValueKey.HeartRateSet.HEART_RATE)
                    Log.d(TAG, "[HR] 수신됨 -> $hr bpm")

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
        
        isHeartRateTrackerInitialized = true
        Log.d(TAG, "HeartRate 이벤트 리스너 설정 완료")

        startHeartRateFlushTimer()

    }

    /** Continuous Accelerometer */
    private fun setupAccelerometerTracker() {
        if (isAccelerometerTrackerInitialized) {
            Log.d(TAG, "Accelerometer tracker already initialized, skipping")
            return
        }
        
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
        
        isAccelerometerTrackerInitialized = true
        Log.d(TAG, "Accelerometer tracker initialized")
    }

    /** Continuous Temperature */
    private fun setupTemperatureTracker() {
        if (isTemperatureTrackerInitialized) {
            Log.d(TAG, "Temperature tracker already initialized, skipping")
            return
        }
        
        try {
            temperatureTracker = healthTrackingService.getHealthTracker(HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND)
        } catch (e: Exception) {
            Log.e(TAG, "getHealthTracker(SKIN_TEMPERATURE_CONTINUOUS) failed: ${e.javaClass.simpleName}: ${e.message}")
            return
        }

        temperatureTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                Log.d(TAG, "Temperature onDataReceived 호출됨, 데이터 포인트 수: ${dataPoints.size}")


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
        
        isTemperatureTrackerInitialized = true
        Log.d(TAG, "Temperature tracker initialized")
    }

    /** Continuous PPG */
    private fun setupPPGTracker() {
        if (isPpgTrackerInitialized) {
            Log.d(TAG, "PPG tracker already initialized, skipping")
            return
        }
        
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
        
        isPpgTrackerInitialized = true
        Log.d(TAG, "PPG tracker initialized")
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
    fun requestHeartRateOnDemand(){
        try {
            Log.w("SamsungHealthManager", "HR On-Demand flush() 요청")
            heartRateTracker?.flush()
        } catch (e: Exception) {
            Log.e ("SamsungHealthManager", "HR On-Demand  HR flush() 실패")
        }
    }

}


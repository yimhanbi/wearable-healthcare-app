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

    private var heartRateTracker: HealthTracker? = null
    private var accelerometerTracker: HealthTracker? = null
    private var temperatureTracker: HealthTracker? = null
    private var ppgTracker: HealthTracker? = null

    private val ppgDataBuffer = mutableListOf<Double>()

    /** SDK 연결 */
    fun connect() {
        try {
            healthTrackingService = HealthTrackingService(connectionListener, context)
            healthTrackingService.connectService()
        } catch (e: Exception) {
            Log.e(TAG, "연결 실패: ${e.message}")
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
            handler.post { onConnectionSuccess() }
            try { requestAndInitialize() } catch (_: Exception) {}
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            handler.post { onConnectionFailed() }
        }

        override fun onConnectionEnded() {}
    }

    /** 트래커 초기화 및 스트리밍 시작 */
    private fun requestAndInitialize() {
        if (!::healthTrackingService.isInitialized) return
        initializeTrackers()
    }

    private fun initializeTrackers() {
        val supported = healthTrackingService.trackingCapability.getSupportHealthTrackerTypes()

        if (supported.contains(HealthTrackerType.HEART_RATE_CONTINUOUS)) setupHeartRateTracker()
        if (supported.contains(HealthTrackerType.ACCELEROMETER_CONTINUOUS)) setupAccelerometerTracker()
        if (supported.contains(HealthTrackerType.PPG_CONTINUOUS)) setupPPGTracker()
        if (supported.contains(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)) setupTemperatureTracker()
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

    /** Continuous Temperature */
    private fun setupTemperatureTracker() {
        temperatureTracker = healthTrackingService.getHealthTracker(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)
        temperatureTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                dataPoints.firstOrNull()?.let { dp ->
                    val objTemp = dp.getValue(ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE)
                    val ambTemp = dp.getValue(ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE)
                    handler.post { onTemperatureReceived(objTemp, ambTemp) }
                }
            }
            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {}
        })
    }

    /** Continuous PPG */
    private fun setupPPGTracker() {
        ppgTracker = healthTrackingService.getHealthTracker(HealthTrackerType.PPG_CONTINUOUS, setOf(PpgType.GREEN))
        ppgTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                val values = dataPoints.mapNotNull { (it?.getValue(ValueKey.PpgSet.PPG_GREEN) as? Number)?.toDouble() }
                if (values.isNotEmpty()) {
                    synchronized(ppgDataBuffer) {
                        ppgDataBuffer.addAll(values)
                        if (ppgDataBuffer.size > 1000) repeat(ppgDataBuffer.size - 1000) { ppgDataBuffer.removeAt(0) }
                        handler.post { onPPGReceived(ppgDataBuffer.toList()) }
                    }
                }
            }
            override fun onFlushCompleted() {}
            override fun onError(error: HealthTracker.TrackerError?) {}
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

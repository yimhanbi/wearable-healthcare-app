package com.example.wear.controller.helper

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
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
    private val onConnectionFailed: () -> Unit
) {
    private val TAG = "SamsungHealthManager"
    private lateinit var healthTrackingService: HealthTrackingService
    private val handler = Handler(Looper.getMainLooper())

    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.d(TAG, "Health SDK 연결 성공")
            initializeTrackers()
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            Log.e(TAG, "Health SDK 연결 실패", e)
            onConnectionFailed()
        }

        override fun onConnectionEnded() {
            Log.i(TAG, "Health SDK 연결 종료")
        }
    }

    fun connect() {
        try {
            healthTrackingService = HealthTrackingService(connectionListener, context)
            healthTrackingService.connectService()
        } catch (e: Exception) {
            Log.e(TAG, "연결 시도 중 오류: ${e.message}")
            onConnectionFailed()
        }
    }

    fun disconnect() {
        handler.removeCallbacksAndMessages(null)
        if (::healthTrackingService.isInitialized) {
            try {
                healthTrackingService.disconnectService()
            } catch (e: Exception) {
                Log.e(TAG, "연결 해제 중 오류: ${e.message}")
            }
        }
    }

    private fun initializeTrackers() {
        try {
            val capabilities = healthTrackingService.trackingCapability
            val supported = capabilities.getSupportHealthTrackerTypes()
            Log.d(TAG, "지원 트래커: $supported")

            if (HealthTrackerType.HEART_RATE_CONTINUOUS in supported) {
                setupHeartRateTracker()
            }

            if (HealthTrackerType.ACCELEROMETER_CONTINUOUS in supported) {
                setupAccelerometerTracker()
            }

            if (HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND in supported) {
                setupTemperatureTracker()
            }

            if (HealthTrackerType.PPG_CONTINUOUS in supported) {
                setupPPGTracker()
            }
        } catch (e: Exception) {
            Log.e(TAG, "트래커 초기화 실패: ${e.message}")
        }
    }

    private fun setupHeartRateTracker() {
        try {
            val tracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.HEART_RATE_CONTINUOUS
            )
            tracker.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    Log.d(TAG, "심박수 데이터 수신: ${data.size}개")
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val heartRate = dataPoint.getValue(ValueKey.HeartRateSet.HEART_RATE)
                            Log.d(TAG, "심박수: $heartRate bpm")
                            handler.post { onHeartRateReceived(heartRate) }
                        } catch (e: Exception) {
                            Log.e(TAG, "심박수 데이터 파싱 오류: ${e.message}")
                        }
                    }
                }

                override fun onFlushCompleted() {
                    Log.d(TAG, "심박수 플러시 완료")
                }

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "심박수 트래커 오류: $error")
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "심박수 트래커 설정 실패: ${e.message}")
        }
    }

    private fun setupAccelerometerTracker() {
        try {
            val tracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.ACCELEROMETER_CONTINUOUS
            )
            tracker.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val x = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_X)
                            val y = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Y)
                            val z = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Z)
                            Log.d(TAG, "가속도: x=$x, y=$y, z=$z")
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
        } catch (e: Exception) {
            Log.e(TAG, "가속도계 트래커 설정 실패: ${e.message}")
        }
    }

    private fun setupTemperatureTracker() {
        try {
            val tracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND
            )
            tracker.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    Log.d(TAG, "온도 데이터 수신: ${data.size}개")
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val objectTemp = dataPoint.getValue(
                                ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE
                            )
                            val ambientTemp = dataPoint.getValue(
                                ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE
                            )
                            Log.d(TAG, "온도: object=$objectTemp, ambient=$ambientTemp")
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
        } catch (e: Exception) {
            Log.e(TAG, "온도 트래커 설정 실패: ${e.message}")
        }
    }

    private fun setupPPGTracker() {
        try {
            val tracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.PPG_CONTINUOUS,
                setOf(PpgType.GREEN)
            )
            tracker.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    try {
                        val ppgValues = data.mapNotNull { dataPoint ->
                            (dataPoint.getValue(ValueKey.PpgSet.PPG_GREEN) as? Number)?.toDouble()
                        }

                        if (ppgValues.isNotEmpty()) {
                            Log.d(TAG, "PPG 데이터 수신: ${ppgValues.size}개")
                            handler.post { onPPGReceived(ppgValues) }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "PPG 데이터 파싱 오류: ${e.message}")
                    }
                }

                override fun onFlushCompleted() {}

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "PPG 트래커 오류: $error")
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "PPG 트래커 설정 실패: ${e.message}")
        }
    }
}
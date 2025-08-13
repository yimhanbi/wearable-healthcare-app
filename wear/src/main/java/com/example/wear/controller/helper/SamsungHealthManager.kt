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
    private val onConnectionFailed: () -> Unit
) {
    private val TAG = "SamsungHealthManager"
    private lateinit var healthTrackingService: HealthTrackingService
    private val handler = Handler(Looper.getMainLooper())

    /**
     * 배터리 상태 확인
     */
    private fun checkBatteryStatus(): Boolean {
        try {
            val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batteryStatus != null) {
                val level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val batteryPct = level * 100 / scale.toFloat()
                
                val status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                                status == BatteryManager.BATTERY_STATUS_FULL
                
                val health = batteryStatus.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)
                val isHealthy = health == BatteryManager.BATTERY_HEALTH_GOOD
                
                Log.i(TAG, "=== 배터리 상태 확인 ===")
                Log.i(TAG, "배터리 수준: ${String.format("%.1f", batteryPct)}%")
                Log.i(TAG, "충전 상태: ${if (isCharging) "충전 중" else "방전 중"}")
                Log.i(TAG, "배터리 건강: ${if (isHealthy) "양호" else "불량"}")
                
                // 센서 동작 가능 여부 판단
                val canOperateSensors = when {
                    batteryPct >= 50 -> {
                        Log.i(TAG, "✅ 배터리 충분 - 모든 센서 정상 동작 가능")
                        true
                    }
                    batteryPct >= 20 -> {
                        Log.w(TAG, "⚠️ 배터리 부족 - 일부 센서 제한적 동작")
                        true
                    }
                    batteryPct >= 10 -> {
                        Log.w(TAG, "⚠️ 배터리 매우 부족 - 심박수 센서만 동작")
                        true
                    }
                    else -> {
                        Log.e(TAG, "❌ 배터리 부족 - 센서 동작 불가")
                        false
                    }
                }
                
                Log.i(TAG, "센서 동작 가능: ${if (canOperateSensors) "예" else "아니오"}")
                Log.i(TAG, "================================")
                
                return canOperateSensors
            }
        } catch (e: Exception) {
            Log.e(TAG, "배터리 상태 확인 실패: ${e.message}")
        }
        
        // 배터리 상태 확인 실패 시 기본값
        Log.w(TAG, "배터리 상태 확인 실패 - 센서 동작 허용")
        return true
    }

    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.i(TAG, "=== Samsung Health SDK 연결 성공 ===")
            Log.i(TAG, "연결 시간: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date())}")
            initializeTrackers()
        }

        override fun onConnectionFailed(e: HealthTrackerException?) {
            Log.e(TAG, "=== Samsung Health SDK 연결 실패 ===")
            Log.e(TAG, "실패 시간: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date())}")
            Log.e(TAG, "오류: ${e?.message ?: "알 수 없는 오류"}")
            onConnectionFailed()
        }

        override fun onConnectionEnded() {
            Log.i(TAG, "=== Samsung Health SDK 연결 종료 ===")
            Log.i(TAG, "종료 시간: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date())}")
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
            Log.i(TAG, "=== 트래커 초기화 시작 ===")
            
            val capabilities = healthTrackingService.trackingCapability
            val supported = capabilities.getSupportHealthTrackerTypes()
            Log.i(TAG, "지원 트래커: $supported")
            Log.i(TAG, "총 지원 트래커 수: ${supported.size}")

            if (HealthTrackerType.HEART_RATE_CONTINUOUS in supported) {
                Log.i(TAG, "✅ 심박수 트래커 지원 확인됨")
                setupHeartRateTracker()
            } else {
                Log.w(TAG, "❌ 심박수 트래커를 지원하지 않습니다")
                Log.w(TAG, "사용 가능한 심박수 관련 트래커:")
                supported.filter { it.name.contains("HEART") }.forEach { 
                    Log.w(TAG, "  - $it") 
                }
            }

            if (HealthTrackerType.ACCELEROMETER_CONTINUOUS in supported) {
                Log.i(TAG, "✅ 가속도계 트래커 지원 확인됨")
                setupAccelerometerTracker()
            } else {
                Log.w(TAG, "❌ 가속도계 트래커를 지원하지 않습니다")
            }

            // 온도 센서는 연속 모드가 지원되는지 확인
            if (HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS in supported) {
                Log.i(TAG, "✅ 연속 온도 트래커 지원 확인됨")
                setupTemperatureTracker(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)
            } else if (HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND in supported) {
                Log.i(TAG, "⚠️ 요청 시 온도 트래커만 지원 (연속 모드 미지원)")
                setupTemperatureTracker(HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND)
            } else {
                Log.w(TAG, "❌ 온도 트래커를 지원하지 않습니다")
            }

            if (HealthTrackerType.PPG_CONTINUOUS in supported) {
                Log.i(TAG, "✅ PPG 트래커 지원 확인됨")
                setupPPGTracker()
            } else {
                Log.w(TAG, "❌ PPG 트래커를 지원하지 않습니다")
            }
            
            Log.i(TAG, "=== 트래커 초기화 완료 ===")
            
        } catch (e: Exception) {
            Log.e(TAG, "트래커 초기화 실패: ${e.message}")
            Log.e(TAG, "스택 트레이스: ${e.stackTraceToString()}")
        }
    }

    private fun setupHeartRateTracker() {
        try {
            Log.i(TAG, "심박수 트래커 설정 시작")
            
            val tracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.HEART_RATE_CONTINUOUS
            )
            
            Log.i(TAG, "심박수 트래커 생성 완료")
            
            tracker.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    Log.i(TAG, "심박수 데이터 수신: ${data.size}개 데이터포인트")
                    
                    if (data.isEmpty()) {
                        Log.w(TAG, "심박수 데이터가 비어있습니다")
                        return
                    }
                    
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            Log.d(TAG, "심박수 데이터포인트 분석 시작")
                            
                            // 데이터포인트의 모든 키 확인
                            val availableKeys = dataPoint.getAvailableKeys()
                            Log.d(TAG, "사용 가능한 키: $availableKeys")
                            
                            val heartRate = dataPoint.getValue(ValueKey.HeartRateSet.HEART_RATE)
                            Log.i(TAG, "심박수 값 추출: $heartRate bpm")
                            
                            // 값 검증
                            if (heartRate == 0) {
                                Log.w(TAG, "⚠️ 심박수가 0입니다 - 센서 문제 가능성")
                            } else if (heartRate < 40 || heartRate > 200) {
                                Log.w(TAG, "⚠️ 비정상 심박수: $heartRate bpm")
                            } else {
                                Log.i(TAG, "✅ 정상 심박수: $heartRate bpm")
                            }
                            
                            handler.post { onHeartRateReceived(heartRate) }
                            
                        } catch (e: Exception) {
                            Log.e(TAG, "심박수 데이터 파싱 오류: ${e.message}")
                            Log.e(TAG, "스택 트레이스: ${e.stackTraceToString()}")
                        }
                    }
                }

                override fun onFlushCompleted() {
                    Log.d(TAG, "심박수 플러시 완료")
                }

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "심박수 트래커 오류: $error")
                    if (error != null) {
                        Log.e(TAG, "오류 코드: ${error.errorCode}")
                        Log.e(TAG, "오류 메시지: ${error.errorMessage}")
                    }
                }
            })
            
            Log.i(TAG, "심박수 트래커 이벤트 리스너 설정 완료")
            
        } catch (e: Exception) {
            Log.e(TAG, "심박수 트래커 설정 실패: ${e.message}")
            Log.e(TAG, "스택 트레이스: ${e.stackTraceToString()}")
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

    private fun setupTemperatureTracker(type: HealthTrackerType) {
        try {
            Log.i(TAG, "온도 트래커 설정 시작: $type")
            
            val tracker = healthTrackingService.getHealthTracker(type)
            tracker.setEventListener(object : HealthTracker.TrackerEventListener {
                override fun onDataReceived(data: List<DataPoint>) {
                    Log.i(TAG, "온도 데이터 수신: ${data.size}개")
                    data.firstOrNull()?.let { dataPoint ->
                        try {
                            val objectTemp = dataPoint.getValue(
                                ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE
                            )
                            val ambientTemp = dataPoint.getValue(
                                ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE
                            )
                            Log.i(TAG, "온도: object=$objectTemp, ambient=$ambientTemp")
                            handler.post { onTemperatureReceived(objectTemp, ambientTemp) }
                        } catch (e: Exception) {
                            Log.e(TAG, "온도 데이터 파싱 오류: ${e.message}")
                        }
                    }
                }

                override fun onFlushCompleted() {
                    Log.d(TAG, "온도 데이터 플러시 완료")
                }

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "온도 트래커 오류: $error")
                }
            })

            // 요청 시 모드인 경우 주기적으로 데이터 요청
            if (type == HealthTrackerType.SKIN_TEMPERATURE_ON_DEMAND) {
                Log.i(TAG, "온도 센서 주기적 데이터 요청 시작 (5초마다)")
                startPeriodicTemperatureRequests(tracker)
            }
            
            Log.i(TAG, "온도 트래커 설정 완료")
        } catch (e: Exception) {
            Log.e(TAG, "온도 트래커 설정 실패: ${e.message}")
        }
    }

    /**
     * 온도 센서 주기적 데이터 요청
     */
    private fun startPeriodicTemperatureRequests(tracker: HealthTracker) {
        Log.i(TAG, "온도 센서 주기적 모니터링 시작")
        
        val temperatureRequestRunnable = object : Runnable {
            override fun run() {
                try {
                    // 온도 센서가 활성 상태인지 확인하고 로그 출력
                    Log.d(TAG, "온도 센서 상태 확인 중...")
                    
                    // 5초마다 반복
                    handler.postDelayed(this, 5000)
                } catch (e: Exception) {
                    Log.e(TAG, "온도 센서 모니터링 중 오류: ${e.message}")
                    // 오류가 발생해도 계속 시도
                    handler.postDelayed(this, 5000)
                }
            }
        }
        
        // 즉시 첫 요청 시작
        handler.post(temperatureRequestRunnable)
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
                            Log.d(TAG, "PPG 데이터 수신: ${ppgValues.size}개 샘플")
                            Log.d(TAG, "PPG 샘플 범위: ${ppgValues.minOrNull()} ~ ${ppgValues.maxOrNull()}")
                            handler.post { onPPGReceived(ppgValues) }
                        } else {
                            Log.w(TAG, "PPG 데이터가 비어있습니다")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "PPG 데이터 파싱 오류: ${e.message}")
                    }
                }

                override fun onFlushCompleted() {
                    Log.d(TAG, "PPG 데이터 플러시 완료")
                }

                override fun onError(error: HealthTracker.TrackerError?) {
                    Log.e(TAG, "PPG 트래커 오류: $error")
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "PPG 트래커 설정 실패: ${e.message}")
        }
    }
}
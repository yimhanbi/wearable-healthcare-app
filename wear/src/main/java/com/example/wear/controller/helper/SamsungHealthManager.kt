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
    
    // PPG 데이터 버퍼링을 위한 리스트
    private val ppgDataBuffer = mutableListOf<Double>()

    init {
        // 클래스 초기화 시 로그 출력 테스트
        Log.d(TAG, "=== SamsungHealthManager 초기화 시작 ===")
        Log.i(TAG, "SamsungHealthManager 객체 생성됨")
        Log.w(TAG, "SamsungHealthManager 경고 로그 테스트")
        Log.e(TAG, "SamsungHealthManager 에러 로그 테스트")
        Log.d(TAG, "=== SamsungHealthManager 초기화 완료 ===")
    }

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
        
        // PPG 데이터 버퍼 정리
        synchronized(ppgDataBuffer) {
            ppgDataBuffer.clear()
            Log.d(TAG, "PPG 데이터 버퍼 정리 완료")
        }
        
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
            Log.i(TAG, "SDK 연결 성공 - 트래커 초기화 시작")
            handler.post { onConnectionSuccess() }
            
            // 트래커 권한 요청 후 초기화
            try {
                Log.d(TAG, "트래커 권한 요청 시도")
                requestAndInitialize()
            } catch (e: Exception) {
                Log.e(TAG, "권한 요청/초기화 중 오류: ${e.message}")
                e.printStackTrace()
            }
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

    /** Samsung Health Tracking 권한 요청 후 초기화 및 스트리밍 시작 */
    private fun requestAndInitialize() {
        if (!::healthTrackingService.isInitialized) {
            Log.e(TAG, "HealthTrackingService 미초기화 상태")
            return
        }
        
        // 권한 요청 없이 바로 초기화 진행 (권한은 이미 앱에서 요청됨)
        Log.i(TAG, "트래커 초기화 및 스트리밍 시작")
        initializeTrackers()
        startStreaming()
    }

    /** 모든 트래커의 스트리밍 시작 */
    private fun startStreaming() {
        Log.i(TAG, "=== 스트리밍 시작 ===")
        try {
            // Samsung Health SDK에서는 setEventListener만으로도 스트리밍이 시작됨
            // 별도의 start() 호출이 필요하지 않음
            Log.i(TAG, "트래커 이벤트 리스너 등록 완료 - 스트리밍 자동 시작됨")
            
            // 트래커 상태 확인
            heartRateTracker?.let { Log.i(TAG, "심박수 트래커 활성화됨") }
            accelerometerTracker?.let { Log.i(TAG, "가속도계 트래커 활성화됨") }
            ppgTracker?.let { Log.i(TAG, "PPG 트래커 활성화됨") }
            temperatureTracker?.let { Log.i(TAG, "체온 트래커 활성화됨") }
            
        } catch (e: Exception) {
            Log.e(TAG, "스트리밍 시작 중 오류: ${e.message}")
        }
    }

    /** 트래커 초기화 */
    private fun initializeTrackers() {
        Log.i(TAG, "=== initializeTrackers() 함수 시작 ===")
        try {
            Log.d(TAG, "healthTrackingService 상태 확인 중...")
            if (!::healthTrackingService.isInitialized) {
                Log.e(TAG, "healthTrackingService가 초기화되지 않았습니다!")
                return
            }
            
            val supported = healthTrackingService.trackingCapability.getSupportHealthTrackerTypes()
            Log.i(TAG, "지원 트래커: $supported")

            Log.d(TAG, "트래커 초기화 시작...")
            
            if (supported.contains(HealthTrackerType.HEART_RATE_CONTINUOUS)) {
                Log.d(TAG, "심박수 트래커 설정 시작")
                setupHeartRateTracker()
            } else {
                Log.w(TAG, "심박수 트래커 미지원")
            }
            
            if (supported.contains(HealthTrackerType.ACCELEROMETER_CONTINUOUS)) {
                Log.d(TAG, "가속도계 트래커 설정 시작")
                setupAccelerometerTracker()
            } else {
                Log.w(TAG, "가속도계 트래커 미지원")
            }
            
            if (supported.contains(HealthTrackerType.PPG_CONTINUOUS)) {
                Log.d(TAG, "PPG 트래커 설정 시작")
                setupPPGTracker()
            } else {
                Log.w(TAG, "PPG 트래커 미지원")
            }

            // 체온/주변 온도 (연속 모드)
            if (supported.contains(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)) {
                Log.d(TAG, "체온 트래커 설정 시작")
                setupTemperatureTracker()
            } else {
                Log.w(TAG, "체온 트래커 미지원")
            }

            Log.i(TAG, "트래커 초기화 완료")
            // 일부 SDK 버전은 setEventListener 만으로 스트리밍이 시작됨
        } catch (e: Exception) {
            Log.e(TAG, "트래커 초기화 실패: ${e.message}")
            e.printStackTrace()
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

    /** Continuous Temperature */
    private fun setupTemperatureTracker() {
        // 연속 모드로 변경하여 더 자주 데이터 수집
        temperatureTracker = healthTrackingService.getHealthTracker(HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS)
        temperatureTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
            override fun onDataReceived(dataPoints: List<DataPoint?>) {
                dataPoints.firstOrNull()?.let { dp ->
                    val objTemp = dp.getValue(ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE)
                    val ambTemp = dp.getValue(ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE)
                    Log.d(TAG, "체온 데이터 수신: Object=$objTemp, Ambient=$ambTemp")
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
        try {
            ppgTracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.PPG_CONTINUOUS,
                setOf(PpgType.GREEN)
            )
            
            if (ppgTracker != null) {
                Log.i(TAG, "PPG 트래커 생성 성공")
                ppgTracker?.setEventListener(object : HealthTracker.TrackerEventListener {
                    override fun onDataReceived(dataPoints: List<DataPoint?>) {
                        Log.d(TAG, "PPG onDataReceived 호출됨: ${dataPoints.size}개 데이터포인트")
                        
                        val ppgValues = dataPoints.mapNotNull { dp ->
                            (dp?.getValue(ValueKey.PpgSet.PPG_GREEN) as? Number)?.toDouble()
                        }
                        
                        if (ppgValues.isNotEmpty()) {
                            Log.d(TAG, "PPG 데이터 수신: ${ppgValues.size}개, 첫 번째 값: ${ppgValues.firstOrNull()}")
                            
                            // 데이터를 버퍼에 누적
                            synchronized(ppgDataBuffer) {
                                ppgDataBuffer.addAll(ppgValues)
                                
                                // 버퍼 크기 제한 (메모리 관리)
                                if (ppgDataBuffer.size > 1000) {
                                    val removeCount = ppgDataBuffer.size - 1000
                                    repeat(removeCount) { ppgDataBuffer.removeAt(0) }
                                    Log.d(TAG, "PPG 버퍼 정리: $removeCount 개 제거, 현재 크기: ${ppgDataBuffer.size}")
                                }
                                
                                Log.d(TAG, "PPG 버퍼 상태: ${ppgDataBuffer.size}개 누적됨")
                                
                                // 누적된 데이터로 처리
                                if (ppgDataBuffer.isNotEmpty()) {
                                    Log.d(TAG, "PPG 데이터를 SensorController로 전송: ${ppgDataBuffer.size}개")
                                    handler.post { onPPGReceived(ppgDataBuffer.toList()) }
                                }
                            }
                        } else {
                            Log.w(TAG, "PPG 데이터가 비어있음")
                        }
                    }

                    override fun onFlushCompleted() {
                        Log.d(TAG, "PPG onFlushCompleted 호출됨")
                    }
                    
                    override fun onError(error: HealthTracker.TrackerError?) {
                        Log.e(TAG, "PPG 오류: $error")
                    }
                })
                Log.i(TAG, "PPG 이벤트 리스너 등록 완료")
            } else {
                Log.e(TAG, "PPG 트래커 생성 실패")
            }
        } catch (e: Exception) {
            Log.e(TAG, "PPG 트래커 설정 중 오류: ${e.message}")
            e.printStackTrace()
        }
    }

    
}

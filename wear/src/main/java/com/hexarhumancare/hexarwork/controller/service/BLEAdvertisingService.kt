package com.hexarhumancare.hexarwork.controller.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.hexarhumancare.hexarwork.controller.service.AdvertisingStrategy
import com.hexarhumancare.hexarwork.controller.service.AdaptiveAdvertisingStrategy
import com.hexarhumancare.hexarwork.controller.service.Vector3D
import java.nio.ByteBuffer
import java.util.*
import android.os.Handler
import android.os.Looper
import kotlin.math.sqrt

/**
 * BLE 광고 전담 서비스
 * 센서 데이터를 BLE로 광고하며, 적응형 전략에 따라 광고 주기를 동적으로 조정
 */
class BLEAdvertisingService : Service() {

    private val TAG = "BLEAdvertisingService"
    private val NOTIFICATION_ID = 1001
    private val CHANNEL_ID = "BLE_ADVERTISING_CHANNEL"

    // Service Binder
    private val binder = BLEServiceBinder()

    // Bluetooth 관련
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var isAdvertising = false
    private var currentAdvertiseMode = AdvertisingStrategy.AdvertisingMode.NORMAL

    // 광고 전략
    private var advertisingStrategy: AdvertisingStrategy = AdaptiveAdvertisingStrategy()

    // 센서 데이터 저장
    private var latestSensorData = mutableMapOf<String, Any>()
    private var sensorDataTimestamps = mutableMapOf<String, Long>()

    // 서비스 상태
    private var serviceStartTime = 0L
    private var advertisingStartTime = 0L

    // Handler for delayed operations
    private val handler = Handler(Looper.getMainLooper())

    // BLE 광고 콜백
    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            super.onStartSuccess(settingsInEffect)
            isAdvertising = true
            val currentTime = System.currentTimeMillis()
            val timeStr = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(currentTime))
            Log.i(TAG, "BLE 광고 시작 성공 [$timeStr]")
            Log.i(TAG, "광고 설정: $settingsInEffect")
        }

        override fun onStartFailure(errorCode: Int) {
            super.onStartFailure(errorCode)
            isAdvertising = false
            val currentTime = System.currentTimeMillis()
            val timeStr = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(currentTime))
            
            val errorMessage = when (errorCode) {
                ADVERTISE_FAILED_ALREADY_STARTED -> "이미 광고 중"
                ADVERTISE_FAILED_DATA_TOO_LARGE -> "데이터가 너무 큼"
                ADVERTISE_FAILED_TOO_MANY_ADVERTISERS -> "광고자가 너무 많음"
                ADVERTISE_FAILED_INTERNAL_ERROR -> "내부 오류"
                ADVERTISE_FAILED_FEATURE_UNSUPPORTED -> "기능 미지원"
                else -> "알 수 없는 오류: $errorCode"
            }
            Log.e(TAG, "BLE 광고 시작 실패 [$timeStr]: $errorMessage")
            
            // 실패 시 재시도 로직 (선택사항)
            if (errorCode != ADVERTISE_FAILED_ALREADY_STARTED) {
                Log.i(TAG, "5초 후 광고 재시도 예정")
                handler.postDelayed({
                    if (!isAdvertising) {
                        startAdvertising(currentAdvertiseMode)
                    }
                }, 5000)
            }
        }
    }



    inner class BLEServiceBinder : Binder() {
        fun getService(): BLEAdvertisingService = this@BLEAdvertisingService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        serviceStartTime = System.currentTimeMillis()

        initBluetooth()
        initAdvertisingStrategy()
        createNotificationChannel()

        Log.i(TAG, "BLE Advertising Service 생성 완료")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "BLE Advertising Service 시작")

        // Foreground Service로 실행 (백그라운드에서도 계속 실행)
        startForeground(NOTIFICATION_ID, createServiceNotification())

        // 기본 광고 시작
        if (!isAdvertising) {
            startAdvertising(AdvertisingStrategy.AdvertisingMode.NORMAL)
        }

        return START_STICKY // 시스템에 의해 종료되어도 재시작
    }

    /**
     * Bluetooth 초기화
     */
    private fun initBluetooth() {
        try {
            val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bluetoothAdapter = bluetoothManager.adapter

            if (bluetoothAdapter?.isEnabled == true) {
                advertiser = bluetoothAdapter?.bluetoothLeAdvertiser

                if (advertiser != null) {
                    Log.i(TAG, "BLE 광고 지원 확인됨")
                } else {
                    Log.e(TAG, "이 기기는 BLE 광고를 지원하지 않습니다")
                }
            } else {
                Log.e(TAG, "Bluetooth가 비활성화되어 있습니다")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Bluetooth 초기화 실패: ${e.message}")
        }
    }

    /**
     * 광고 전략 초기화
     */
    private fun initAdvertisingStrategy() {
        try {
            advertisingStrategy.initialize()
            Log.i(TAG, "광고 전략 초기화 완료: ${advertisingStrategy.getStrategyName()}")
        } catch (e: Exception) {
            Log.e(TAG, "광고 전략 초기화 실패: ${e.message}")
        }
    }

    /**
     * 센서 데이터 수신 시 호출되는 메인 함수
     */
    fun onSensorDataReceived(sensorType: String, value: Any) {
        val timestamp = System.currentTimeMillis()

        // 상세한 센서 데이터 로깅
        when (sensorType) {
            "HeartRate" -> {
                val heartRate = value as Int
                Log.i(TAG, "심박수: ${heartRate} BPM")
            }
            "Temperature" -> {
                val temperature = value as Float
                Log.i(TAG, "체온: ${temperature}°C")
            }
            "PPG" -> {
                val respiratoryRate = value as Int
                Log.i(TAG, "호흡수: ${respiratoryRate} brpm")
            }
            "Accelerometer" -> {
                val (x, y, z) = value as Vector3D
                val magnitude = sqrt(x * x + y * y + z * z)
                Log.i(TAG, "가속도계: x=${x}, y=${y}, z=${z}, magnitude=${magnitude}g")
            }
            else -> {
                Log.d(TAG, "기타 센서: $sensorType = $value")
            }
        }

        try {
            // 센서 데이터 저장
            latestSensorData[sensorType] = value
            sensorDataTimestamps[sensorType] = timestamp

            // 적응형 전략으로 최적 광고 모드 결정
            val optimalMode = advertisingStrategy.getOptimalAdvertisingMode(sensorType, value, timestamp)

            // 현재 모드와 다르면 광고 재시작
            if (optimalMode != currentAdvertiseMode) {
                Log.i(TAG, "광고 모드 변경: $currentAdvertiseMode → $optimalMode")
                setAdvertisingMode(optimalMode)
            }

            // 광고 데이터 업데이트
            updateAdvertisingData()

            // 서비스 알림 업데이트
            updateServiceNotification()

            // 데이터 수신 통계 로깅
            logSensorDataStatistics()

        } catch (e: Exception) {
            Log.e(TAG, "센서 데이터 처리 중 오류: ${e.message}")
        }
    }

    /**
     * 광고 모드 변경
     */
    fun setAdvertisingMode(mode: AdvertisingStrategy.AdvertisingMode) {
        if (mode == currentAdvertiseMode && isAdvertising) {
            return // 이미 같은 모드로 광고 중
        }

        Log.d(TAG, "광고 모드 변경 요청: $currentAdvertiseMode → $mode")

        if (isAdvertising) {
            stopAdvertising()
        }

        startAdvertising(mode)
    }

    /**
     * BLE 광고 시작
     */
    private fun startAdvertising(mode: AdvertisingStrategy.AdvertisingMode) {
        if (advertiser == null) {
            Log.e(TAG, "BLE 광고를 사용할 수 없습니다")
            return
        }

        // BLE 권한 체크
        if (!hasBluetoothPermissions()) {
            Log.e(TAG, "BLE 권한이 없습니다")
            return
        }

        try {
            // 광고 설정
            val advertiseSettings = createAdvertiseSettings(mode)

            // 광고 데이터
            val advertiseData = createAdvertiseData()

            // 스캔 응답 데이터
            val scanResponse = createScanResponseData()

            // 광고 시작 - 안전한 호출
            advertiser?.let { safeAdvertiser ->
                try {
                    safeAdvertiser.startAdvertising(advertiseSettings, advertiseData, scanResponse, advertiseCallback)
                    currentAdvertiseMode = mode
                    advertisingStartTime = System.currentTimeMillis()
                    isAdvertising = true

                    val intervalText = when(mode) {
                        AdvertisingStrategy.AdvertisingMode.FAST -> "200ms (빠름)"
                        AdvertisingStrategy.AdvertisingMode.NORMAL -> "500ms (보통)"
                        AdvertisingStrategy.AdvertisingMode.SLOW -> "2000ms+ (느림)"
                    }

                    Log.i(TAG, "BLE 광고 시작 성공 - 모드: $mode, 주기: $intervalText")
                    Log.i(TAG, "광고 시작 시간: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(advertisingStartTime))}")
                    
                } catch (e: Exception) {
                    Log.e(TAG, "BLE 광고 시작 중 예외 발생: ${e.message}")
                    isAdvertising = false
                }
            } ?: run {
                Log.e(TAG, "BLE 광고자가 null입니다")
                isAdvertising = false
            }

        } catch (e: Exception) {
            Log.e(TAG, "BLE 광고 시작 실패: ${e.message}")
            isAdvertising = false
        }
    }

    /**
     * 광고 설정 생성
     */
    private fun createAdvertiseSettings(mode: AdvertisingStrategy.AdvertisingMode): AdvertiseSettings {
        val interval = when (mode) {
            AdvertisingStrategy.AdvertisingMode.FAST -> AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY
            AdvertisingStrategy.AdvertisingMode.NORMAL -> AdvertiseSettings.ADVERTISE_MODE_BALANCED
            AdvertisingStrategy.AdvertisingMode.SLOW -> AdvertiseSettings.ADVERTISE_MODE_LOW_POWER
        }

        val txPower = when (mode) {
            AdvertisingStrategy.AdvertisingMode.FAST -> AdvertiseSettings.ADVERTISE_TX_POWER_HIGH
            AdvertisingStrategy.AdvertisingMode.NORMAL -> AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM
            AdvertisingStrategy.AdvertisingMode.SLOW -> AdvertiseSettings.ADVERTISE_TX_POWER_LOW
        }

        return AdvertiseSettings.Builder()
            .setAdvertiseMode(interval)
            .setTxPowerLevel(txPower)
            .setConnectable(false) // 연결 불가능한 광고
            .setTimeout(0) // 무제한 광고
            .build()
    }

    /**
     * 광고 데이터 생성
     */
    private fun createAdvertiseData(): AdvertiseData {
        val manufacturerData = createManufacturerData()
        
        return AdvertiseData.Builder()
            .setIncludeDeviceName(false) // 디바이스 이름 포함 안함
            .setIncludeTxPowerLevel(false) // TX 파워 레벨 포함 안함
            .addManufacturerData(0xFFFF, manufacturerData) // 제조사 데이터
            .build()
    }

    /**
     * 제조사 데이터 생성 (센서 데이터 포함)
     */
    private fun createManufacturerData(): ByteArray {
        val buffer = ByteBuffer.allocate(32)
        
        // 헤더 (4바이트)
        buffer.putInt(0x48455841) // "HEXA" 매직 넘버
        
        // 센서 데이터 (28바이트)
        latestSensorData.forEach { (type, value) ->
            when (type) {
                "HeartRate" -> {
                    buffer.put(0x01.toByte()) // 타입 ID
                    buffer.putInt(value as? Int ?: -1)
                }
                "Temperature" -> {
                    buffer.put(0x02.toByte()) // 타입 ID
                    buffer.putFloat(value as? Float ?: -1f)
                }
                "PPG" -> {
                    buffer.put(0x03.toByte()) // 타입 ID
                    buffer.putInt(value as? Int ?: -1)
                }
                "Accelerometer" -> {
                    buffer.put(0x04.toByte()) // 타입 ID
                    val vector = value as? Vector3D ?: Vector3D(-1f, -1f, -1f)
                    buffer.putFloat(vector.x)
                    buffer.putFloat(vector.y)
                    buffer.putFloat(vector.z)
                }
            }
        }
        
        // 나머지 공간을 0으로 채움
        while (buffer.hasRemaining()) {
            buffer.put(0.toByte())
        }
        
        buffer.flip()
        return ByteArray(buffer.remaining()).apply { buffer.get(this) }
    }

    /**
     * 스캔 응답 데이터 생성
     */
    private fun createScanResponseData(): AdvertiseData {
        return AdvertiseData.Builder()
            .setIncludeDeviceName(true) // 스캔 응답에 디바이스 이름 포함
            .build()
    }

    /**
     * BLE 광고 중지
     */
    private fun stopAdvertising() {
        if (advertiser != null && isAdvertising) {
            try {
                advertiser?.let { safeAdvertiser ->
                    try {
                        safeAdvertiser.stopAdvertising(advertiseCallback)
                        Log.i(TAG, "BLE 광고 중지 요청 완료")
                    } catch (e: Exception) {
                        Log.e(TAG, "BLE 광고 중지 중 예외 발생: ${e.message}")
                    }
                }
                isAdvertising = false
                Log.i(TAG, "BLE 광고 중지됨")
            } catch (e: Exception) {
                Log.e(TAG, "BLE 광고 중지 실패: ${e.message}")
                isAdvertising = false
            }
        }
    }

    /**
     * 광고 데이터 업데이트
     */
    private fun updateAdvertisingData() {
        if (isAdvertising) {
            // 현재 광고를 중지하고 새로운 데이터로 재시작
            stopAdvertising()
            startAdvertising(currentAdvertiseMode)
        }
    }

    /**
     * 알림 채널 생성
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "BLE 광고 서비스",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "센서 데이터 BLE 광고를 위한 백그라운드 서비스"
                }
                
                val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                notificationManager?.let { manager ->
                    manager.createNotificationChannel(channel)
                    Log.i(TAG, "BLE 광고 서비스 알림 채널 생성 완료")
                } ?: run {
                    Log.e(TAG, "알림 관리자를 가져올 수 없습니다")
                }
            } catch (e: Exception) {
                Log.e(TAG, "알림 채널 생성 실패: ${e.message}")
            }
        }
    }

    /**
     * 알림 권한 확인 (Android 13+)
     */
    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == 
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true // Android 13 미만에서는 권한이 필요 없음
        }
    }

    /**
     * BLE 권한 확인
     */
    private fun hasBluetoothPermissions(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+ 에서는 BLUETOOTH_ADVERTISE 권한 필요
                checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE) == 
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                // Android 11 이하에서는 BLUETOOTH 권한만 필요
                checkSelfPermission(android.Manifest.permission.BLUETOOTH) == 
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        } catch (e: Exception) {
            Log.e(TAG, "권한 체크 중 오류: ${e.message}")
            false
        }
    }

    /**
     * 서비스 알림 생성 (권한 체크 포함)
     */
    private fun createServiceNotification(): Notification {
        return if (hasNotificationPermission()) {
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("BLE 광고 서비스")
                .setContentText("센서 데이터를 BLE로 광고 중")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        } else {
            // 권한이 없을 때는 최소한의 알림 생성
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("BLE 광고 서비스")
                .setContentText("권한 부족으로 알림을 표시할 수 없음")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build()
        }
    }

    /**
     * 서비스 알림 업데이트 (권한 체크 포함)
     */
    private fun updateServiceNotification() {
        try {
            if (!hasNotificationPermission()) {
                Log.w(TAG, "알림 권한이 없어 알림을 업데이트할 수 없습니다")
                return
            }

            val notification = createServiceNotification()
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            
            notificationManager?.let { manager ->
                manager.notify(NOTIFICATION_ID, notification)
            } ?: run {
                Log.e(TAG, "알림 관리자를 가져올 수 없습니다")
            }
        } catch (e: Exception) {
            Log.e(TAG, "서비스 알림 업데이트 실패: ${e.message}")
        }
    }

    /**
     * 센서 데이터 통계 로깅
     */
    private fun logSensorDataStatistics() {
        val currentTime = System.currentTimeMillis()
        val timeStr = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(currentTime))
        
        Log.i(TAG, "=== 센서 데이터 통계 [$timeStr] ===")
        Log.i(TAG, "현재 광고 모드: $currentAdvertiseMode")
        Log.i(TAG, "광고 상태: ${if (isAdvertising) "활성화" else "비활성화"}")
        Log.i(TAG, "수집된 센서 데이터:")
        
        latestSensorData.forEach { (type, value) ->
            val age = currentTime - (sensorDataTimestamps[type] ?: currentTime)
            Log.i(TAG, "- $type: $value (${age}ms 전)")
        }
        Log.i(TAG, "================================")
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAdvertising()
        Log.i(TAG, "BLE Advertising Service 종료")
    }

    // Public API
    fun isCurrentlyAdvertising(): Boolean = isAdvertising
    
    fun getCurrentAdvertisingMode(): AdvertisingStrategy.AdvertisingMode = currentAdvertiseMode
    
    fun getLatestSensorData(): Map<String, Any> = latestSensorData.toMap()
    
    fun getServiceUptime(): Long = System.currentTimeMillis() - serviceStartTime
    
    fun getAdvertisingUptime(): Long = if (isAdvertising) System.currentTimeMillis() - advertisingStartTime else 0L
}
package com.example.hexarworkdemo.controller.AfterHome

import android.bluetooth.*
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.core.content.ContextCompat
import com.example.hexarworkdemo.utils.WearMessageService
import com.example.hexarworkdemo.model.health.HealthDataRequest
import com.example.hexarworkdemo.model.health.HealthDataGetResponse
import com.example.hexarworkdemo.utils.NetworkUtils
import com.example.hexarworkdemo.utils.SharedPreferencesTokenManager
import com.example.hexarworkdemo.utils.WatchHealthDataManager
import com.example.hexarworkdemo.controller.UserScreen.HealthDataController
import com.example.hexarworkdemo.controller.UserScreen.HealthDataControllerImpl
import com.example.hexarworkdemo.model.health.HealthDataModelImpl
import com.example.hexarworkdemo.view.UserScreen.HealthDataView
import com.example.hexarworkdemo.model.health.HealthData
import java.util.UUID
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat

/**
 * AfterHome 화면의 비즈니스 로직 담당 Controller
 * - 아두이노 BLE 통신으로 허리각 데이터 수신
 * - Wear OS에서 생체신호 수신
 * - 서버 API 통신
 */
class AfterHomeController(private val context: Context) {

    companion object {
        private const val TAG = "AfterHomeController"

        // 아두이노 BLE UUIDs (아두이노 코드와 동일)
        private const val UART_SERVICE_UUID = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
        private const val UART_RX_CHAR_UUID = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
        private const val UART_TX_CHAR_UUID = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"
        private const val DEVICE_NAME = "Nano33_UART"

        //MAC 주소
        private const val DEVICE_MAC = "69:5d:81:4d:15:25"
    }

    // BLE 관련
    private lateinit var bluetoothAdapter: BluetoothAdapter
    private var bluetoothGatt: BluetoothGatt? = null
    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var isScanning = false
    private val scanTimeoutMs = 20000L
    private var isArduinoConnected = false

    // 서비스들
    private lateinit var watchHealthDataManager: WatchHealthDataManager
    private lateinit var tokenManager: SharedPreferencesTokenManager
    private lateinit var healthController: HealthDataController

    // 현재 헬스 데이터 상태
    private var currentHealthData = HealthDataState()
    private var lumbarAngleSmoothed: Double? = null

    // View 업데이트 콜백
    var onHealthDataUpdated: ((HealthDataState) -> Unit)? = null
    var onFreeFallDetected: (() -> Unit)? = null
    var onApiError: ((String) -> Unit)? = null
    var onArduinoConnectionChanged: ((Boolean) -> Unit)? = null

    data class HealthDataState(
        var heartRate: Int = 0,
        var respiratoryRate: Int = 0,
        var bodyTemp: Float = 0f,
        var ambientTemp: Float = 0f,
        var lumbarAngle: Int = 0,
        var isFreeFallDetected: Boolean = false
    )

    fun initialize() {
        initServices()
        initBluetooth()
        registerReceivers()
        fetchLatestHealthData()
    }

    private fun initServices() {
        tokenManager = SharedPreferencesTokenManager(context)

        // HealthDataController 구성 (뷰는 로깅만 하는 경량 구현)
        val healthView = object : HealthDataView {
            override fun showLoading() { Log.d(TAG, "showLoading") }
            override fun hideLoading() { Log.d(TAG, "hideLoading") }
            override fun clearErrors() {}
            override fun showHealthData(healthData: HealthData) { Log.d(TAG, "showHealthData: $healthData") }
            override fun showNoHealthData(message: String) { Log.w(TAG, message) }
            override fun updateHealthDataDisplay(healthData: HealthData) {}
            override fun showSaveSuccess(message: String) { Log.d(TAG, message) }
            override fun showLoadSuccess() { Log.d(TAG, "load success") }
            override fun showError(message: String) { Log.e(TAG, message) }
            override fun showValidationErrors(errors: List<String>) { Log.w(TAG, "validation: $errors") }
            override fun navigateToLogin() { Log.w(TAG, "navigateToLogin requested") }
            override fun refreshData() {}
            override fun isDataVisible(): Boolean = true
            override fun getCurrentHealthData(): HealthData? = null
        }

        val healthModel = HealthDataModelImpl(NetworkUtils.getHexarWorkApiService())
        healthController = HealthDataControllerImpl(healthView, healthModel, tokenManager)

        watchHealthDataManager = WatchHealthDataManager(context, healthController)

        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter
    }

    private fun initBluetooth() {
        if (!bluetoothAdapter.isEnabled) {
            Log.w(TAG, "블루투스가 비활성화되어 있습니다.")
            return
        }
        connectToArduino()
    }

    private fun registerReceivers() {
        // Wear OS 헬스 데이터 수신 (글로벌 브로드캐스트, WearMessageService가 송신)
        val filter = IntentFilter(WearMessageService.ACTION_HEALTH_DATA)
        ContextCompat.registerReceiver(
            context,
            wearHealthDataReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    /**
     * 아두이노 BLE 연결
     */
    private fun connectToArduino() {
        val pairedDevices = bluetoothAdapter.bondedDevices
        val arduinoDevice = pairedDevices.find { it.name != null && it.name.equals(DEVICE_NAME, ignoreCase = true) }

        if (!DEVICE_MAC.isBlank()) {
            try {
                val remote = bluetoothAdapter.getRemoteDevice(DEVICE_MAC)
                Log.d(TAG, "MAC 직접 연결 시도: ${remote.address}")
                bluetoothGatt = remote.connectGatt(context, false, bluetoothGattCallback)
                return
            } catch (e: Exception) {
                Log.w(TAG, "MAC 직접 연결 실패: ${e.message}")
            }
        }

        if (arduinoDevice != null) {
            Log.d(TAG, "아두이노 디바이스 발견: ${arduinoDevice.address}")
            bluetoothGatt = arduinoDevice.connectGatt(context, false, bluetoothGattCallback)
        } else {
            Log.w(TAG, "페어링된 아두이노 디바이스를 찾을 수 없습니다. 스캔을 시작합니다.")
            startBleScan()
        }
    }

    private fun startBleScan() {
        if (isScanning) return
        // Android 12(S)+ 은 BLUETOOTH_SCAN, 그 이전은 ACCESS_FINE_LOCATION 필요
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "BLUETOOTH_SCAN 권한이 없습니다. 스캔 불가")
                return
            }
        } else {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "ACCESS_FINE_LOCATION 권한이 없습니다. 스캔 불가")
                return
            }
        }
        bluetoothLeScanner = bluetoothAdapter.bluetoothLeScanner
        if (bluetoothLeScanner == null) {
            Log.w(TAG, "BluetoothLeScanner 를 가져올 수 없습니다")
            return
        }
        isScanning = true
        try {
            // 서비스 UUID로 필터 (이름이 비어있는 광고 대응)
            val filters = listOf(
                ScanFilter.Builder()
                    .setServiceUuid(android.os.ParcelUuid(UUID.fromString(UART_SERVICE_UUID)))
                    .build()
            )
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            bluetoothLeScanner?.startScan(filters, settings, scanCallback)
        } catch (e: Exception) {
            // 일부 기기에서 setServiceUuid 필터가 실패할 수 있으므로 일반 스캔으로 폴백
            Log.w(TAG, "필터 스캔 실패, 일반 스캔으로 폴백: ${e.message}")
            bluetoothLeScanner?.startScan(scanCallback)
        }
        Log.d(TAG, "BLE 스캔 시작")
        // 안전 타임아웃
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ stopBleScan() }, scanTimeoutMs)
    }

    private fun stopBleScan() {
        if (!isScanning) return
        bluetoothLeScanner?.stopScan(scanCallback)
        isScanning = false
        Log.d(TAG, "BLE 스캔 중지")
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = device.name
            val record = result.scanRecord
            val hasUartService = try {
                record?.serviceUuids?.any { it?.uuid == UUID.fromString(UART_SERVICE_UUID) } == true
            } catch (_: Exception) { false }

            Log.d(TAG, "스캔 결과: name=${name ?: "(null)"}, addr=${device.address}, uuids=${record?.serviceUuids}")

            val addrMatch = if (!DEVICE_MAC.isBlank()) device.address.equals(DEVICE_MAC, ignoreCase = true) else false
            if ((name != null && name.equals(DEVICE_NAME, ignoreCase = true)) || hasUartService || addrMatch) {
                Log.d(TAG, "스캔 발견: $name, ${device.address}")
                stopBleScan()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                        Log.w(TAG, "BLUETOOTH_CONNECT 권한이 없습니다. 연결 불가")
                        return
                    }
                }
                bluetoothGatt = device.connectGatt(context, false, bluetoothGattCallback)
            }
        }
        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE 스캔 실패: $errorCode")
            isScanning = false
        }
    }

    /**
     * BLE GATT 콜백 - 아두이노와의 통신 처리
     */
    private val bluetoothGattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "아두이노 연결 성공")
                    isArduinoConnected = true
                    onArduinoConnectionChanged?.invoke(true)
                    gatt.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.d(TAG, "아두이노 연결 해제")
                    isArduinoConnected = false
                    onArduinoConnectionChanged?.invoke(false)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val service = gatt.getService(UUID.fromString(UART_SERVICE_UUID))
                val txCharacteristic = service?.getCharacteristic(UUID.fromString(UART_TX_CHAR_UUID))

                if (txCharacteristic != null) {
                    // 아두이노로부터 데이터 수신 활성화
                    val notifyOk = gatt.setCharacteristicNotification(txCharacteristic, true)
                    Log.d(TAG, "Notify 등록 호출 결과: $notifyOk")
                    val descriptor = txCharacteristic.getDescriptor(
                        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                    )
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    val writeStart = gatt.writeDescriptor(descriptor)
                    Log.d(TAG, "CCCD 쓰기 요청 전송: $writeStart")
                    Log.d(TAG, "아두이노 데이터 수신 준비 완료")
                }
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            // 아두이노에서 전송한 데이터 수신
            val data = String(characteristic.value, Charsets.UTF_8)
            parseArduinoData(data)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            Log.d(TAG, "CCCD 쓰기 완료: status=$status uuid=${descriptor.uuid}")
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.w(TAG, "CCCD 쓰기 실패: $status")
            }
        }
    }

    /**
     * 아두이노에서 받은 데이터 파싱
     * 예상 포맷: "sampleTime:1000\tLumbarFEAng:45\tfreeFallFlag:0\n"
     */
    private fun parseArduinoData(data: String) {
        try {
            Log.d(TAG, "아두이노 데이터 수신: $data")

            val parts = data.trim().split("\t")
            var lumbarAngle = 0
            var freeFallFlag = false

            for (part in parts) {
                when {
                    part.startsWith("LumbarFEAng:") -> {
                        lumbarAngle = part.substring("LumbarFEAng:".length).toFloat().toInt()
                    }
                    part.startsWith("freeFallFlag:") -> {
                        freeFallFlag = part.substring("freeFallFlag:".length) == "1"
                    }
                }
            }

            // 데이터 검증 후 업데이트
            if (isValidLumbarAngle(lumbarAngle)) {
                updateHealthData(
                    lumbarAngle = lumbarAngle,
                    freeFallDetected = freeFallFlag
                )

                // 서버에 저장
                saveHealthDataToServer(lumbarAngle = lumbarAngle)

                // 낙상 감지 시 즉시 알림
                if (freeFallFlag) {
                    onFreeFallDetected?.invoke()
                }

                Log.d(TAG, "아두이노 데이터 처리 완료: Angle=$lumbarAngle, FreeFall=$freeFallFlag")
            }

        } catch (e: Exception) {
            Log.e(TAG, "아두이노 데이터 파싱 오류: $data", e)
        }
    }

    /**
     * Wear OS 생체신호 데이터 처리
     */
    private val wearHealthDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != WearMessageService.ACTION_HEALTH_DATA) return
            val heartRate = intent.getIntExtra(WearMessageService.EXTRA_HR, 0)
            val respiratoryRate = intent.getIntExtra(WearMessageService.EXTRA_RR, 0)
            val bodyTemp = intent.getFloatExtra(WearMessageService.EXTRA_OBJ_TEMP, 0f)
            val ambientTemp = intent.getFloatExtra(WearMessageService.EXTRA_AMB_TEMP, 0f)

            // 데이터 검증
            if (isValidVitalSigns(heartRate, respiratoryRate, bodyTemp)) {
                updateHealthData(
                    heartRate = heartRate,
                    respiratoryRate = respiratoryRate,
                    bodyTemp = bodyTemp,
                    ambientTemp = ambientTemp
                )

                // 서버에 저장
                saveHealthDataToServer(
                    heartRate = heartRate,
                    respiratoryRate = respiratoryRate,
                    bodyTemp = bodyTemp,
                    ambientTemp = ambientTemp
                )

                Log.d(TAG, "Wear 데이터 처리 완료: HR=$heartRate, RR=$respiratoryRate")
            } else {
                Log.w(TAG, "유효하지 않은 Wear 데이터: HR=$heartRate, RR=$respiratoryRate, Temp=$bodyTemp")
            }
        }
    }

    /**
     * 헬스 데이터 상태 업데이트 및 View 알림
     */
    private fun updateHealthData(
        heartRate: Int? = null,
        respiratoryRate: Int? = null,
        bodyTemp: Float? = null,
        ambientTemp: Float? = null,
        lumbarAngle: Int? = null,
        freeFallDetected: Boolean? = null
    ) {
        heartRate?.let { currentHealthData.heartRate = it }
        respiratoryRate?.let { currentHealthData.respiratoryRate = it }
        bodyTemp?.let { currentHealthData.bodyTemp = it }
        ambientTemp?.let { currentHealthData.ambientTemp = it }
        lumbarAngle?.let { rawAngle ->
            // 저주파 필터(지수 이동 평균) + 클램핑으로 노이즈 완화
            val smoothed = if (lumbarAngleSmoothed == null) {
                rawAngle.toDouble()
            } else {
                0.8 * (lumbarAngleSmoothed ?: 0.0) + 0.2 * rawAngle
            }
            lumbarAngleSmoothed = smoothed
            val clamped = smoothed.coerceIn(-90.0, 90.0)
            currentHealthData.lumbarAngle = clamped.toInt()
        }
        freeFallDetected?.let { currentHealthData.isFreeFallDetected = it }

        // View에 업데이트 알림
        onHealthDataUpdated?.invoke(currentHealthData.copy())
    }

    /**
     * 데이터 유효성 검증
     */
    private fun isValidVitalSigns(heartRate: Int, respiratoryRate: Int, bodyTemp: Float): Boolean {
        return heartRate in 30..200 &&
                respiratoryRate in 5..60 &&
                bodyTemp in 30f..45f
    }

    private fun isValidLumbarAngle(angle: Int): Boolean {
        return angle in -180..180
    }

    fun isDangerousLumbarAngle(angle: Int): Boolean {
        return Math.abs(angle) > 60
    }

    /**
     * 서버에 헬스 데이터 저장 (PUT)
     */
    private fun saveHealthDataToServer(
        heartRate: Int? = null,
        respiratoryRate: Int? = null,
        bodyTemp: Float? = null,
        ambientTemp: Float? = null,
        lumbarAngle: Int? = null
    ) {
        try {
            healthController.saveWatchHealthData(
                heartRate = heartRate ?: currentHealthData.heartRate,
                respiratoryRate = respiratoryRate ?: currentHealthData.respiratoryRate,
                bodyTemperature = (bodyTemp ?: currentHealthData.bodyTemp).toDouble(),
                ambientTemperature = (ambientTemp ?: currentHealthData.ambientTemp).toDouble(),
                lumbarAngle = (lumbarAngle ?: currentHealthData.lumbarAngle).toDouble()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Health 저장 위임 실패", e)
            onApiError?.invoke("데이터 저장 실패: ${e.message}")
        }
    }

    /**
     * 최신 헬스 데이터 조회 (GET)
     */
    private fun fetchLatestHealthData() {
        // 코루틴 기반 컨트롤러에 위임
        healthController.loadLatestHealthData()
    }

    /**
     * 센서 추적 시작
     */
    fun startTracking() {
        // 아두이노 연결 시도
        if (!isArduinoConnected) {
            connectToArduino()
        }

        // Wear OS 데이터 수신 시작
        watchHealthDataManager.start()

        Log.d(TAG, "센서 추적 시작됨")
    }

    /**
     * 센서 추적 중지
     */
    fun stopTracking() {
        // BLE 연결 해제
        bluetoothGatt?.disconnect()

        // Wear OS 데이터 수신 중지
        watchHealthDataManager.stop()

        Log.d(TAG, "센서 추적 중지됨")
    }

    /**
     * 응급 도움 요청 처리
     */
    fun requestEmergencyHelp() {
        Log.w(TAG, "응급 도움 요청 처리됨")
        // TODO: 응급 연락처 알림, 관리자에게 알림 등
    }

    /**
     * 현재 헬스 데이터 상태 반환
     */
    fun getCurrentHealthData(): HealthDataState {
        return currentHealthData.copy()
    }

    /**
     * 아두이노 연결 상태 확인
     */
    fun isArduinoConnected(): Boolean = isArduinoConnected

    /**
     * 리소스 정리
     */
    fun cleanup() {
        bluetoothGatt?.close()
        stopBleScan()
        try { context.unregisterReceiver(wearHealthDataReceiver) } catch (_: Exception) {}
        Log.d(TAG, "Controller 리소스 정리 완료")
    }
}

/**
 * 서버 응답 데이터 모델들 - 실제 프로젝트 구조에 맞춤
 */
// 이미 model/health 패키지에 정의되어 있으므로 여기서는 import만 사용
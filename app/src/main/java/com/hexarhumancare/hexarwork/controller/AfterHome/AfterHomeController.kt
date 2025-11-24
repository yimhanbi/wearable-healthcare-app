package com.hexarhumancare.hexarwork.controller.AfterHome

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
import androidx.core.content.ContextCompat
import com.hexarhumancare.hexarwork.utils.WearableListenerService
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.utils.WatchHealthDataManager
import com.hexarhumancare.hexarwork.utils.LumbarCreateRequest
import com.hexarhumancare.hexarwork.utils.LumbarAngleItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.hexarhumancare.hexarwork.controller.UserScreen.HealthDataController
import com.hexarhumancare.hexarwork.controller.UserScreen.HealthDataControllerImpl
import com.hexarhumancare.hexarwork.model.health.HealthModelImpl
import com.hexarhumancare.hexarwork.view.UserScreen.HealthDataView
import com.hexarhumancare.hexarwork.model.health.HealthData
import com.hexarhumancare.hexarwork.model.health.RPEPredictionResponse
import java.util.UUID
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import kotlin.math.roundToInt
import org.json.JSONObject
import org.json.JSONException
 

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
        private const val UART_RX_CHAR_UUID = "6E400004-B5A3-F393-E0A9-E50E24DCCA9E"
        private const val UART_TX_CHAR_UUID = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"
        private const val DEVICE_NAME = "Nano33_UART"
        private const val FIXED_MAC_ADDRESS = "3c:70:a2:7f:55:98"  // 실제 기기 MAC으로 변경
    }


    private fun hasPermission(permission: String): Boolean {
        return ActivityCompat.checkSelfPermission(context,permission) == PackageManager.PERMISSION_GRANTED
    }

    // BLE 관련
    private lateinit var bluetoothAdapter: BluetoothAdapter
    private var bluetoothGatt: BluetoothGatt? = null
    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var isScanning = false
    private val scanTimeoutMs = 9000L
    private var isArduinoConnected = false
    private var isTracking = false
    private var isConnecting = false

    // BLE UART 스트림 버퍼 (조각 수신 대비)
    private val uartBuffer = StringBuilder()

    // UI 업데이트 쓰로틀링 (부드러운 화면 갱신)
    private var lastHealthUpdateTime = 0L
    private val HEALTH_UPDATE_THROTTLE_MS = 200L // 200ms마다만 UI 갱신 (더 부드럽게)

    // 어댑터 보장 유틸
    private fun ensureBluetoothAdapter(): Boolean {
        return try {
            if (!::bluetoothAdapter.isInitialized) {
                val manager =
                    context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                bluetoothAdapter = manager.adapter
                Log.d(TAG, "BluetoothAdapter 초기화 시도: ${bluetoothAdapter != null}")
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "BluetoothAdapter 초기화 실패: ${e.message}", e)
            false
        }
    }

    // 서비스들
    private lateinit var watchHealthDataManager: WatchHealthDataManager
    private lateinit var tokenManager: SharedPreferencesTokenManager
    private lateinit var healthController: HealthDataController

    // 현재 헬스 데이터 상태
    private var currentHealthData = HealthDataState()
    private var lumbarAngleSmoothed: Double? = null

    // 허리각도 서버 전송 관련
    private var lastLumbarSentAtMs: Long = 0L
    private val lumbarSendIntervalMs: Long = 1000L // 1초 간격
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    // RX characteristic and start trigger management
    private var rxCharacteristicRef: BluetoothGattCharacteristic? = null
    private var startCommandPending: Boolean = false
    private var startRetryCount: Int = 0
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var notifyWatchdogRunnable: Runnable? = null
    private var txCharacteristicRef: BluetoothGattCharacteristic? = null
    private var cccdAcked: Boolean = false
    private var cccdRetryCount: Int = 0
    private var cccdRetryRunnable: Runnable? = null
    private var servicesDiscovered: Boolean = false
    private var discoverRetryCount: Int = 0
    private var discoverRetryRunnable: Runnable? = null

    // View 업데이트 콜백
    var onHealthDataUpdated: ((HealthDataState) -> Unit)? = null
    var onFreeFallDetected: (() -> Unit)? = null
    var onApiError: ((String) -> Unit)? = null
    var onArduinoConnectionChanged: ((Boolean) -> Unit)? = null
    var onLumbarRawUpdated: ((Float, Boolean) -> Unit)? = null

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
            override fun showLoading() {
                Log.d(TAG, "showLoading")
            }

            override fun hideLoading() {
                Log.d(TAG, "hideLoading")
            }

            override fun showRPELoading() {
                Log.d(TAG, "showRPELoading")
            }

            override fun hideRPELoading() {
                Log.d(TAG, "hideRPELoading")
            }

            override fun clearErrors() {}
            override fun showHealthData(healthData: HealthData) {
                Log.d(TAG, "showHealthData: $healthData")
                // 서버에서 불러온 최근 데이터로 UI 갱신
                updateHealthData(
                    heartRate = healthData.heart_rate,
                    respiratoryRate = healthData.respiratory_rate,
                    bodyTemp = healthData.body_temperature.toFloat(),
                    ambientTemp = healthData.ambient_temperature.toFloat(),
                    freeFallDetected = false
                )
            }

            override fun showNoHealthData(message: String) {
                Log.w(TAG, message)
            }

            override fun updateHealthDataDisplay(healthData: HealthData) {
                // 폴링/새로고침 시점에 재표시
                updateHealthData(
                    heartRate = healthData.heart_rate,
                    respiratoryRate = healthData.respiratory_rate,
                    bodyTemp = healthData.body_temperature.toFloat(),
                    ambientTemp = healthData.ambient_temperature.toFloat(),
                    freeFallDetected = false
                )
            }

            override fun showSaveSuccess(message: String) {
                Log.d(TAG, message)
            }

            override fun showLoadSuccess() {
                Log.d(TAG, "load success")
            }

            override fun showError(message: String) {
                Log.e(TAG, message)
            }

            override fun showValidationErrors(errors: List<String>) {
                Log.w(TAG, "validation: $errors")
            }

            override fun navigateToLogin() {
                Log.w(TAG, "navigateToLogin requested")
            }

            override fun refreshData() {}
            override fun isDataVisible(): Boolean = true
            override fun getCurrentHealthData(): HealthData? = null
            override fun showRPEPrediction(predictionResponse: RPEPredictionResponse) {
                Log.d(
                    TAG,
                    "showRPEPrediction (controller stub): rpe=${predictionResponse.predicted_rpe}, conf=${predictionResponse.confidence}"
                )
            }
        }

        val healthModel = HealthModelImpl(
            NetworkUtils.getHexarWorkApiService(context, tokenManager),
            tokenManager
        )

        healthController = HealthDataControllerImpl(healthView, healthModel, tokenManager)

        watchHealthDataManager = WatchHealthDataManager(context, healthController)

        val bluetoothManager =
            context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter
    }

    private fun initBluetooth() {
        if (!ensureBluetoothAdapter()) {
            Log.e(TAG, "BluetoothAdapter 가 준비되지 않음")
            return
        }
        if (!bluetoothAdapter.isEnabled) {
            Log.w(TAG, "블루투스가 비활성화되어 있습니다.")
            return
        }
        connectToArduino()
    }

    private fun registerReceivers() {
        // Wear OS 헬스 데이터 수신 (글로벌 브로드캐스트, WearableListenerService가 송신)
        val filter = IntentFilter(WearableListenerService.ACTION_HEALTH_DATA)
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
        if (!ensureBluetoothAdapter()) {
            Log.e(TAG, "connectToArduino: BluetoothAdapter 미초기화")
            return
        }
        if (isArduinoConnected || isConnecting || bluetoothGatt != null) {
            Log.d(TAG, "이미 연결 중이거나 연결됨 - 중복 연결 방지")
            return
        }
        try {
            Log.d(TAG, "connectToArduino 호출됨: btEnabled=${bluetoothAdapter.isEnabled}")
        } catch (_: Exception) {
        }

        // 고정 MAC 우선 직결 시도 → 실패 시 스캔으로 폴백
        servicesDiscovered = false
        discoverRetryCount = 0
        try {
            val mac = FIXED_MAC_ADDRESS
            if (!mac.isNullOrBlank()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (ActivityCompat.checkSelfPermission(
                            context,
                            Manifest.permission.BLUETOOTH_CONNECT
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        Log.w(TAG, "BLUETOOTH_CONNECT 권한 없음 - 직결 생략, 스캔으로 폴백")
                    } else {
                        val remote = bluetoothAdapter.getRemoteDevice(mac)
                        Log.d(TAG, "MAC 직결 시도: $mac")
                        isConnecting = true
                        bluetoothGatt =
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                remote.connectGatt(
                                    context, /* autoConnect = */
                                    false,
                                    bluetoothGattCallback,
                                    android.bluetooth.BluetoothDevice.TRANSPORT_LE
                                )
                            } else {
                                remote.connectGatt(
                                    context, /* autoConnect = */
                                    false,
                                    bluetoothGattCallback
                                )
                            }
                        return
                    }
                } else {
                    val remote = bluetoothAdapter.getRemoteDevice(mac)
                    Log.d(TAG, "MAC 직결 시도: $mac")
                    isConnecting = true
                    bluetoothGatt =
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                            remote.connectGatt(
                                context, /* autoConnect = */
                                false,
                                bluetoothGattCallback,
                                android.bluetooth.BluetoothDevice.TRANSPORT_LE
                            )
                        } else {
                            remote.connectGatt(
                                context, /* autoConnect = */
                                false,
                                bluetoothGattCallback
                            )
                        }
                    return
                }
            }
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "잘못된 MAC 주소 형식: ${e.message} - 스캔으로 폴백")
        } catch (e: Exception) {
            Log.w(TAG, "MAC 직결 실패: ${e.message} - 스캔으로 폴백")
        }

        startBleScan()
    }

    private fun startBleScan() {
        if (isScanning) return
        if (!ensureBluetoothAdapter()) {
            Log.e(TAG, "startBleScan: BluetoothAdapter 미초기화")
            return
        }
        Log.d(TAG, "startBleScan 호출됨")
        // Android 12(S)+ 은 BLUETOOTH_SCAN, 그 이전은 ACCESS_FINE_LOCATION 필요
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_SCAN
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "BLUETOOTH_SCAN 권한이 없습니다. 스캔 불가")
                return
            }
        } else {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {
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
        // 광고에 서비스 UUID가 없을 수 있어 일반 스캔으로 직접 필터링한다(이름/UUID는 콜백에서 판정)
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        bluetoothLeScanner?.startScan(null, settings, scanCallback)
        Log.d(TAG, "BLE 스캔 시작(일반)")
        // 안전 타임아웃
        android.os.Handler(android.os.Looper.getMainLooper())
            .postDelayed({ stopBleScan() }, scanTimeoutMs)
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
            } catch (_: Exception) {
                false
            }

            Log.d(
                TAG,
                "스캔 결과: name=${name ?: "(null)"}, addr=${device.address}, uuids=${record?.serviceUuids}"
            )

            // 대상 판별: 이름 일치 OR 서비스 UUID 매칭 OR 고정 MAC 일치
            val isTarget =
                (name?.equals(DEVICE_NAME, ignoreCase = true) == true) ||
                        hasUartService ||
                        device.address.equals(FIXED_MAC_ADDRESS, ignoreCase = true)

            if (isTarget) {
                Log.d(
                    TAG,
                    "스캔 발견(대상): name=${name ?: "(null)"}, addr=${device.address}, hasUart=$hasUartService"
                )
                stopBleScan()

                // 상태 로깅 및 가드 최소화: 실제 GATT가 있을 때만 차단
                Log.d(
                    TAG,
                    "연결 플래그 상태: btGatt=${bluetoothGatt != null}, isConnecting=$isConnecting, isArduinoConnected=$isArduinoConnected"
                )
                if (bluetoothGatt != null || isArduinoConnected) {
                    Log.d(TAG, "이미 GATT 존재 또는 연결됨 - connectGatt 생략")
                    return
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (ActivityCompat.checkSelfPermission(
                            context,
                            Manifest.permission.BLUETOOTH_CONNECT
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        Log.w(TAG, "BLUETOOTH_CONNECT 권한이 없습니다. 연결 불가")
                        return
                    }
                }
                // 연결 시도
                isConnecting = true
                bluetoothGatt =
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        device.connectGatt(
                            context, /* autoConnect = */
                            false,
                            bluetoothGattCallback,
                            android.bluetooth.BluetoothDevice.TRANSPORT_LE
                        )
                    } else {
                        device.connectGatt(
                            context, /* autoConnect = */
                            false,
                            bluetoothGattCallback
                        )
                    }
                Log.d(TAG, "connectGatt 호출(스캔): device=${device.address}")
            } else {
                Log.v(TAG, "스캔 무시: name=${name ?: "(null)"}, addr=${device.address}")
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
            Log.d(
                TAG,
                "onConnectionStateChange: status=$status, newState=$newState, device=${gatt.device?.address}"
            )
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "아두이노 연결 성공")
                    isArduinoConnected = true
                    isConnecting = false
                    servicesDiscovered = false
                    discoverRetryCount = 0
                    onArduinoConnectionChanged?.invoke(true)
                    try {
                        // 연결 품질/MTU 향상
                        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                        gatt.requestMtu(512)
                    } catch (_: Exception) {
                    }
                    gatt.discoverServices()
                    // 디스커버리 폴백: 1000ms 간격 최대 3회 재시도
                    discoverRetryRunnable?.let { mainHandler.removeCallbacks(it) }
                    discoverRetryRunnable = Runnable {
                        if (servicesDiscovered) return@Runnable
                        if (discoverRetryCount >= 3) {
                            Log.w(TAG, "discoverServices 재시도 중단(최대 횟수 도달)")
                            return@Runnable
                        }
                        discoverRetryCount += 1
                        Log.w(TAG, "discoverServices 폴백 실행(${discoverRetryCount})")
                        try {
                            gatt.discoverServices()
                        } catch (_: Exception) {
                        }
                        mainHandler.postDelayed(discoverRetryRunnable!!, 1000)
                    }
                    mainHandler.postDelayed(discoverRetryRunnable!!, 1000)
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.d(TAG, "아두이노 연결 해제")
                    isArduinoConnected = false
                    isConnecting = false
                    servicesDiscovered = false
                    discoverRetryRunnable?.let { mainHandler.removeCallbacks(it) }
                    discoverRetryCount = 0
                    onArduinoConnectionChanged?.invoke(false)
                    try {
                        gatt.close()
                    } catch (_: Exception) {
                    }
                    // status 257/133 등 오류 상태에서는 스캔 기반으로 재탐색 후 연결
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        if (isTracking) {
                            Log.d(TAG, "재연결 시도(스캔 기반)")
                            startBleScan()
                            isConnecting = true
                        }
                    }, 1500)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            Log.d(TAG, "onServicesDiscovered: status=$status")
            servicesDiscovered = (status == BluetoothGatt.GATT_SUCCESS)
            if (servicesDiscovered) {
                discoverRetryRunnable?.let { mainHandler.removeCallbacks(it) }
                discoverRetryCount = 0
            }
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val service = gatt.getService(UUID.fromString(UART_SERVICE_UUID))
                val txCharacteristic =
                    service?.getCharacteristic(UUID.fromString(UART_TX_CHAR_UUID))
                val rxCharacteristic =
                    service?.getCharacteristic(UUID.fromString(UART_RX_CHAR_UUID))
                if (service == null) {
                    Log.w(TAG, "UART 서비스(UUID=$UART_SERVICE_UUID)를 찾지 못했습니다.")
                } else {
                    Log.d(TAG, "UART 서비스 발견")
                }
                if (txCharacteristic == null) {
                    Log.w(TAG, "TX 캐릭터리스틱(UUID=$UART_TX_CHAR_UUID)을 찾지 못했습니다.")
                } else {
                    Log.d(TAG, "TX 캐릭터리스틱 발견")
                }
                if (txCharacteristic != null) {
                    // 아두이노로부터 데이터 수신 활성화
                    val notifyOk = gatt.setCharacteristicNotification(txCharacteristic, true)
                    Log.d(TAG, "Notify 등록 호출 결과: $notifyOk")
                    val descriptor = txCharacteristic.getDescriptor(
                        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                    )
                    if (descriptor == null) {
                        Log.w(TAG, "CCCD 디스크립터를 찾지 못했습니다.")
                    } else {
                        // NOTIFY/INDICATE 지원 여부에 따라 적절한 CCCD 값 설정
                        val props = txCharacteristic.properties
                        val supportsIndicate =
                            (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                        descriptor.value =
                            if (supportsIndicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        // CCCD enable 시도 및 재시도 준비 (일부 기기에서 약간의 지연 필요)
                        cccdAcked = false
                        cccdRetryCount = 0
                        mainHandler.postDelayed({
                            try {
                                val startOk = gatt.writeDescriptor(descriptor)
                                Log.d(TAG, "CCCD 쓰기 요청 전송(지연): $startOk")
                                // 콜백 미수신 방지용 재시도 타이머 가동
                                scheduleCccdRetry(gatt)
                            } catch (e: Exception) {
                                Log.e(TAG, "CCCD 초기 쓰기 오류: ${e.message}")
                            }
                        }, 250)
                    }
                    Log.d(TAG, "아두이노 데이터 수신 준비 완료")
                }
                // RX 캐릭터리스틱 보관
                rxCharacteristicRef = rxCharacteristic
                startCommandPending = true
                txCharacteristicRef = txCharacteristic
                if (rxCharacteristic == null) {
                    Log.w(TAG, "RX 캐릭터리스틱(UUID=$UART_RX_CHAR_UUID)을 찾지 못했습니다.")
                }
                // Notify 폴백 워치독: 일정 시간 내 Notify 미수신 시 START 전송 시도
                notifyWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                notifyWatchdogRunnable = Runnable {
                    if (startCommandPending) {
                        Log.w(TAG, "Notify 미수신 - START 전송 폴백 실행")
                        trySendStartCommand(gatt)
                    }
                }
                mainHandler.postDelayed(notifyWatchdogRunnable!!, 1500)
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            Log.d(TAG, "MTU 변경: mtu=$mtu status=$status")
            if (!servicesDiscovered) {
                Log.d(TAG, "MTU 이후 discoverServices 재시도")
                try {
                    gatt.discoverServices()
                } catch (_: Exception) {
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            // 아두이노에서 전송한 데이터는 조각으로 도착할 수 있으므로 라인 단위로 조립
            val rawBytes = characteristic.value
            var chunk = String(rawBytes, Charsets.UTF_8)
            val hex = rawBytes.joinToString(" ") { String.format("%02X", it) }
            Log.d(TAG, "CharacteristicChanged: len=${rawBytes.size}, hex=$hex, text='$chunk'")
            // Notify 수신됨 → START 폴백 중단
            startCommandPending = false
            notifyWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
            if (chunk.isEmpty()) return

            // CRLF 호환: \r 을 \n 으로 통일
            chunk = chunk.replace('\r', '\n')
            uartBuffer.append(chunk)

            var newlineIndex = uartBuffer.indexOf("\n")
            while (newlineIndex >= 0) {
                val line = uartBuffer.substring(0, newlineIndex)
                uartBuffer.delete(0, newlineIndex + 1)
                parseArduinoData(line)
                newlineIndex = uartBuffer.indexOf("\n")
            }

            // 개행 없이 JSON 블록만 도착하는 경우 처리 (예: { ... })
            if (uartBuffer.isNotEmpty()) {
                val buf = uartBuffer.toString()
                val hasJson = buf.indexOf('{') >= 0 && buf.lastIndexOf('}') > buf.indexOf('{')
                if (hasJson) {
                    parseArduinoData(buf)
                    uartBuffer.clear()
                }
            }
        }


        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            Log.d(TAG, "CCCD 쓰기 완료: status=$status uuid=${descriptor.uuid}")
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.w(TAG, "CCCD 쓰기 실패: $status")
            }
            // CCCD 설정 직후 START 폴백 1차 시도 (자동 스트리밍 미동작 대비)
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "CCCD 설정 완료 - START 폴백 즉시 시도")
                trySendStartCommand(gatt)
                // 재시도 중지
                cccdAcked = true
                cccdRetryRunnable?.let { mainHandler.removeCallbacks(it) }
            } else {
                // 실패 시 500ms 후 DISABLE→ENABLE 재시도 1회 추가
                mainHandler.postDelayed({
                    val tx = txCharacteristicRef ?: return@postDelayed
                    val cccd =
                        tx.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                            ?: return@postDelayed
                    try {
                        cccd.value = BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                        val w1 = gatt.writeDescriptor(cccd)
                        Log.w(TAG, "CCCD 즉시 재시도(DISABLE): $w1")
                        mainHandler.postDelayed({
                            val supportsIndicate =
                                (tx.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                            cccd.value =
                                if (supportsIndicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            val w2 = gatt.writeDescriptor(cccd)
                            Log.w(TAG, "CCCD 즉시 재시도(ENABLE): $w2")
                        }, 200)
                    } catch (_: Exception) {
                    }
                }, 500)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            Log.d(
                TAG,
                "CharacteristicWrite: uuid=${characteristic.uuid} status=$status len=${characteristic.value?.size ?: 0}"
            )
        }
    }

    private fun scheduleCccdRetry(gatt: BluetoothGatt) {
        cccdRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        cccdRetryRunnable = Runnable {
            if (cccdAcked) return@Runnable
            if (cccdRetryCount >= 3) {
                Log.w(TAG, "CCCD 재시도 중단(최대 횟수 도달)")
                return@Runnable
            }
            val txChar = txCharacteristicRef
            if (txChar == null) {
                Log.w(TAG, "CCCD 재시도 실패: txCharacteristic 없음")
                return@Runnable
            }
            val cccd = txChar.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
            if (cccd == null) {
                Log.w(TAG, "CCCD 재시도 실패: 디스크립터 없음")
                return@Runnable
            }
            cccdRetryCount += 1
            try {
                // 일단 비활성 → 재활성
                cccd.value = BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                val w1 = gatt.writeDescriptor(cccd)
                Log.w(TAG, "CCCD 재시도(${cccdRetryCount}) 비활성 요청: $w1")
                mainHandler.postDelayed({
                    val props = txChar.properties
                    val supportsIndicate =
                        (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                    cccd.value =
                        if (supportsIndicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    val w2 = gatt.writeDescriptor(cccd)
                    Log.w(TAG, "CCCD 재시도(${cccdRetryCount}) 활성 요청: $w2")
                    // 다음 확인 타이머
                    scheduleCccdRetry(gatt)
                }, 150)
            } catch (e: Exception) {
                Log.e(TAG, "CCCD 재시도 예외: ${e.message}", e)
            }
        }
        mainHandler.postDelayed(cccdRetryRunnable!!, 800)
    }

    private fun trySendStartCommand(gatt: BluetoothGatt) {
        val rx = rxCharacteristicRef
        if (rx == null) {
            Log.w(TAG, "START 전송 불가: RX characteristic 없음")
            startCommandPending = false
            return
        }
        try {
            val data = "START".toByteArray(Charsets.UTF_8)
            val props = rx.properties

            Log.d(TAG, "RX properties: 0x${Integer.toHexString(props)}")

            var sent = false
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                // API 33+: Int status 반환
                val statusNoResp = gatt.writeCharacteristic(
                    rx,
                    data,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                )
                sent = (statusNoResp == android.bluetooth.BluetoothStatusCodes.SUCCESS)
                Log.d(TAG, "RX 시작 명령 전송(API33, NO_RESPONSE): $sent (status=$statusNoResp)")
                if (!sent) {
                    val statusDef = gatt.writeCharacteristic(
                        rx,
                        data,
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    )
                    sent = (statusDef == android.bluetooth.BluetoothStatusCodes.SUCCESS)
                    Log.d(TAG, "RX 시작 명령 전송(API33, DEFAULT): $sent (status=$statusDef)")
                }
            } else {
                // 하위 버전은 구식 API 사용
                rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                rx.value = data
                sent = gatt.writeCharacteristic(rx)
                Log.d(TAG, "H RX 시작 명령 전송(LEGACY, NO_RESPONSE): $sent")
                if (!sent) {
                    rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    rx.value = data
                    sent = gatt.writeCharacteristic(rx)
                    Log.d(TAG, "H RX 시작 명령 전송(LEGACY, DEFAULT): $sent")
                }
            }

            if (!sent && startRetryCount < 10) {
                startRetryCount += 1
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    trySendStartCommand(gatt)
                }, 250)
                return
            }
            startRetryCount = 0
            startCommandPending = !sent
        } catch (e: Exception) {
            Log.e(TAG, "START 전송 중 예외: ${e.message}")
        }
    }

    //아두이노에서 수신 받은 데이터 파싱
    private fun parseArduinoData(data: String) {
        if (data.isBlank()) return
        try {
            var lumbarAngle = 0
            var lumbarAngleFloat: Float? = null
            var lbAngleFloat: Float? = null
            var freeFallFlag = false
            Log.d(TAG, "[BLE 수신] 원본 데이터: $data")

            // 원본 데이터를 그대로 브로드캐스트 (모든 필드 포함)
            broadcastOriginalArduinoData(data)

            // 0) 파이프 구분 포맷 우선 파싱
            run {
                if (data.contains('|') && data.contains(':')) {
                    val parts = data.split('|').filter { it.isNotBlank() }
                    val dataMap = mutableMapOf<String, String>()
                    for (part in parts) {
                        val idx = part.indexOf(':')
                        if (idx > 0 && idx < part.length - 1) {
                            val key = part.substring(0, idx).trim()
                            val value = part.substring(idx + 1).trim()
                            if (key.isNotEmpty()) dataMap[key] = value
                        }
                    }

                    // angle 키 탐색 (우선순위: angle, LumbarAngle, LumbarFEAng)
                    val angleStr = dataMap.entries.firstOrNull {
                        it.key.equals("angle", true) || it.key.equals(
                            "LumbarAngle",
                            true
                        ) || it.key.equals("LumbarFEAng", true) || it.key.equals("feAngle", true)
                    }?.value
                    angleStr?.toFloatOrNull()?.let {
                        lumbarAngleFloat = it
                        lumbarAngle = it.roundToInt()
                    }

                    // lbAngle 키 탐색 (LumbarLBAng, lbAngle)
                    val lbAngleStr = dataMap.entries.firstOrNull {
                        it.key.equals("lbAngle", true) || it.key.equals(
                            "LumbarLBAng",
                            true
                        ) || it.key.equals("LBAng", true)
                    }?.value
                    lbAngleStr?.toFloatOrNull()?.let {
                        lbAngleFloat = it
                        Log.d(
                            TAG,
                            "[lbAngle 파싱] 파이프 형식: key=${
                                dataMap.entries.firstOrNull {
                                    it.key.equals(
                                        "lbAngle",
                                        true
                                    ) || it.key.equals(
                                        "LumbarLBAng",
                                        true
                                    ) || it.key.equals("LBAng", true)
                                }?.key
                            }, value=$lbAngleStr → lbAngle=$it"
                        )
                    }

                    // 낙상 플래그 탐색 (fall, freeFall, freeFallFlag)
                    val fallStr = dataMap.entries.firstOrNull {
                        it.key.equals("fall", true) || it.key.equals(
                            "freeFall",
                            true
                        ) || it.key.equals("freeFallFlag", true)
                    }?.value
                    if (fallStr != null) {
                        val beforeFlag = freeFallFlag
                        freeFallFlag = when (fallStr.trim()) {
                            "1" -> true
                            "0" -> false
                            else -> fallStr.equals("true", true)
                        }
                        Log.d(
                            TAG,
                            "[낙상플래그 파싱] 파이프 형식: key=${
                                dataMap.entries.firstOrNull {
                                    it.key.equals(
                                        "fall",
                                        true
                                    ) || it.key.equals(
                                        "freeFall",
                                        true
                                    ) || it.key.equals("freeFallFlag", true)
                                }?.key
                            }, value=$fallStr → freeFallFlag=$freeFallFlag (변경: ${beforeFlag != freeFallFlag})"
                        )
                    } else {
                        Log.d(
                            TAG,
                            "[낙상플래그 파싱] 파이프 형식: fall/freeFall/freeFallFlag 키를 찾지 못함. 사용 가능한 키: ${
                                dataMap.keys.joinToString(", ")
                            }"
                        )
                    }

                    // elapse 로그 참고용
                    dataMap.entries.firstOrNull {
                        it.key.equals(
                            "elapsed",
                            true
                        )
                    }?.value?.toLongOrNull()?.let { elapsedMs ->
                        Log.v(TAG, "pipe-parse: elapsed=${elapsedMs} ms")
                    }
                }
            }

            // 텍스트 키-값 정규식 파싱 (파이프 파싱 실패 시)
            if (lumbarAngleFloat == null) {
                val angleMatch =
                    Regex("(?i)(?:Lumbar(?:FE)?Ang(?:le)?|angle|feAngle)\\s*[:=]\\s*([+-]?\\d+(?:\\.\\d+)?)").find(
                        data
                    )
                if (angleMatch != null) {
                    lumbarAngleFloat = angleMatch.groupValues[1].toFloatOrNull()
                    lumbarAngle = ((lumbarAngleFloat ?: 0f)).roundToInt()
                }
            }

            // lbAngle 정규식 파싱
            if (lbAngleFloat == null) {
                val lbAngleMatch =
                    Regex("(?i)(?:LumbarLBAng|lbAngle|LBAng)\\s*[:=]\\s*([+-]?\\d+(?:\\.\\d+)?)").find(
                        data
                    )
                if (lbAngleMatch != null) {
                    lbAngleFloat = lbAngleMatch.groupValues[1].toFloatOrNull()
                    Log.d(TAG, "[lbAngle 파싱] 정규식: 매칭=${lbAngleMatch.value} → lbAngle=$lbAngleFloat")
                }
            }

            // 낙상 플래그 정규식 파싱
            val beforeFlag = freeFallFlag
            val freeFallMatch = Regex("(?i)free\\s*fall(?:Flag)?\\s*[:=]\\s*([01])").find(data)
            if (freeFallMatch != null) {
                freeFallFlag = freeFallMatch.groupValues[1] == "1"
                Log.d(
                    TAG,
                    "[낙상플래그 파싱] 정규식: 매칭=${freeFallMatch.value} → freeFallFlag=$freeFallFlag (변경: ${beforeFlag != freeFallFlag})"
                )
            } else {
                Log.d(TAG, "[낙상플래그 파싱] 정규식: freeFall(?:Flag)? 패턴을 찾지 못함")
            }

            // JSON 폴백
            if (lumbarAngleFloat == null) {
                try {
                    val start = data.indexOf('{')
                    val end = data.lastIndexOf('}')
                    if (start >= 0 && end > start) {
                        val jsonText = data.substring(start, end + 1)
                        val obj = JSONObject(jsonText)
                        if (obj.has("LumbarFEAng")) {
                            lumbarAngleFloat = obj.optDouble("LumbarFEAng").toFloat()
                            lumbarAngle = ((lumbarAngleFloat ?: 0f)).roundToInt()
                        } else if (obj.has("LumbarAngle")) {
                            lumbarAngleFloat = obj.optDouble("LumbarAngle").toFloat()
                            lumbarAngle = ((lumbarAngleFloat ?: 0f)).roundToInt()
                        } else if (obj.has("angle")) {
                            lumbarAngleFloat = obj.optDouble("angle").toFloat()
                            lumbarAngle = ((lumbarAngleFloat ?: 0f)).roundToInt()
                        } else if (obj.has("feAngle")) {
                            lumbarAngleFloat = obj.optDouble("feAngle").toFloat()
                            lumbarAngle = ((lumbarAngleFloat ?: 0f)).roundToInt()
                        }

                        // lbAngle JSON 파싱
                        if (obj.has("LumbarLBAng")) {
                            lbAngleFloat = obj.optDouble("LumbarLBAng").toFloat()
                            Log.d(
                                TAG,
                                "[lbAngle 파싱] JSON: LumbarLBAng=${obj.optDouble("LumbarLBAng")} → lbAngle=$lbAngleFloat"
                            )
                        } else if (obj.has("lbAngle")) {
                            lbAngleFloat = obj.optDouble("lbAngle").toFloat()
                            Log.d(
                                TAG,
                                "[lbAngle 파싱] JSON: lbAngle=${obj.optDouble("lbAngle")} → lbAngle=$lbAngleFloat"
                            )
                        }
                        val beforeFlag = freeFallFlag
                        if (obj.has("freeFallFlag")) {
                            freeFallFlag = obj.optInt("freeFallFlag", 0) == 1
                            Log.d(
                                TAG,
                                "[낙상플래그 파싱] JSON: freeFallFlag=${
                                    obj.optInt(
                                        "freeFallFlag",
                                        0
                                    )
                                } → freeFallFlag=$freeFallFlag (변경: ${beforeFlag != freeFallFlag})"
                            )
                        } else if (obj.has("freeFall")) {
                            val v = obj.opt("freeFall")
                            freeFallFlag = when (v) {
                                is Number -> v.toInt() == 1
                                is Boolean -> v
                                is String -> v.trim().equals("1", true) || v.trim()
                                    .equals("true", true)

                                else -> false
                            }
                            Log.d(
                                TAG,
                                "[낙상플래그 파싱] JSON: freeFall=$v → freeFallFlag=$freeFallFlag (변경: ${beforeFlag != freeFallFlag})"
                            )
                        } else {
                            Log.d(
                                TAG,
                                "[낙상플래그 파싱] JSON: freeFallFlag/freeFall 키 없음. 사용 가능한 키: ${
                                    obj.keys().asSequence().joinToString(", ")
                                }"
                            )
                        }
                    }
                } catch (_: JSONException) {
                }
            }

            if (lumbarAngleFloat != null) {
                Log.d(
                    TAG,
                    "파싱된 허리각: fe=$lumbarAngle (raw=${lumbarAngleFloat}), lb=${lbAngleFloat ?: 0f}, 낙상플래그=$freeFallFlag"
                )
            } else {
                Log.w(TAG, "허리각 값을 파싱하지 못했습니다. 낙상플래그=$freeFallFlag")
            }

            // 낙상 플래그는 각도 유효성과 무관하게 우선 처리
            if (freeFallFlag) {
                try {
                    onFreeFallDetected?.invoke()
                } catch (_: Exception) {
                }
                // 각도가 유효하지 않더라도 낙상 신호 전달을 보장하기 위한 경량 브로드캐스트
                try {
                    val intent = Intent(WearableListenerService.ACTION_ARDUINO_LUMBAR).apply {
                        setPackage(context.packageName)
                        putExtra("freeFallDetected", true)
                    }
                    context.sendBroadcast(intent)
                } catch (_: Exception) {
                }
            }

            // 데이터 검증 및 반영 (각도 관련 업데이트/전송은 유효 각도일 때만)
            if (isValidLumbarAngle(lumbarAngle)) {
                updateHealthData(
                    lumbarAngle = lumbarAngle,
                    freeFallDetected = freeFallFlag
                )
                saveHealthDataToServer(lumbarAngle = lumbarAngle)

                // 허리각도 서버 전송 (1초 간격 제한)
                lumbarAngleFloat?.let { feAngle ->
                    trySendLumbarToServer(feAngle, lbAngleFloat ?: 0f, freeFallFlag)
                }

                // UI에 소수 포함 허리각 브로드캐스트 + 직접 콜백
                try {
                    lumbarAngleFloat?.let { angleF ->
                        onLumbarRawUpdated?.invoke(angleF, freeFallFlag)
                        // 허리각 브로드캐스트는 전용 액션으로 분리 (원본 데이터 포함)
                        val intent = Intent(WearableListenerService.ACTION_ARDUINO_LUMBAR).apply {
                            setPackage(context.packageName)
                            putExtra(WearableListenerService.EXTRA_LUMBAR, angleF)
                            putExtra("freeFallDetected", freeFallFlag)
                            putExtra("originalData", data) // 원본 아두이노 데이터 전달
                            Log.d(TAG, "브로드캐스트 전송: originalData=$data")
                        }
                        context.sendBroadcast(intent)
                    }
                } catch (_: Exception) {
                }

                Log.d(
                    TAG,
                    "아두이노 데이터 처리 완료: Angle=$lumbarAngle (raw=${lumbarAngleFloat}), FreeFall=$freeFallFlag"
                )
            } else {
                Log.w(TAG, "유효하지 않은 허리각 값: $lumbarAngle (raw=${lumbarAngleFloat})")
            }
        } catch (e: Exception) {
            Log.e(TAG, "아두이노 데이터 파싱 오류: $data", e)
        }
    }

    /**
     * 아두이노 원본 데이터를 그대로 브로드캐스트
     */
    private fun broadcastOriginalArduinoData(originalData: String) {
        try {
            Log.d(TAG, "원본 아두이노 데이터 브로드캐스트: $originalData")

            val intent = Intent(WearableListenerService.ACTION_ARDUINO_LUMBAR).apply {
                setPackage(context.packageName)
                putExtra("originalData", originalData)
                putExtra("isOriginalData", true)
            }
            context.sendBroadcast(intent)
        } catch (e: Exception) {
            Log.e(TAG, "원본 데이터 브로드캐스트 실패: ${e.message}")
        }
    }

    /**
     * Wear OS 생체신호 데이터 처리
     */
    private val wearHealthDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != WearableListenerService.ACTION_HEALTH_DATA) return
            val heartRate = intent.getIntExtra(WearableListenerService.EXTRA_HR, 0)
            val respiratoryRate = intent.getIntExtra(WearableListenerService.EXTRA_RR, 0)
            val bodyTemp = intent.getFloatExtra(WearableListenerService.EXTRA_OBJ_TEMP, 0f)
            val ambientTemp = intent.getFloatExtra(WearableListenerService.EXTRA_AMB_TEMP, 0f)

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
        // 쓰로틀링 체크 (UI 부드러움을 위해)
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastHealthUpdateTime < HEALTH_UPDATE_THROTTLE_MS) {
            Log.v(
                TAG,
                "UI 업데이트 쓰로틀링: ${currentTime - lastHealthUpdateTime}ms < ${HEALTH_UPDATE_THROTTLE_MS}ms"
            )
            return
        }
        lastHealthUpdateTime = currentTime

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
            val clamped = smoothed.coerceIn(-180.0, 180.0)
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
        return Math.abs(angle) > 100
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
//            healthController.saveWatchHealthData(
//                heartRate = heartRate ?: currentHealthData.heartRate,
//                respiratoryRate = respiratoryRate ?: currentHealthData.respiratoryRate,
//                bodyTemperature = (bodyTemp ?: currentHealthData.bodyTemp).toDouble(),
//                ambientTemperature = (ambientTemp ?: currentHealthData.ambientTemp).toDouble(),
//                rpe = null
//            )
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
     * 허리각도 서버 전송 (1초 간격 제한)
     */
    private fun trySendLumbarToServer(feAngle: Float, lbAngle: Float, fall: Boolean) {
        val now: Long = System.currentTimeMillis()
        val elapsed: Long = now - lastLumbarSentAtMs
        if (elapsed < lumbarSendIntervalMs) {
            Log.v(TAG, "[허리각도 서버 전송] 스킵: ${elapsed}ms < ${lumbarSendIntervalMs}ms (최소 간격)")
            return
        }

        coroutineScope.launch {
            try {
                val accessToken = tokenManager.getAccessToken()
                if (accessToken.isNullOrEmpty()) {
                    Log.w(TAG, "[허리각도 서버 전송] AccessToken 없음 - 업로드 스킵")
                    return@launch
                }

                val api = NetworkUtils.getHexarWorkApiService(context)
                val angleItem = LumbarAngleItem(
                    fe = feAngle.toDouble(),
                    lb = lbAngle.toDouble(),
                    fall = fall
                )
                val request = LumbarCreateRequest(
                    angles = listOf(angleItem)
                )
                val res = api.createLumbarData("Bearer $accessToken", request)
                if (res.isSuccessful) {
                    lastLumbarSentAtMs = now
                    Log.d(TAG, "[허리각도 서버 전송] 성공: fe=$feAngle, lb=$lbAngle, fall=$fall")
                } else {
                    Log.w(TAG, "[허리각도 서버 전송] 실패: code=${res.code()}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "[허리각도 서버 전송] 오류: ${e.message}", e)
            }
        }
    }

    /**
     * 센서 추적 시작
     */
    fun startTracking() {
        isTracking = true
        Log.d(TAG, "StartTracking 실행됨")

        // 필요한 서비스들이 초기화되지 않았다면 즉시 초기화
        if (!::tokenManager.isInitialized || !::healthController.isInitialized || !::watchHealthDataManager.isInitialized) {
            Log.w(TAG, "서비스 미초기화 감지 - initialize() 수행")
            initialize()
        }

        // 아두이노 연결 시도
        if (!isArduinoConnected) {
            connectToArduino()
        }



        // Wear OS 데이터 수신 시작 (안전 가드)
        try {
            if (::watchHealthDataManager.isInitialized) {
                watchHealthDataManager.start()
            } else {
                Log.e(TAG, "watchHealthDataManager 미초기화 - 시작 불가")
            }
        } catch (e: Exception) {
            Log.e(TAG, "watchHealthDataManager 시작 실패: ${e.message}", e)
        }

        Log.d(TAG, "센서 추적 시작됨")
    }

    /**
     * 센서 추적 중지
     */
    fun stopTracking() {
        isTracking = false
        // BLE 연결 해제
        bluetoothGatt?.disconnect()

        // Wear OS 데이터 수신 중지 (안전 가드)
        try {
            if (::watchHealthDataManager.isInitialized) {
                watchHealthDataManager.stop()
            }
        } catch (e: Exception) {
            Log.e(TAG, "watchHealthDataManager 중지 실패: ${e.message}", e)
        }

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
        try {
            context.unregisterReceiver(wearHealthDataReceiver)
        } catch (_: Exception) {
        }
        Log.d(TAG, "Controller 리소스 정리 완료")
    }

    fun sendToArduino(text: String) {
        // 0. 함수 진입 로그
        Log.d(TAG, "[TX] sendToArduino() called text='$text'")

        // 1. 권한 체크 (S 이상)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val perm = ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            if (perm != PackageManager.PERMISSION_GRANTED) {
                Log.e(TAG, "[TX] BLUETOOTH_CONNECT 권한 없음 → 전송 중단")
                return
            } else {
                Log.d(TAG, "[TX] BLUETOOTH_CONNECT 권한 OK")
            }
        }

        // 2. GATT 존재 여부
        val gatt = bluetoothGatt ?: run {
            Log.e(TAG, "[TX] bluetoothGatt == null → 아직 연결 안 됨")
            return
        }

        // 3. RX characteristic 존재 여부
        val rx = rxCharacteristicRef ?: run {
            Log.e(TAG, "[TX] rxCharacteristicRef == null → onServicesDiscovered에서 못 찾음")
            return
        }

        val data = text.toByteArray(Charsets.UTF_8)
        Log.d(
            TAG,
            "[TX] write 시도: uuid=${rx.uuid}, len=${data.size}, text='$text'"
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // API 33+
                val status = gatt.writeCharacteristic(
                    rx,
                    data,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                )
                Log.d(TAG, "[TX] writeCharacteristic(API33) status=$status")
            } else {
                // legacy
                rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                rx.value = data
                val ok = gatt.writeCharacteristic(rx)
                Log.d(TAG, "[TX] writeCharacteristic(LEGACY) result=$ok")
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "[TX] SecurityException (권한 문제)", se)
        } catch (e: Exception) {
            Log.e(TAG, "[TX] 예외 발생: ${e.message}", e)
        }
    }
}

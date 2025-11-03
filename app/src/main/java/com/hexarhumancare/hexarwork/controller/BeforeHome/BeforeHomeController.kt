package com.hexarhumancare.hexarwork.controller.BeforeHome

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.hexarhumancare.hexarwork.model.health.SensorData
import com.hexarhumancare.hexarwork.utils.CsvExporter
import com.hexarhumancare.hexarwork.utils.NavigationUtils
import com.hexarhumancare.hexarwork.view.QRScan.QRScanActivity
import kotlinx.coroutines.*
import java.util.*
import java.text.SimpleDateFormat
import java.io.File
import android.content.Intent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.utils.NetworkUtils

class BeforeHomeController(private val context: Context) {

    private val TAG = "BeforeHomeController"

    // CSV 내보내기 유틸리티 (Samsung Sensor Data 폴더에 저장)
    private val csvExporter = CsvExporter(context, "Samsung Sensor Data")
    
    // 센서 데이터 수집 관련 변수들
    private var isCollecting = false
    private val sensorDataList = mutableListOf<SensorData>()
    private var dataCollectionJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // BLE 스캔 루프
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var isScanning: Boolean = false
    private var bleLoopJob: Job? = null
    private val scanTimeoutMs: Long = 9000L
    private val loopIntervalMs: Long = 10000L

    // 타겟 식별 기준 (AfterHomeController와 동일 기준 사용)
    private val UART_SERVICE_UUID = java.util.UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
   // private val DEVICE_NAME = "Nano33_UART"
   // private val FIXED_MAC_ADDRESS = "3c:70:a2:7f:55:98"

    // 서버에서 조회한 등록된 기기의 UUID (액세스 토큰 기반)
    private var registeredDeviceUuid: String? = null
    private val tokenManager: SharedPreferencesTokenManager = SharedPreferencesTokenManager(context)

    companion object {
        // Button click messages
        const val MSG_QR_SCAN_CLICKED = "QR 스캔하고 연동하기 클릭"
        const val MSG_QR_SCAN_NAVIGATION = "QR 스캔 화면으로 이동"
        const val MSG_HEXAR_HUMANCARE_CLICKED = "Hexar Humancare 클릭"
        const val MSG_CSV_EXPORT_SUCCESS = "CSV 파일 저장 완료"
        const val MSG_CSV_EXPORT_FAILED = "CSV 파일 저장 실패"
        const val MSG_DATA_COLLECTION_STARTED = "센서 데이터 수집이 시작되었습니다"
        const val MSG_DATA_COLLECTION_STOPPED = "센서 데이터 수집이 중단되었습니다"
        const val MSG_ALREADY_COLLECTING = "이미 데이터 수집 중입니다"
        const val MSG_NOT_COLLECTING = "데이터 수집이 진행 중이 아닙니다"
    }

    /**
     * QR 스캔 버튼 클릭 처리
     */
    fun handleQrScanClick() {
        Log.d(TAG, MSG_QR_SCAN_CLICKED)
        navigateToQrScan()
    }

    /**
     * BLE 스캔 루프 시작 (10초 주기, 각 스캔 9초 타임아웃)
     */
    fun startBleScanLoop() {
        if (bleLoopJob != null) return
        ensureBluetooth()
        bleLoopJob = coroutineScope.launch {
            // 스캔 루프 시작 전에 등록된 기기의 UUID를 서버에서 조회
            loadRegisteredDeviceUuid()
            try {
                while (isActive) {
                    startBleScan()
                    delay(scanTimeoutMs)
                    stopBleScan()
                    delay(loopIntervalMs - scanTimeoutMs)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                Log.d(TAG, "BLE 스캔 루프가 취소되었습니다")
                // 정상 취소 플로우: 추가 처리 없음
            } catch (e: Exception) {
                Log.e(TAG, "BLE 스캔 루프 오류: ${e.message}")
                delay(loopIntervalMs)
            }
        }
        Log.d(TAG, "BLE 스캔 루프 시작")
    }

    fun stopBleScanLoop() {
        bleLoopJob?.cancel()
        bleLoopJob = null
        stopBleScan()
        Log.d(TAG, "BLE 스캔 루프 중지")
    }

    private fun ensureBluetooth() {
        if (bluetoothAdapter == null) {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bluetoothAdapter = manager.adapter
        }
        if (bluetoothLeScanner == null) {
            bluetoothLeScanner = bluetoothAdapter?.bluetoothLeScanner
        }
    }

    private fun startBleScan() {
        if (isScanning) return
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            Log.w(TAG, "블루투스 비활성화 상태")
            return
        }
        Log.d(TAG, "스캔 준비 상태: registeredDeviceUuid=${registeredDeviceUuid}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "BLUETOOTH_SCAN 권한 없음")
                return
            }
        } else {
            if (ActivityCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "ACCESS_FINE_LOCATION 권한 없음")
                return
            }
        }
        val scanner = bluetoothLeScanner ?: run {
            Log.w(TAG, "BluetoothLeScanner null")
            return
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        isScanning = true
        scanner.startScan(null, settings, scanCallback)
        Log.d(TAG, "BLE 스캔 시작")
    }

    private fun stopBleScan() {
        if (!isScanning) return
        try {
            bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {}
        isScanning = false
        Log.d(TAG, "BLE 스캔 중지")
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = device.name
            val record = result.scanRecord
            val hasUart = try {
                record?.serviceUuids?.any { it?.uuid == UART_SERVICE_UUID } == true
            } catch (_: Exception) { false }

            val targetUuid = registeredDeviceUuid
            val isMacLike = !targetUuid.isNullOrBlank() && targetUuid.length >= 12 && targetUuid.contains(":")
            val matchesRegisteredUuid = if (!targetUuid.isNullOrBlank()) {
                if (isMacLike) {
                    // 서버가 MAC 형태로 내려줄 경우 BLE 기기의 address와 비교
                    device.address.equals(targetUuid, ignoreCase = true)
                } else {
                    // 이름에 UUID가 포함되거나 동일한 경우 매칭 (디바이스 펌웨어 명명 규칙에 의존)
                    name?.contains(targetUuid, ignoreCase = true) == true || name?.equals(targetUuid, ignoreCase = true) == true
                }
            } else {
                false
            }

            // 매칭 기준: 등록된 UUID만 사용
            val isTarget = matchesRegisteredUuid

            // 부가 진단 로그: RSSI, 서비스 UUID 목록, 제조사 데이터 요약
            val rssi = result.rssi
            val serviceUuids = try { record?.serviceUuids?.joinToString() { it.uuid.toString() } } catch (_: Exception) { null }
            val mfgSummary = try {
                val m = record?.manufacturerSpecificData
                if (m != null && m.size() > 0) {
                    val sb = StringBuilder()
                    for (i in 0 until m.size()) {
                        val key = m.keyAt(i)
                        val bytes = m.valueAt(i)
                        val hex = bytes?.joinToString(" ") { String.format("%02X", it) } ?: ""
                        sb.append("[id=").append(key).append(", len=").append(bytes?.size ?: 0).append("] ").append(hex).append(' ')
                    }
                    sb.toString()
                } else null
            } catch (_: Exception) { null }

            Log.v(TAG, "스캔 결과: name=${name ?: "(null)"}, addr=${device.address}, rssi=${rssi}, hasUart=${hasUart}, targetUuid=${targetUuid}, matchesUuid=${matchesRegisteredUuid}, isTarget=${isTarget}")
            serviceUuids?.let { Log.v(TAG, "advertised serviceUuids: ${it}") }
            mfgSummary?.let { Log.v(TAG, "manufacturer data: ${it}") }

            if (isTarget) {
                Log.d(TAG, "대상 기기 발견: name=${name ?: "(null)"}, addr=${device.address}, hasUart=$hasUart")
                stopBleScanLoop()
                // 발견 즉시 AfterHome 으로 이동
                try {
                    val intent = Intent(context, AfterHomeActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Log.e(TAG, "AfterHome 이동 실패: ${e.message}")
                }
            }
        }
    }

    /**
     * 액세스 토큰 기반으로 등록된 단일 기기를 조회 후 UUID를 확보한다.
     * 네트워크 오류나 미등록 상태는 조용히 무시하고 기존 스캔 기준으로 동작.
     */
    private fun loadRegisteredDeviceUuid() {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val accessToken = tokenManager.getAccessToken()
                if (accessToken.isNullOrEmpty()) {
                    Log.w(TAG, "AccessToken 없음 - 등록 기기 UUID 조회 생략")
                    return@launch
                }
                val api = NetworkUtils.getHexarWorkApiService(context)
                Log.d(TAG, "등록 단일 조회 호출 시작")
                val registResp = api.getRegisteredDevice("Bearer $accessToken")
                if (!registResp.isSuccessful) {
                    Log.w(TAG, "등록된 기기 조회 실패: http=${registResp.code()}")
                    return@launch
                }
                val registDevice = registResp.body()?.body?.registDevice
                Log.d(TAG, "등록 단일 조회 응답: registDevice.deviceId=${registDevice?.deviceId}")
                val deviceId = registDevice?.deviceId
                if (deviceId == null) {
                    Log.w(TAG, "등록된 기기 없음(registDevice=null)")
                    return@launch
                }
                Log.d(TAG, "기기 상세 조회 호출 시작: deviceId=${deviceId}")
                val deviceResp = api.getDeviceById(
                    authorization = "Bearer $accessToken",
                    deviceId = deviceId
                )
                if (deviceResp.isSuccessful) {
                    val device = deviceResp.body()?.body?.device
                    val uuid = device?.uuid
                    Log.d(TAG, "기기 상세 응답: uuid=${uuid}")
                    if (!uuid.isNullOrBlank()) {
                        registeredDeviceUuid = uuid
                        Log.d(TAG, "등록 기기 UUID 확보: $uuid")
                    }
                } else {
                    Log.w(TAG, "Device 상세 조회 실패: http=${deviceResp.code()}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "등록 기기 UUID 조회 중 오류: ${e.message}")
            }
        }
    }

    /**
     * Hexar Humancare 버튼 클릭 처리
     * 센서 데이터 수집 시작/중단 토글
     */
    fun handleHexarHumancareClick() {
        Log.d(TAG, MSG_HEXAR_HUMANCARE_CLICKED)

        if (isCollecting) {
            stopDataCollection()
        } else {
            startDataCollection()
        }
    }

    /**
     * 센서 데이터 수집 시작
     */
    private fun startDataCollection() {
        if (isCollecting) {
            Log.w(TAG, MSG_ALREADY_COLLECTING)
            Toast.makeText(context, MSG_ALREADY_COLLECTING, Toast.LENGTH_SHORT).show()
            return
        }
        
        isCollecting = true
        Log.i(TAG, "[앱 모듈] === 센서 데이터 수집 시작 ===")

        Toast.makeText(context, MSG_DATA_COLLECTION_STARTED, Toast.LENGTH_SHORT).show()

        // 데이터 수집 시작 (1초마다 시뮬레이션 데이터 생성)
        dataCollectionJob = coroutineScope.launch {
            var dataIndex = 1
            while (isCollecting) {
                try {
                    delay(1000) // 1초마다 데이터 생성
                    
                    val sensorData = generateSimulatedSensorData(dataIndex++)
                    sensorDataList.add(sensorData)
                    
                    Log.i(TAG, "[앱 모듈] 센서 데이터 수집: $sensorData")
                    
                    dataIndex++
                } catch (e: Exception) {
                    Log.e(TAG, "[앱 모듈] 데이터 수집 중 오류", e)
                }
            }
        }
        
        Log.i(TAG, "[앱 모듈] 센서 데이터 수집 작업 시작됨")
    }
    
    /**
     * 센서 데이터 수집 중단
     */
    private fun stopDataCollection() {
        if (!isCollecting) {
            Log.w(TAG, MSG_NOT_COLLECTING)
            Toast.makeText(context, MSG_NOT_COLLECTING, Toast.LENGTH_SHORT).show()
            return
        }
        
        isCollecting = false
        Log.i(TAG, "[앱 모듈] === 센서 데이터 수집 중단 ===")
        
        // 데이터 수집 작업 중단
        dataCollectionJob?.cancel()
        dataCollectionJob = null
        
        Toast.makeText(context, MSG_DATA_COLLECTION_STOPPED, Toast.LENGTH_LONG).show()
        
        // 수집된 데이터가 있으면 CSV로 저장
        if (sensorDataList.isNotEmpty()) {
            saveDataToCsv()
            logDataStatistics(sensorDataList)
        } else {
            Log.w(TAG, "[앱 모듈] 저장할 센서 데이터가 없습니다")
            Toast.makeText(context, "수집된 센서 데이터가 없습니다", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 시뮬레이션된 센서 데이터 생성 (테스트용)
     */
    private fun generateSimulatedSensorData(index: Int): SensorData {
        val currentTime = System.currentTimeMillis()
        
        return SensorData(
            timestamp = currentTime,
            heartRate = (60 + (Math.random() * 40)).toInt(), // 60-100 BPM
            temperature = 36.5f + (Math.random() * 1.0f).toFloat(), // 36.5-37.5°C
            ambientTemperature = 20.0f + (Math.random() * 15.0f).toFloat(), // 20-35°C
            respiratory = (12 + (Math.random() * 8)).toFloat(), // 12-20 breaths/min
            ppgAvg = 0.5f + (Math.random() * 0.5f).toFloat() // 0.5-1.0
        )
    }
    
    /**
     * 수집된 데이터를 CSV로 저장
     */
    private fun saveDataToCsv() {
        if (sensorDataList.isEmpty()) {
            Log.w(TAG, "[앱 모듈] 저장할 센서 데이터가 없습니다")
            return
        }
        
        Log.i(TAG, "앱 모듈] === CSV 파일 저장 시작 ===")
        Log.i(TAG, "[앱 모듈] 저장할 데이터 수: ${sensorDataList.size}개")
        
        try {
            val filePath = csvExporter.exportToCsv(sensorDataList)
            
            if (filePath != null) {
                Log.i(TAG, "[앱 모듈] CSV 파일 저장 성공: $filePath")
                Toast.makeText(context, "$MSG_CSV_EXPORT_SUCCESS\n$filePath", Toast.LENGTH_LONG).show()
                
                // CSV 저장 완료 로그
                logCsvExportSuccess(sensorDataList, filePath)
                
            } else {
                Log.e(TAG, "[앱 모듈] CSV 파일 저장 실패")
                Toast.makeText(context, MSG_CSV_EXPORT_FAILED, Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "[앱 모듈] CSV 저장 중 오류 발생", e)
            Toast.makeText(context, "CSV 저장 중 오류가 발생했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        
        Log.i(TAG, "[앱 모듈] === CSV 파일 저장 완료 ===")
    }
    
    /**
     * 데이터 수집 상태 확인
     */
    fun isDataCollecting(): Boolean = isCollecting
    
    /**
     * 수집된 데이터 개수 반환
     */
    fun getCollectedDataCount(): Int = sensorDataList.size
    
    /**
     * 워치에서 수집된 센서 데이터 추가
     * 워치 모듈에서 데이터를 전송받아 저장할 때 사용
     */
    fun addSensorDataFromWatch(sensorData: SensorData) {
        try {
            sensorDataList.add(sensorData)
            Log.i(TAG, "[앱 모듈] 워치에서 센서 데이터 수신: $sensorData")
            Log.i(TAG, "[앱 모듈] 현재 저장된 데이터 수: ${sensorDataList.size}개")
        } catch (e: Exception) {
            Log.e(TAG, "[앱 모듈] 센서 데이터 추가 실패", e)
        }
    }
    
    /**
     * 워치에서 수집된 센서 데이터 목록 추가
     */
    fun addSensorDataListFromWatch(sensorDataList: List<SensorData>) {
        try {
            this.sensorDataList.addAll(sensorDataList)
            Log.i(TAG, "[앱 모듈] 워치에서 센서 데이터 목록 수신: ${sensorDataList.size}개")
            Log.i(TAG, "[앱 모듈] 총 저장된 데이터 수: ${this.sensorDataList.size}개")
        } catch (e: Exception) {
            Log.e(TAG, "[앱 모듈] 센서 데이터 목록 추가 실패", e)
        }
    }

    /**
     * 외부에서 수집된 센서 데이터를 CSV로 저장
     * 워치 모듈에서 데이터를 전송받아 저장할 때 사용
     */
    fun exportSensorDataToCsv(sensorDataList: List<SensorData>) {
        if (sensorDataList.isEmpty()) {
            Log.w(TAG, "[앱 모듈] 저장할 센서 데이터가 없습니다.")
            Toast.makeText(context, "저장할 센서 데이터가 없습니다.", Toast.LENGTH_SHORT).show()
            return
        }
        
        Log.i(TAG, "[앱 모듈] === CSV 파일 저장 시작 ===")
        Log.i(TAG, "[앱 모듈] 저장할 데이터 수: ${sensorDataList.size}개")
        Log.i(TAG, "[앱 모듈] 저장 경로: Samsung Sensor Data 폴더")
        
        try {
            val filePath = csvExporter.exportToCsv(sensorDataList)
            
            if (filePath != null) {
                Log.i(TAG, "[앱 모듈] CSV 파일 저장 성공: $filePath")
                Log.i(TAG, "[앱 모듈] 파일명: ${filePath.substringAfterLast("/")}")
                Log.i(TAG, "[앱 모듈] 폴더 경로: ${filePath.substringBeforeLast("/")}")
                
                Toast.makeText(context, "$MSG_CSV_EXPORT_SUCCESS\n$filePath", Toast.LENGTH_LONG).show()
                
                // 저장된 데이터 통계 로그
                logDataStatistics(sensorDataList)
                
                // CSV 저장 완료 로그
                logCsvExportSuccess(sensorDataList, filePath)
                
            } else {
                Log.e(TAG, "[앱 모듈] CSV 파일 저장 실패")
                Toast.makeText(context, MSG_CSV_EXPORT_FAILED, Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "[앱 모듈] CSV 저장 중 오류 발생", e)
            Toast.makeText(context, "CSV 저장 중 오류가 발생했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        
        Log.i(TAG, "[앱 모듈] === CSV 파일 저장 완료 ===")
    }

    /**
     * 저장된 데이터 통계 로그
     */
    private fun logDataStatistics(sensorDataList: List<SensorData>) {
        if (sensorDataList.isEmpty()) return
        val heartRateData = sensorDataList.mapNotNull { it.heartRate }
        val temperatureData = sensorDataList.mapNotNull { it.temperature }
        val ambientTemperatureData = sensorDataList.mapNotNull { it.ambientTemperature }
        val respiratoryData = sensorDataList.mapNotNull { it.respiratory }
        val ppgAvgData = sensorDataList.mapNotNull { it.ppgAvg }

        Log.i(TAG, "[앱 모듈] === 센서 데이터 통계 ===")
        Log.i(TAG, "[앱 모듈] 총 데이터 수: ${sensorDataList.size}")
        Log.i(TAG, "[앱 모듈] 심박수 데이터: ${heartRateData.size}개 (평균: ${if (heartRateData.isNotEmpty()) heartRateData.average().toInt() else 0})")
        Log.i(TAG, "[앱 모듈] 체온 데이터: ${temperatureData.size}개 (평균: ${if (temperatureData.isNotEmpty()) temperatureData.average().toFloat() else 0f})")
        Log.i(TAG, "[앱 모듈] 주변 온도 데이터: ${ambientTemperatureData.size}개 (평균: ${if (ambientTemperatureData.isNotEmpty()) ambientTemperatureData.average().toFloat() else 0f})")
        Log.i(TAG, "[앱 모듈] 호흡수 데이터: ${respiratoryData.size}개 (평균: ${if (respiratoryData.isNotEmpty()) respiratoryData.average().toFloat() else 0f})")
        Log.i(TAG, "[앱 모듈] PPG 평균 데이터: ${ppgAvgData.size}개 (평균: ${if (ppgAvgData.isNotEmpty()) ppgAvgData.average().toFloat() else 0f})")
        Log.i(TAG, "[앱 모듈] =================================")
    }
    
    /**
     * CSV 저장 완료 상세 로그
     */
    private fun logCsvExportSuccess(sensorDataList: List<SensorData>, filePath: String) {
        val timestamp = System.currentTimeMillis()
        val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
        
        Log.i(TAG, "[CSV 저장 완료] === CSV 파일 저장 성공 [$timeStr] ===")
        Log.i(TAG, "[CSV 저장 완료] 파일 경로: $filePath")
        Log.i(TAG, "[CSV 저장 완료] 저장된 데이터 수: ${sensorDataList.size}개")
        Log.i(TAG, "[CSV 저장 완료] 파일 크기: ${getFileSize(filePath)}")
        Log.i(TAG, "[CSV 저장 완료] 저장 시간: $timeStr")
        Log.i(TAG, "[CSV 저장 완료] =================================")
    }
    
    /**
     * 파일 크기 가져오기
     */
    private fun getFileSize(filePath: String): String {
        return try {
            val file = File(filePath)
            if (file.exists()) {
                val sizeInBytes = file.length()
                when {
                    sizeInBytes < 1024 -> "${sizeInBytes} B"
                    sizeInBytes < 1024 * 1024 -> "${String.format("%.1f", sizeInBytes / 1024.0)} KB"
                    else -> "${String.format("%.1f", sizeInBytes / (1024.0 * 1024.0))} MB"
                }
            } else {
                "알 수 없음"
            }
        } catch (e: Exception) {
            "알 수 없음"
        }
    }

    /**
     * QR 스캔 화면으로 이동
     */
    private fun navigateToQrScan() {
        Log.d(TAG, MSG_QR_SCAN_NAVIGATION)
        try {
            val intent = Intent(context, com.hexarhumancare.hexarwork.view.QRScan.QRScanActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "QR 스캔 화면 이동 실패", e)
        }
    }

    /**
     * 액티비티 종료 시 리소스 정리
     */
    fun onDestroy() {
        // 데이터 수집 중이면 중단
        if (isCollecting) {
            stopDataCollection()
        }
        
        // 코루틴 정리
        coroutineScope.cancel()
        
        Log.d(TAG, "[앱 모듈] BeforeHomeController 리소스 정리")
    }
}
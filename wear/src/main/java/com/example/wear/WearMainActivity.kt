package com.example.wear

import android.Manifest
import android.content.pm.PackageManager
import android.bluetooth.BluetoothAdapter
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.wear.controller.SensorController
import com.example.wear.model.SensorData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WearMainActivity : ComponentActivity() {

    private val TAG = "WearMainActivity"
    private lateinit var sensorController: SensorController
    private var isTracking = false

    // 권한 요청 결과 처리 (알림)
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Log.i(TAG, "알림 권한이 승인되었습니다")
            Toast.makeText(this, "알림 권한이 승인되었습니다", Toast.LENGTH_SHORT).show()
        } else {
            Log.w(TAG, "알림 권한이 거부되었습니다")
            Toast.makeText(this, "알림 권한이 거부되어 일부 기능이 제한될 수 있습니다", Toast.LENGTH_LONG).show()
        }
    }

    // 핵심 권한 요청 결과 처리 (BODY_SENSORS, ACTIVITY_RECOGNITION, BLUETOOTH_*)
    private val corePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val denied = result.filterValues { granted -> !granted }.keys
        if (denied.isEmpty()) {
            Log.i(TAG, "핵심 권한 모두 승인")
            Toast.makeText(this, "모든 권한이 승인되었습니다", Toast.LENGTH_SHORT).show()
        } else {
            Log.w(TAG, "다음 권한이 거부되었습니다: $denied")
            Toast.makeText(this, "일부 권한 거부됨: $denied", Toast.LENGTH_LONG).show()
        }
    }

    // UI 컴포넌트들
    private lateinit var tvStatus: TextView
    private lateinit var llSensorData: LinearLayout
    private lateinit var tvHeartRate: TextView
    private lateinit var tvBodyTemperature: TextView
    private lateinit var tvAmbientTemperature: TextView
    private lateinit var tvRespiratoryRate: TextView
    private lateinit var tvPpgAvg: TextView
    private lateinit var tvAdditionalInfo: TextView
    private lateinit var btnTracking: Button
    private lateinit var btnClearData: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wear_main)

        sensorController = SensorController(this)
        initializeViews()
        setupClickListeners()
        setupSensorDataObserver()

        // Android 13+ 알림 권한 체크 및 요청
        checkAndRequestNotificationPermission()
        // 핵심 권한 체크 및 요청 (BODY_SENSORS, ACTIVITY_RECOGNITION, BLUETOOTH_*)
        checkAndRequestCorePermissions()
    }

    /**
     * Android 13+ 알림 권한 체크 및 요청
     */
    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    Log.i(TAG, "알림 권한이 이미 승인되어 있습니다")
                }
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> {
                    Log.i(TAG, "알림 권한이 필요한 이유를 설명합니다")
                    Toast.makeText(
                        this,
                        "BLE 광고 서비스가 백그라운드에서 실행되려면 알림 권한이 필요합니다",
                        Toast.LENGTH_LONG
                    ).show()
                    requestNotificationPermission()
                }
                else -> {
                    requestNotificationPermission()
                }
            }
        }
    }

    /**
     * 알림 권한 요청
     */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Log.i(TAG, "알림 권한을 요청합니다")
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /**
     * 핵심 권한(BODY_SENSORS, ACTIVITY_RECOGNITION, LOCATION, BLUETOOTH_*) 체크 및 요청
     */
    private fun checkAndRequestCorePermissions() {
        val toRequest = mutableListOf<String>()

        // 항상 필요한 권한들
        if (!isGranted(Manifest.permission.BODY_SENSORS)) {
            toRequest.add(Manifest.permission.BODY_SENSORS)
        }

        // ACTIVITY_RECOGNITION 권한 추가 (Samsung Health SDK 필요)
        if (!isGranted(Manifest.permission.ACTIVITY_RECOGNITION)) {
            toRequest.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }

        // 위치 권한 추가 (Samsung Health SDK 필요)
        if (!isGranted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            toRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        if (!isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            toRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        // Android 12+ 에서 BLE 권한은 런타임 권한
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blePerms = arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
            blePerms.forEach { perm ->
                if (!isGranted(perm)) toRequest.add(perm)
            }
        }

        if (toRequest.isNotEmpty()) {
            Log.i(TAG, "핵심 권한 요청: $toRequest")
            corePermissionsLauncher.launch(toRequest.toTypedArray())
        } else {
            Log.i(TAG, "핵심 권한 모두 승인됨")
        }
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun initializeViews() {
        tvStatus = findViewById(R.id.tv_status)
        llSensorData = findViewById(R.id.ll_sensor_data)
        tvHeartRate = findViewById(R.id.tv_heart_rate)
        tvBodyTemperature = findViewById(R.id.tv_body_temperature)
        tvAmbientTemperature = findViewById(R.id.tv_ambient_temperature)
        tvRespiratoryRate = findViewById(R.id.tv_respiratory_rate)
        tvPpgAvg = findViewById(R.id.tv_ppg_avg)
        tvAdditionalInfo = findViewById(R.id.tv_additional_info)
        btnTracking = findViewById(R.id.btn_tracking)
        btnClearData = findViewById(R.id.btn_clear_data)

        updateUI()
    }

    private fun setupClickListeners() {
        btnTracking.setOnClickListener {
            if (isTracking) {
                stopTracking()
            } else {
                // 시작 전에 권한 확인(부족하면 요청만 하고 리턴)
                val need = needsCorePermissions()
                if (need.isNotEmpty()) {
                    Log.w(TAG, "핵심 권한 미승인: $need")
                    corePermissionsLauncher.launch(need.toTypedArray())
                    Toast.makeText(this, "권한을 먼저 허용해주세요", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                // 위치/블루투스 사전체크
                if (!preflightChecks()) {
                    return@setOnClickListener
                }
                startTracking()
            }
        }

        btnClearData.setOnClickListener {
            clearData()
        }
    }

    private fun preflightChecks(): Boolean {
        val locMgr = getSystemService(LOCATION_SERVICE) as? LocationManager
        val locationOn = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) locMgr?.isLocationEnabled == true
            else locMgr?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                 locMgr?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        } catch (_: Exception) { false }

        val btOn = BluetoothAdapter.getDefaultAdapter()?.isEnabled == true

        return when {
            !locationOn -> {
                Toast.makeText(this, "워치의 위치를 켠 뒤 다시 시도하세요", Toast.LENGTH_LONG).show()
                false
            }
            !btOn -> {
                Toast.makeText(this, "워치의 블루투스를 켠 뒤 다시 시도하세요", Toast.LENGTH_LONG).show()
                false
            }
            else -> true
        }
    }

    private fun needsCorePermissions(): List<String> {
        val need = mutableListOf<String>()
        if (!isGranted(Manifest.permission.BODY_SENSORS)) need.add(Manifest.permission.BODY_SENSORS)
        if (!isGranted(Manifest.permission.ACTIVITY_RECOGNITION)) need.add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (!isGranted(Manifest.permission.ACCESS_FINE_LOCATION)) need.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)) need.add(Manifest.permission.ACCESS_COARSE_LOCATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            ).forEach { if (!isGranted(it)) need.add(it) }
        }
        return need
    }

    /**
     * 센서 데이터 변경 감지 및 UI 업데이트
     */
    private fun setupSensorDataObserver() {
        sensorController.getSensorData().observe(this) { sensorData ->
            if (isTracking && sensorData.isValid()) {
                updateSensorDataDisplay(sensorData)

                // 실시간 UI 업데이트 로그 출력
                logRealTimeUIUpdate(sensorData)
            }
        }
    }

    /**
     * 실시간 UI 업데이트 로그 출력
     */
    private fun logRealTimeUIUpdate(sensorData: SensorData) {
        val timestamp = System.currentTimeMillis()
        val timeStr = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))

        Log.i(TAG, "[UI 업데이트] === 화면 업데이트 [$timeStr] ===")
        Log.i(TAG, "[UI 업데이트] 심박수: ${sensorData.heartRate} BPM")
        Log.i(TAG, "[UI 업데이트] 체온: ${String.format("%.1f", sensorData.objectTemperature)}°C")
        Log.i(TAG, "[UI 업데이트] 주변온도: ${String.format("%.1f", sensorData.ambientTemperature)}°C")
        Log.i(TAG, "[UI 업데이트] 호흡수: ${sensorData.respiratoryRate} brpm")
        Log.i(TAG, "[UI 업데이트] PPG 평균: ${String.format("%.2f", sensorData.ppgAvg)}")
        Log.i(TAG, "[UI 업데이트] =================================")
    }

    /**
     * 센서 데이터 표시 업데이트
     */
    private fun updateSensorDataDisplay(sensorData: SensorData) {
        // 심박수
        if (sensorData.heartRate != -1) {
            tvHeartRate.text = "심박수: ${sensorData.heartRate} bpm"
        }

        // 체온
        if (sensorData.objectTemperature != -1f) {
            tvBodyTemperature.text = "체온: ${String.format("%.1f", sensorData.objectTemperature)}°C"
        }

        // 주변 온도
        if (sensorData.ambientTemperature != -1f) {
            tvAmbientTemperature.text = "주변온도: ${String.format("%.1f", sensorData.ambientTemperature)}°C"
        }

        // 호흡수 (Green LED 센서 필요)
        if (sensorData.respiratoryRate != -1) {
            tvRespiratoryRate.text = "호흡수: ${sensorData.respiratoryRate} brpm"
        } else {
            tvRespiratoryRate.text = "호흡수: Green LED 필요"
        }

        // 평균 PPG (Green LED 센서 필요)
        if (sensorData.ppgAvg != -1f) {
            tvPpgAvg.text = "평균 PPG: ${String.format("%.2f", sensorData.ppgAvg)}"
        } else {
            tvPpgAvg.text = "평균 PPG: Green LED 필요"
        }

        // Green LED 센서 상태 표시
        updateGreenLedStatus()
    }

    /**
     * Green LED 센서 상태 표시
     */
    private fun updateGreenLedStatus() {
        val isGreenLedEnabled = sensorController.isGreenLedSensorEnabled()

        if (isGreenLedEnabled) {
            tvAdditionalInfo.text = "Green LED 센서: 활성화"
            tvAdditionalInfo.setTextColor(0xFF4CAF50.toInt()) // 초록색
            tvAdditionalInfo.visibility = View.VISIBLE
        } else {
            tvAdditionalInfo.text = "Green LED 센서: 비활성화"
            tvAdditionalInfo.setTextColor(0xFFF44336.toInt()) // 빨간색
            tvAdditionalInfo.visibility = View.VISIBLE
        }
    }

    private fun startTracking() {
        if (!isTracking) {
            isTracking = true
            sensorController.startTracking()
            Log.d(TAG, "센서 데이터 추적 시작")
            Toast.makeText(this, "센서 데이터 추적을 시작합니다", Toast.LENGTH_SHORT).show()
            updateUI()
        }
    }

    private fun stopTracking() {
        if (isTracking) {
            isTracking = false
            sensorController.stopTracking()
            Log.d(TAG, "센서 데이터 추적 중단")
            Toast.makeText(this, "센서 데이터 추적을 중단했습니다", Toast.LENGTH_SHORT).show()

            // 수집된 데이터 개수 표시
            val dataCount = sensorController.getDataCount()
            Toast.makeText(this, "총 ${dataCount}개의 데이터가 수집되었습니다", Toast.LENGTH_LONG).show()
            updateUI()
        }
    }

    private fun clearData() {
        sensorController.clearDataHistory()
        Log.d(TAG, "센서 데이터 히스토리 초기화")
        Toast.makeText(this, "센서 데이터를 초기화했습니다", Toast.LENGTH_SHORT).show()

        // 센서 데이터 표시 초기화
        resetSensorDataDisplay()
    }

    /**
     * 센서 데이터 표시 초기화
     */
    private fun resetSensorDataDisplay() {
        tvHeartRate.text = "심박수: -- BPM"
        tvBodyTemperature.text = "체온: --°C"
        tvAmbientTemperature.text = "주변온도: --°C"
        tvRespiratoryRate.text = "호흡수: -- brpm"
        tvPpgAvg.text = "평균 PPG: --"
    }

    private fun updateUI() {
        tvStatus.text = if (isTracking) "센서 데이터 추적 중..." else "센서 데이터 추적 대기"
        btnTracking.text = if (isTracking) "추적 중단" else "추적 시작"
        btnClearData.isEnabled = !isTracking

        // 센서 데이터 표시 영역 표시/숨김
        llSensorData.visibility = if (isTracking) View.VISIBLE else View.GONE

        // 추적 중이 아닐 때는 센서 데이터 초기화
        if (!isTracking) {
            resetSensorDataDisplay()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isTracking) {
            sensorController.stopTracking()
        }
        sensorController.onDestroy()
        Log.d(TAG, "WearMainActivity 종료")
    }
}
package com.hexarhumancare.hexarwork

import android.Manifest
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.hexarhumancare.hexarwork.controller.SensorController
import com.hexarhumancare.hexarwork.controller.service.SensorForegroundService
import com.hexarhumancare.hexarwork.model.SensorData
import com.hexarhumancare.hexarwork.controller.helper.WearableDataSender

class WearMainActivity : ComponentActivity() {

    private lateinit var sensorController: SensorController
    private var isTracking = false

    private lateinit var tvStatus: TextView
    private lateinit var llSensorData: LinearLayout
    private lateinit var tvHeartRate: TextView
    private lateinit var tvBodyTemperature: TextView
    private lateinit var tvAmbientTemperature: TextView
    private lateinit var tvRespiratoryRate: TextView
    private lateinit var tvPpgAvg: TextView
    private lateinit var btnTracking: Button
    private lateinit var btnClearData: Button

    private val sensorDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == WearableDataSender.ACTION_HEALTH_DATA) {
                val data = SensorData(
                    heartRate = intent.getIntExtra(WearableDataSender.EXTRA_HR, -1),
                    objectTemperature = intent.getFloatExtra(WearableDataSender.EXTRA_OBJ_TEMP, -1f),
                    ambientTemperature = intent.getFloatExtra(WearableDataSender.EXTRA_AMB_TEMP, -1f),
                    respiratoryRate = intent.getIntExtra(WearableDataSender.EXTRA_RR, -1),
                    ppgAvg = -1f
                )
                if (isTracking && data.isValid()) updateSensorDataDisplay(data)
            }
        }
    }

    // 알림 권한 (Android 13+)
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(this, "알림 권한이 필요합니다", Toast.LENGTH_LONG).show()
            }
        }

    // 핵심 권한 요청
    private val corePermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val denied = result.filterValues { !it }.keys
            if (denied.isNotEmpty()) {
                Toast.makeText(this, "다음 권한이 거부됨: $denied", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wear_main)

        //화면 꺼짐 방지 플래그 추가 
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sensorController = SensorController(this)
        initializeViews()
        setupClickListeners()
        // Service broadcasts will feed the UI; observing local controller is optional
        // observeSensorData()
        checkAndRequestPermissions()

        val filter = IntentFilter(WearableDataSender.ACTION_HEALTH_DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(sensorDataReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(sensorDataReceiver, filter)
        }
    }

    private fun initializeViews() {
        tvStatus = findViewById(R.id.tv_status)
        llSensorData = findViewById(R.id.ll_sensor_data)
        tvHeartRate = findViewById(R.id.tv_heart_rate)
        tvBodyTemperature = findViewById(R.id.tv_body_temperature)
        tvAmbientTemperature = findViewById(R.id.tv_ambient_temperature)
        tvRespiratoryRate = findViewById(R.id.tv_respiratory_rate)
        tvPpgAvg = findViewById(R.id.tv_ppg_avg)
        btnTracking = findViewById(R.id.btn_tracking)
        btnClearData = findViewById(R.id.btn_clear_data)

        updateUI()
    }

    private fun setupClickListeners() {
        btnTracking.setOnClickListener {
            if (isTracking) stopTracking() else startTracking()
        }

        btnClearData.setOnClickListener {
            sensorController.clearDataHistory()
            resetSensorDataDisplay()
            Toast.makeText(this, "센서 데이터 초기화 완료", Toast.LENGTH_SHORT).show()
        }
    }

    private fun observeSensorData() {
        sensorController.getSensorData().observe(this) { data ->
            if (isTracking && data.isValid()) updateSensorDataDisplay(data)
        }
    }

    private fun updateSensorDataDisplay(data: SensorData) {
        tvHeartRate.text = if (data.heartRate != -1) "심박수: ${data.heartRate} bpm" else "심박수: --"
        tvBodyTemperature.text =
            if (data.objectTemperature != -1f) "체온: %.1f°C".format(data.objectTemperature) else "체온: --"
        tvAmbientTemperature.text =
            if (data.ambientTemperature != -1f) "주변온도: %.1f°C".format(data.ambientTemperature) else "주변온도: --"
        tvRespiratoryRate.text =
            if (data.respiratoryRate != -1) "호흡수: ${data.respiratoryRate} brpm" else "호흡수: --"
        tvPpgAvg.text =
            if (data.ppgAvg != -1f) "평균 PPG: %.2f".format(data.ppgAvg) else "평균 PPG: --"
    }

    private fun resetSensorDataDisplay() {
        tvHeartRate.text = "심박수: --"
        tvBodyTemperature.text = "체온: --"
        tvAmbientTemperature.text = "주변온도: --"
        tvRespiratoryRate.text = "호흡수: --"
        tvPpgAvg.text = "평균 PPG: --"
    }

    private fun startTracking() {
        if (!isTracking) {
            isTracking = true
            ContextCompat.startForegroundService(this, Intent(this, com.hexarhumancare.hexarwork.controller.service.SensorForegroundService::class.java))
            Toast.makeText(this, "센서 데이터 추적 시작", Toast.LENGTH_SHORT).show()
            updateUI()
        }
    }

    private fun stopTracking() {
        if (isTracking) {
            isTracking = false
            stopService(Intent(this, com.hexarhumancare.hexarwork.controller.service.SensorForegroundService::class.java))
            Toast.makeText(this, "센서 데이터 추적 중단", Toast.LENGTH_SHORT).show()
            updateUI()
        }
    }

    private fun updateUI() {
        tvStatus.text = if (isTracking) "센서 데이터 추적 중..." else "센서 데이터 추적 대기"
        btnTracking.text = if (isTracking) "추적 중단" else "추적 시작"
        btnClearData.isEnabled = !isTracking
        llSensorData.visibility = if (isTracking) LinearLayout.VISIBLE else LinearLayout.GONE
        if (!isTracking) resetSensorDataDisplay()
    }

    private fun checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val toRequest = mutableListOf<String>()
        val corePerms = listOf(
            Manifest.permission.BODY_SENSORS,
            Manifest.permission.ACTIVITY_RECOGNITION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        corePerms.forEach { if (!isGranted(it)) toRequest.add(it) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blePerms = listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
            blePerms.forEach { if (!isGranted(it)) toRequest.add(it) }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (!isGranted(Manifest.permission.BODY_SENSORS_BACKGROUND)) toRequest.add(Manifest.permission.BODY_SENSORS_BACKGROUND)
        }

        if (toRequest.isNotEmpty()) corePermissionsLauncher.launch(toRequest.toTypedArray())
    }

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        super.onDestroy()
        if (isTracking) stopService(Intent(this, com.hexarhumancare.hexarwork.controller.service.SensorForegroundService::class.java))
        sensorController.onDestroy()
        try { unregisterReceiver(sensorDataReceiver) } catch (_: Exception) {}
    }
}

package com.example.wear.controller.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.wear.R
import com.example.wear.controller.SensorController
import com.example.wear.controller.helper.WearableDataSender

class SensorForegroundService : Service() {

    private val TAG = "SensorForegroundService"
    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var sensorController: SensorController
    private lateinit var dataSender: WearableDataSender
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()

        if (!hasRequiredPermissions()) {
            Log.e(TAG, "센서 권한이 없습니다.")
            stopSelf()
            return
        }

        initializeWakeLock()
        setupForegroundNotification()
        initializeControllers()

        startSensorTracking()
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanup()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            checkSelfPermission(android.Manifest.permission.BODY_SENSORS) ==
                    PackageManager.PERMISSION_GRANTED  // 수정됨
        } else {
            true
        }
    }

    private fun initializeWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "$packageName:SensorLock"
        )
        wakeLock.acquire()
        Log.d(TAG, "WakeLock 획득")
    }

    private fun setupForegroundNotification() {
        createNotificationChannel()

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Sensor Service")
            .setContentText("센서 데이터를 수집 중")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(NOTIFICATION_ID, notification)
        Log.d(TAG, "포그라운드 서비스 시작")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Sensor Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "센서 데이터 수집을 위한 백그라운드 서비스"
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun initializeControllers() {
        sensorController = SensorController(applicationContext)
        dataSender = WearableDataSender(applicationContext)
        Log.d(TAG, "컴포넌트 초기화 완료")
    }

    private fun startSensorTracking() {
        sensorController.startTracking()

        sensorController.getSensorData().observeForever { data ->
            Log.d(TAG, "센서 데이터 업데이트: HR=${data.heartRate}")

            dataSender.sendBroadcastIntent(this, data)
            dataSender.sendToMobile(data)
        }

        Log.d(TAG, "센서 추적 시작")
    }

    private fun cleanup() {
        sensorController.stopTracking()
        dataSender.shutdown()
        handler.removeCallbacksAndMessages(null)

        if (::wakeLock.isInitialized && wakeLock.isHeld) {
            wakeLock.release()
            Log.d(TAG, "WakeLock 해제")  // 오타 수정
        }

        Log.d(TAG, "서비스 정리 완료")
    }

    companion object {
        private const val CHANNEL_ID = "sensor_service_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
package com.hexarhumancare.hexarwork.controller.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.bluetooth.BluetoothAdapter
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.SensorController
import com.hexarhumancare.hexarwork.controller.helper.WearableDataSender

class SensorForegroundService : Service() {

    private val TAG = "SensorForegroundService"
    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var sensorController: SensorController
    private lateinit var dataSender: WearableDataSender
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()

        try {
            if (!hasRequiredPermissions()) {
                Log.e(TAG, "센서 권한이 없습니다.")
                stopSelf()
                return
            }

            // 일부 센서는 블루투스/위치 없이도 동작하므로 경고만 남기고 계속 진행
            if (!hasRequiredSettingsOn()) {
                Log.w(TAG, "설정(위치/블루투스)이 꺼져 있으나 센서 추적을 시도합니다.")
            }

            initializeWakeLock()
            setupForegroundNotification()
            initializeControllers()

            startSensorTracking()
        } catch (e: Exception) {
            Log.e(TAG, "서비스 초기화 중 오류 발생: ${e.message}")
            e.printStackTrace()
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanup()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasRequiredPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val hasBody = checkSelfPermission(android.Manifest.permission.BODY_SENSORS) ==
                PackageManager.PERMISSION_GRANTED

            val hasBackground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // 권장되지만 필수는 아님 (포그라운드 서비스에서 수집)
                checkSelfPermission(android.Manifest.permission.BODY_SENSORS_BACKGROUND) ==
                    PackageManager.PERMISSION_GRANTED
            } else true

            val hasAct = checkSelfPermission(android.Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
            val hasFine = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            val hasCoarse = checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

            Log.i(
                TAG,
                "권한 상태 - BODY=$hasBody, BODY_BG=$hasBackground, ACT=$hasAct, FINE=$hasFine, COARSE=$hasCoarse"
            )

            // 최소 조건: BODY_SENSORS 만 충족하면 진행 (나머지는 경고)
            return hasBody
        }
        return true
    }

    private fun hasRequiredSettingsOn(): Boolean {
        val locMgr = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val locationOn = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) locMgr?.isLocationEnabled == true
            else locMgr?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                 locMgr?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        } catch (_: Exception) { false }

        val btOn = BluetoothAdapter.getDefaultAdapter()?.isEnabled == true

        if (!locationOn || !btOn) {
            Log.w(TAG, "설정 부족 - LOCATION_ON=$locationOn, BT_ON=$btOn")
        }

        return locationOn && btOn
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
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        startForeground(NOTIFICATION_ID, notification)
        Log.d(TAG, "포그라운드 서비스 시작")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Sensor Service",
                NotificationManager.IMPORTANCE_HIGH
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
			Log.d(TAG, "센서 데이터 업데이트: HR=${data.heartRate}, Temp=${data.objectTemperature}, RR=${data.respiratoryRate}")

			// 데이터가 유효할 때만 전송
			if (data.isValid()) {
				// 즉시 전송
				dataSender.sendBroadcastIntent(this, data)
				dataSender.sendToMobile(data)
				
				// 로그에 전송된 데이터 기록
				Log.i(TAG, "데이터 전송 완료: HR=${data.heartRate}, Temp=${data.objectTemperature}, RR=${data.respiratoryRate}")
			}
		}

		Log.d(TAG, "센서 추적 시작")
	}

    private fun cleanup() {
        try {
            if (::sensorController.isInitialized) {
                sensorController.onDestroy() // SamsungHealthManager.destroyInstance() 호출
            }
            if (::dataSender.isInitialized) {
                dataSender.shutdown()
            }
        } catch (e: Exception) {
            Log.e(TAG, "정리 중 오류 발생: ${e.message}")
        }
        
        handler.removeCallbacksAndMessages(null)

        if (::wakeLock.isInitialized && wakeLock.isHeld) {
            wakeLock.release()
            Log.d(TAG, "WakeLock 해제")
        }

        Log.d(TAG, "서비스 정리 완료")
    }

    companion object {
        private const val CHANNEL_ID = "sensor_service_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
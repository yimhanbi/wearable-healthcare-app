package com.hexarhumancare.hexarwork

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.google.firebase.messaging.FirebaseMessaging
import com.hexarhumancare.hexarwork.view.Loading.LoadingActivity

class MainActivity : ComponentActivity() {

    private val TAG = "MainActivity"

    // 상수 정의
    companion object {
        const val ACTION_HEALTH_DATA = "com.hexarhumancare.hexarwork.ACTION_HEALTH_DATA"
        const val EXTRA_HR = "heartRate"
        const val EXTRA_RR = "respiratoryRate"
        const val EXTRA_OBJ_TEMP = "objectTemperature"
        const val EXTRA_AMB_TEMP = "ambientTemperature"
    }

    // 워치 데이터 수신용 브로드캐스트 리시버
    private val healthDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_HEALTH_DATA) {
                val heartRate = intent.getIntExtra(EXTRA_HR, -1)
                val respiratoryRate = intent.getIntExtra(EXTRA_RR, -1)
                val objectTemperature = intent.getFloatExtra(EXTRA_OBJ_TEMP, -1f)
                val ambientTemperature = intent.getFloatExtra(EXTRA_AMB_TEMP, -1f)

                Log.d(TAG, "워치 센서 데이터 수신: HR=$heartRate, RR=$respiratoryRate, OBJ=$objectTemperature, AMBIENT=$ambientTemperature")

                // 센서 데이터 처리
                processSensorData(heartRate, respiratoryRate, objectTemperature, ambientTemperature)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, "MainActivity 시작")

        // 브로드캐스트 리시버 등록 (워치 데이터 수신용)
        registerHealthDataReceiver()

        // FCM 토큰 가져오기 (Firebase 초기화 후)
        try {
            getFCMToken()
        } catch (e: Exception) {
            Log.w(TAG, "FCM 토큰 가져오기 실패: ${e.message}")
        }

        // WearableListenerService는 시스템이 자동으로 관리하므로 수동 시작 불필요
        Log.d(TAG, "WearableListenerService는 시스템이 자동으로 관리합니다")

        // LoadingActivity로 이동
        navigateToLoading()
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerHealthDataReceiver() {
        try {
            val filter = IntentFilter(ACTION_HEALTH_DATA)

            // Android 13+ 대응
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(healthDataReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                Log.d(TAG, "Android 13+ RECEIVER_NOT_EXPORTED 사용")
            } else {
                registerReceiver(healthDataReceiver, filter)
                Log.d(TAG, "Android 12 이하 기본 등록")
            }

            Log.d(TAG, "건강 데이터 브로드캐스트 리시버 등록 완료: $ACTION_HEALTH_DATA")
        } catch (e: Exception) {
            Log.e(TAG, "브로드캐스트 리시버 등록 실패: ${e.message}")
        }
    }

    private fun processSensorData(heartRate: Int, respiratoryRate: Int, objectTemperature: Float, ambientTemperature: Float) {
        // 센서 데이터 처리 로직
        Log.i(TAG, "센서 데이터 처리 완료: HR=$heartRate BPM, RR=$respiratoryRate /min, OBJ=${objectTemperature}°C, AMBIENT=${ambientTemperature}°C")


        // 예시: SharedPreferences에 저장
        saveSensorDataToPreferences(heartRate, respiratoryRate, objectTemperature, ambientTemperature)
    }

    private fun saveSensorDataToPreferences(heartRate: Int, respiratoryRate: Int, objectTemp: Float, ambientTemp: Float) {
        try {
            val sharedPrefs = getSharedPreferences("sensor_data", Context.MODE_PRIVATE)
            with(sharedPrefs.edit()) {
                putInt("last_heart_rate", heartRate)
                putInt("last_respiratory_rate", respiratoryRate)
                putFloat("last_object_temperature", objectTemp)
                putFloat("last_ambient_temperature", ambientTemp)
                putLong("last_update_time", System.currentTimeMillis())
                apply()
            }
            Log.d(TAG, "센서 데이터를 SharedPreferences에 저장 완료")
        } catch (e: Exception) {
            Log.e(TAG, "센서 데이터 저장 실패: ${e.message}")
        }
    }

    private fun navigateToLoading() {
        Log.d(TAG, "LoadingActivity로 이동")
        val intent = Intent(this, LoadingActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun getFCMToken() {
        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    Log.w(TAG, "FCM 토큰 가져오기 실패", task.exception)
                    return@addOnCompleteListener
                }
                
                val token = task.result
                Log.d(TAG, "FCM 토큰: $token")
                
                // 서버에 토큰 전송 (필요시 구현)
                sendTokenToServer(token)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase 초기화 실패: ${e.message}")
        }
    }
    
    private fun sendTokenToServer(token: String) {
        // TODO: 서버에 FCM 토큰 전송 로직 구현
        Log.d(TAG, "서버에 FCM 토큰 전송: $token")
        
        // SharedPreferences에 토큰 저장 (임시)
        try {
            val sharedPrefs = getSharedPreferences("fcm_token", Context.MODE_PRIVATE)
            with(sharedPrefs.edit()) {
                putString("fcm_token", token)
                putLong("token_update_time", System.currentTimeMillis())
                apply()
            }
            Log.d(TAG, "FCM 토큰을 SharedPreferences에 저장 완료")
        } catch (e: Exception) {
            Log.e(TAG, "FCM 토큰 저장 실패: ${e.message}")
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        try {
            unregisterReceiver(healthDataReceiver)
            Log.d(TAG, "브로드캐스트 리시버 해제 완료")
        } catch (e: Exception) {
            Log.e(TAG, "브로드캐스트 리시버 해제 실패: ${e.message}")
        }

        Log.d(TAG, "MainActivity 종료")
    }
}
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
import com.google.firebase.components.ComponentRuntime
import com.google.firebase.messaging.FirebaseMessaging
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.Loading.LoadingActivity
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val TAG = "MainActivity"
    private lateinit var tokenManager: SharedPreferencesTokenManager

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

        //항상 LoadingActivity부터 진입
        navigateToLoading()


        //브로드캐스트 리시버 등록
        registerHealthDataReceiver()


        //FCM 토큰 초기화
        initFCM()

    }

    private fun navigateToLoading(){
        Log.d(TAG,"LoadingActivity로 이동")
        val intent = Intent(this, LoadingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }


    //기기 등록 및 세션 상태 확인
    private fun checkInitialDeviceState() {
        CoroutineScope(Dispatchers.Main).launch {
            Log.d(TAG, "세션 및 기기 등록 상태 확인 중...")

            withContext(Dispatchers.IO) {
                tokenManager.validateToken()
            }

            delay(200)

            val accessToken = tokenManager.getAccessToken()
            val deviceId = tokenManager.getRegisteredDeviceId()


            when {
                accessToken.isNullOrEmpty() -> {
                    Log.w(TAG, "AccessToken 없음 -> LoginActivity 이동")
                    navigateTo(LoginActivity::class.java)
                }

                deviceId == null -> {
                    Log.w(TAG, "등록된 기기 없음-> BeforeHomeActivity 이동")
                    navigateTo(BeforeHomeActivity::class.java)

                }

                else -> {
                    Log.d(TAG, "기기 등록 확인 완료 (ID=$deviceId) -> AfterHomeActivity 이동")
                    navigateTo(AfterHomeActivity::class.java)

                }
            }
        }
    }

    //공통 화면 이동 함수
    private fun navigateTo(target: Class<*>){
        val intent = Intent(this,target).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }


    //FCM 초기화
    private fun initFCM() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w(TAG, "FCM 토큰 가져오기 실패", task.exception)
                return@addOnCompleteListener
            }
            val token = task.result
            Log.d(TAG, "FCM 토큰: $token")
            saveFcmToken(token)
        }
    }

    private fun saveFcmToken(token: String){
    try{
        val sharedPrefs = getSharedPreferences("fcm_token", Context.MODE_PRIVATE)
        with(sharedPrefs.edit()){
            putString("fcm_token", token)
            putLong("token_update_time", System.currentTimeMillis())
            apply()
        }
        Log.d(TAG,"FCM 토큰 저장 완료")
    } catch (e: Exception){
        Log.e(TAG,"FCM 토큰 저장 실패: ${e.message}")

        }
    }


    //위치 데이터 처리
    private fun processSensorData(hr: Int, rr: Int, objTemp: Float, ambTemp: Float) {
        Log.i(TAG, "센서 데이터 처리 완료: HR=$hr, RR=$rr, OBJ=$objTemp, AMB=$ambTemp")

        try {
            val sharedPrefs = getSharedPreferences("sensor_data", Context.MODE_PRIVATE)
            with(sharedPrefs.edit()) {
                putInt("last_heart_rate", hr)
                putInt("last_respiratory_rate", rr)
                putFloat("last_object_temperature", objTemp)
                putFloat("last_ambient_temperature", ambTemp)
                putLong("last_update_time", System.currentTimeMillis())
                apply()
            }
        } catch (e: Exception) {

            Log.e(TAG, "센서 데이터 저장 실패: ${e.message}")
        }
    }

    //브로드캐스트 리시버 등록
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerHealthDataReceiver() {
        val filter = IntentFilter(ACTION_HEALTH_DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(healthDataReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(healthDataReceiver, filter)
        }
        Log.d(TAG, "건강 데이터 리시버 등록 완료")
    }

    override fun onResume() {
        super.onResume()
        // ✅ 앱 복귀 시 세션 상태 재검사
        CoroutineScope(Dispatchers.IO).launch {
            tokenManager.validateToken()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(healthDataReceiver)
        } catch (e: Exception) {
            Log.e(TAG, "리시버 해제 실패: ${e.message}")
        }
    }
}






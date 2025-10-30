package com.hexarhumancare.hexarwork.utils

import android.content.Intent
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.hexarhumancare.hexarwork.model.fcm.FcmTokenRequest
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MyFirebaseMessagingService : FirebaseMessagingService() {

    private val TAG = "MyFirebaseMessagingService"

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        Log.d(TAG, "FCM 메시지 수신: ${remoteMessage.from}")

        // 데이터 페이로드 처리
        remoteMessage.data.let { data ->
            Log.d(TAG, "메시지 데이터: $data")
            
            // 푸시 알림 수신 시 AfterHome으로 이동
            navigateToAfterHome()
        }
        
        // 알림 처리
        remoteMessage.notification?.let { notification ->
            Log.d(TAG, "알림 제목: ${notification.title}")
            Log.d(TAG, "알림 내용: ${notification.body}")
        }
    }

    override fun onNewToken(token: String) {
        Log.d(TAG, "새로운 FCM 토큰 수신: $token")

        // 서버에 새 토큰 전송
        sendRegistrationToServer(token)
    }

    //푸시 알림 수신 시 홈 화면으로 이동
    private fun navigateToAfterHome() {
        try {
            val intent = Intent(this, AfterHomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("FROM_FCM", true)
            }
            startActivity(intent)
            Log.d(TAG, "AfterHomeActivity로 이동 완료")
        } catch (e: Exception) {
            Log.e(TAG, "AfterHomeActivity 이동 실패: ${e.message}")
        }
    }


    private fun sendRegistrationToServer(token: String) {
        Log.d(TAG, "서버에 FCM 토큰 전송: $token")
        
        // CoroutineScope를 사용하여 비동기 API 호출
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val tokenManager = SharedPreferencesTokenManager(this@MyFirebaseMessagingService)
                val accessToken = tokenManager.getAccessToken()
                
                if (accessToken.isNullOrEmpty()) {
                    Log.w(TAG, "AccessToken이 없어서 FCM 토큰 전송 실패")
                    return@launch
                }

                val apiService = NetworkUtils.getHexarWorkApiService(this@MyFirebaseMessagingService)
                val request = FcmTokenRequest(fcm_token = token)
                
                val response = apiService.sendFcmToken(
                    authorization = "Bearer $accessToken",
                    request = request
                )
                
                if (response.isSuccessful) {
                    Log.d(TAG, "FCM 토큰 서버 전송 성공")
                } else {
                    Log.e(TAG, "FCM 토큰 서버 전송 실패: ${response.code()}")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "FCM 토큰 서버 전송 중 오류: ${e.message}")
            }
        }
    }
}
package com.hexarhumancare.hexarwork.controller.Loading

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import kotlinx.coroutines.*

class LoadingController(private val context: Context) {

    private val TAG = "LoadingController"
    private val handler = Handler(Looper.getMainLooper())
    private val tokenManager = SharedPreferencesTokenManager(context)

    companion object {
        private const val LOGO_DURATION = 1200L // 로고 최소 표시 시간 (1.2초)
        private const val EXTRA_DELAY = 300L    // 추가 자연스러운 전환 시간 (0.3초)
    }

    fun startLoading(onLoadingComplete: () -> Unit) {
        Log.d(TAG, "로딩 시작")

        handler.postDelayed({
            CoroutineScope(Dispatchers.Main).launch {
                // 로고 최소 표시 후 세션 체크 시작
                checkSessionAndDevice(onLoadingComplete)
            }
        }, LOGO_DURATION)
    }

    private suspend fun checkSessionAndDevice(onLoadingComplete: () -> Unit) {
        try {
            Log.d(TAG, "세션 및 기기 등록 상태 확인 중...")

            withContext(Dispatchers.IO) {
                tokenManager.validateToken()
            }

            delay(200) // refresh 반영 대기
            val accessToken = tokenManager.getAccessToken()
            var deviceId = tokenManager.getRegisteredDeviceId()

            // 추가 UX용 딜레이 (전환이 너무 갑작스럽지 않도록)
            delay(EXTRA_DELAY)

            if (accessToken.isNullOrEmpty()) {
                Log.w(TAG, "AccessToken 없음 → LoginActivity 이동")
                navigateTo(LoginActivity::class.java)
                onLoadingComplete()
                return
            }

            // 로컬에 기기ID 없으면 서버에서 조회시도
            if (deviceId == null) {
                try {
                    val api = com.hexarhumancare.hexarwork.utils.NetworkUtils.getHexarWorkApiService(context)
                    // 예시는 device_id = 1부터 20까지 시도하는 형태, 실제로는 리스트 조회 API 추천
                    for (id in 1..20) {
                        val resp = withContext(Dispatchers.IO) {
                            api.getDeviceById("Bearer $accessToken", id)
                        }
                        if (resp.isSuccessful && resp.body()?.body?.device != null) {
                            deviceId = id
                            tokenManager.saveRegisteredDeviceId(id)
                            Log.d(TAG, "(서버검증) 등록기기 감지: $deviceId → AfterHome 이동")
                            navigateTo(AfterHomeActivity::class.java)
                            onLoadingComplete()
                            return
                        }
                    }
                    Log.w(TAG, "등록기기 없음(서버도 확인 못함) → BeforeHome 이동")
                    navigateTo(BeforeHomeActivity::class.java)
                } catch (e: Exception) {
                    Log.e(TAG, "기기 서버 조회 실패: ${e.message}")
                    navigateTo(BeforeHomeActivity::class.java)
                }
                onLoadingComplete()
                return
            }

            Log.d(TAG, "기기 등록 확인 완료 (ID=$deviceId) → AfterHomeActivity 이동")
            navigateTo(AfterHomeActivity::class.java)
            onLoadingComplete()

        } catch (e: Exception) {
            Log.e(TAG, "자동 로그인 체크 실패: ${e.message}", e)
            navigateTo(LoginActivity::class.java)
            onLoadingComplete()
        }
    }

    private fun navigateTo(target: Class<*>) {
        val intent = Intent(context, target).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        context.startActivity(intent)
    }

    fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        Log.d(TAG, "LoadingController 정리 완료")
    }
}

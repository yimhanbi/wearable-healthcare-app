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
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var currentJob: Job? = null
    private var hasNavigated = false
    private var isLoadingStarted = false
    private var isCheckingSession = false
    private var isCompleteCalled = false

    companion object {
        private const val LOGO_DURATION = 1200L // 로고 최소 표시 시간 (1.2초)
        private const val EXTRA_DELAY = 300L    // 추가 자연스러운 전환 시간 (0.3초)
    }

    fun startLoading(onLoadingComplete: () -> Unit) {
        if (isLoadingStarted) {
            Log.w(TAG, "이미 로딩 시작됨 - 중복 호출 방지")
            return
        }
        isLoadingStarted = true
        
        // 기존 지연 작업 취소 (중복 스케줄 방지)
        handler.removeCallbacksAndMessages(null)
        
        handler.postDelayed({
            currentJob = coroutineScope.launch {
                // 로고 최소 표시 후 세션 체크 시작
                checkSessionAndDevice(onLoadingComplete)
            }.also { job ->
                job.invokeOnCompletion { throwable ->
                    if (throwable != null && throwable !is CancellationException) {
                        Log.e(TAG, "세션 체크 코루틴 완료(에러): ${throwable.message}")
                    }
                    if (job == currentJob) {
                        currentJob = null
                    }
                }
            }
        }, LOGO_DURATION)
    }

    private suspend fun checkSessionAndDevice(onLoadingComplete: () -> Unit) {
        if (isCheckingSession) {
            Log.w(TAG, "이미 세션 체크 진행 중 - 중복 실행 방지")
            return
        }
        isCheckingSession = true
        isCompleteCalled = false
        
        try {
            Log.d(TAG, "세션 및 기기 등록 상태 확인 중...")

            withContext(Dispatchers.IO) {
                tokenManager.validateToken()
            }

            delay(200) // refresh 반영 대기
            // 네비게이션 완료 여부 체크 (취소되었을 수 있음)
            if (hasNavigated) {
                Log.d(TAG, "이미 네비게이션 완료 - 추가 처리 중단")
                return
            }
            val accessToken = tokenManager.getAccessToken()
            var deviceId: Int? = null

            // 추가 UX용 딜레이 (전환이 너무 갑작스럽지 않도록)
            delay(EXTRA_DELAY)
            // 딜레이 후에도 네비게이션 체크
            if (hasNavigated) {
                Log.d(TAG, "딜레이 중 네비게이션 완료 - 추가 처리 중단")
                return
            }

            if (accessToken.isNullOrEmpty()) {
                Log.w(TAG, "AccessToken 없음 → LoginActivity 이동")
                navigateTo(LoginActivity::class.java)
                safeCallOnComplete(onLoadingComplete)
                return
            }

            // 네트워크 호출 전 네비게이션 체크
            if (hasNavigated) {
                Log.d(TAG, "네트워크 호출 전 네비게이션 완료 - 추가 처리 중단")
                return
            }

            // 항상 서버에서 등록된 단일 기기 조회로 결정 (로컬 캐시 무시)
            try {
                val api = com.hexarhumancare.hexarwork.utils.NetworkUtils.getHexarWorkApiService(context)
                val resp = withContext(Dispatchers.IO) { api.getRegisteredDevice("Bearer $accessToken") }
                // 네트워크 호출 후 네비게이션 체크
                if (hasNavigated) {
                    Log.d(TAG, "네트워크 호출 후 네비게이션 완료 - 추가 처리 중단")
                    return
                }
                if (resp.isSuccessful) {
                    val apiResponse = resp.body()
                    if (apiResponse != null && apiResponse.code == 200) {
                        val registDevice = apiResponse.body.registDevice
                        deviceId = registDevice?.deviceId
                        if (deviceId != null) {
                            Log.d(TAG, "등록된 기기 감지(device_id=$deviceId) → BeforeHome 이동 후 BLE 스캔")
                            navigateTo(BeforeHomeActivity::class.java)
                        } else {
                            Log.w(TAG, "등록된 기기 없음(바디 비어있음) → BeforeHome 이동")
                            navigateTo(BeforeHomeActivity::class.java)
                        }
                    } else if (apiResponse?.code == 404) {
                        Log.w(TAG, "등록된 기기 없음(404) → BeforeHome 이동")
                        navigateTo(BeforeHomeActivity::class.java)
                    } else {
                        Log.w(TAG, "예상치 못한 응답 → BeforeHome 이동: code=${apiResponse?.code}")
                        navigateTo(BeforeHomeActivity::class.java)
                    }
                } else {
                    Log.e(TAG, "HTTP 실패(${resp.code()}) → BeforeHome 이동")
                    navigateTo(BeforeHomeActivity::class.java)
                }
            } catch (e: Exception) {
                Log.e(TAG, "등록된 기기 조회 실패: ${e.message}")
                navigateTo(BeforeHomeActivity::class.java)
            }
            safeCallOnComplete(onLoadingComplete)
            return

        } catch (e: Exception) {
            Log.e(TAG, "자동 로그인 체크 실패: ${e.message}", e)
            // 이미 navigateTo()가 호출되었을 수 있으므로 확인
            if (!hasNavigated) {
                navigateTo(LoginActivity::class.java)
            }
            safeCallOnComplete(onLoadingComplete)
        } finally {
            isCheckingSession = false
        }
    }

    private fun navigateTo(target: Class<*>) {
        if (hasNavigated) {
            Log.w(TAG, "이미 네비게이션 완료 - 중복 이동 방지")
            return
        }
        hasNavigated = true
        val intent = Intent(context, target).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        context.startActivity(intent)
        // 네비게이션 후 코루틴 취소하여 추가 실행 방지
        currentJob?.cancel()
    }
    
    private fun safeCallOnComplete(onLoadingComplete: () -> Unit) {
        if (!isCompleteCalled) {
            isCompleteCalled = true
            onLoadingComplete()
        } else {
            Log.w(TAG, "onLoadingComplete 이미 호출됨 - 중복 호출 방지")
        }
    }

    fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        coroutineScope.cancel()
        hasNavigated = false
        isLoadingStarted = false
        isCheckingSession = false
        isCompleteCalled = false
        Log.d(TAG, "LoadingController 정리 완료")
    }
}

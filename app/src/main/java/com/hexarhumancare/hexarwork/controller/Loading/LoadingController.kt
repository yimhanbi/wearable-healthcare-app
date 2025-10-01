package com.hexarhumancare.hexarwork.controller.Loading

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.utils.AutoLoginPrefs

class LoadingController(private val context: Context) {

    private val TAG = "LoadingController"
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private const val LOADING_DURATION = 1000L
    }

    fun startLoading(onLoadingComplete: () -> Unit) {
        Log.d(TAG, "로딩 시작")

        handler.postDelayed({
            // 자동 로그인 체크
            checkAutoLogin()
            onLoadingComplete()
        }, LOADING_DURATION)
    }

    private fun checkAutoLogin() {
        try {
            // 항상 로그인 화면으로 이동 (자동 로그인 비활성화)
            Log.d(TAG, "자동 로그인 비활성화 → 로그인 화면으로 이동")
            navigateToLogin()
            
            /* 자동 로그인 로직 (주석 처리)
            val tokenManager = SharedPreferencesTokenManager(context)
            val accessToken = tokenManager.getAccessToken()
            val refreshToken = tokenManager.getRefreshToken()

            if (!accessToken.isNullOrEmpty() && !refreshToken.isNullOrEmpty()) {
                Log.d(TAG, "저장된 토큰 발견 → 홈 화면으로 이동")
                navigateToAfterHome()
            } else {
                Log.d(TAG, "저장된 토큰 없음 → 로그인 화면으로 이동")
                navigateToLogin()
            }
            */
        } catch (e: Exception) {
            Log.e(TAG, "자동 로그인 체크 실패: ${e.message}", e)
            navigateToLogin()
        }
    }

    fun navigateToLogin() {
        Log.d(TAG, "로그인 화면으로 이동")
        val intent = Intent(context, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        context.startActivity(intent)
    }

    fun navigateToAfterHome() {
        Log.d(TAG, "홈 화면으로 이동")
        val intent = Intent(context, AfterHomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        context.startActivity(intent)
    }

    fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        Log.d(TAG, "LoadingController 정리 완료")
    }
}
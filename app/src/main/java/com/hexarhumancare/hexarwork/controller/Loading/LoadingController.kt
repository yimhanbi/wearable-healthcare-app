package com.hexarhumancare.hexarwork.controller.Loading

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.utils.SessionNavigator
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager


class LoadingController(private val context: Context) {

    private val TAG = "LoadingController"
    private val handler = Handler(Looper.getMainLooper())

    private var isStopped = false

    companion object {
        private const val LOADING_DURATION = 1000L
    }

    fun startLoading(onLoadingComplete: () -> Unit) {
        Log.d(TAG, "로딩 시작")

        handler.postDelayed({
            checkAutoLogin()
            // LoginActivity로 이동한 후 LoadingActivity 종료
            handler.postDelayed({
                onLoadingComplete()
            }, 200)
        }, LOADING_DURATION)
    }

    private fun checkAutoLogin() {
        if (isStopped) {
            Log.w(TAG, "checkAutoLogin 중단됨: LoadingController isStopped= true")
            return
        }
        try {
            // 자동 로그인 비활성화 - 항상 로그인 화면으로 이동
            Log.d(TAG, "자동 로그인 비활성화 → 로그인 화면으로 이동")
            navigateToLogin()
            /* 자동 로그인 로직 (주석 처리)
            val tokenManager = SharedPreferencesTokenManager(context)
            val access = tokenManager.getAccessToken()
            val refresh = tokenManager.getRefreshToken()

            if (!access.isNullOrEmpty() && !refresh.isNullOrEmpty()) {
                Log.d(TAG, "토큰 있음 → BeforeHome 이동")
                navigateToBeforeHome()
            } else {
                Log.d(TAG, "토큰 없음 → Login 이동")
                navigateToLogin()
            }
            */
        } catch (e: Exception) {
            Log.e(TAG, "자동 로그인 체크 실패: ${e.message}", e)
            navigateToLogin()
        }
    }

    fun navigateToLogin() {
        Log.d(TAG, "SessionNavigator로 로그인 이동 요청")
        SessionNavigator.goToLogin(context)
    }

    fun navigateToAfterHome() {
        Log.d(TAG, "홈 화면으로 이동")
        val intent = Intent(context, AfterHomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        context.startActivity(intent)
    }

    private fun navigateToBeforeHome() {
        Log.d(TAG, "BeforeHome 화면으로 이동")
        val intent = Intent(context, BeforeHomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        context.startActivity(intent)
    }

    fun cleanup() {
        isStopped = true
        handler.removeCallbacksAndMessages(null)
        Log.d(TAG, "LoadingController 정리 완료 (isStopped = true)")
    }
}

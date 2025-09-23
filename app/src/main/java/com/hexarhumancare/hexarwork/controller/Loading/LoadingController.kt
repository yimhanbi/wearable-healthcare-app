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
            // 앱 재실행 시에는 자동 이동 없이 로그인 화면으로만 진입
            // RegisterActivity에서 저장된 자격증명을 프리필하고 사용자가 직접 로그인하도록 함
            Log.d(TAG, "자동 이동 비활성화 - 로그인 화면으로 이동")
            navigateToLogin()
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
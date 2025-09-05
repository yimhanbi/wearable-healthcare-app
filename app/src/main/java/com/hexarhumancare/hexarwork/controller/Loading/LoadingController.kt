package com.hexarhumancare.hexarwork.controller.Loading

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hexarhumancare.hexarwork.view.Login.LoginActivity

class LoadingController(private val context: Context) {

    private val TAG = "LoadingController"
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private const val LOADING_DURATION = 1000L
    }

    fun startLoading(onLoadingComplete: () -> Unit) {
        Log.d(TAG, "로딩 시작")

        handler.postDelayed({
            onLoadingComplete()
        }, LOADING_DURATION)
    }

    fun navigateToLogin() {
        Log.d(TAG, "로그인 화면으로 이동")
        val intent = Intent(context, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        context.startActivity(intent)
    }

    fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        Log.d(TAG, "LoadingController 정리 완료")
    }
}
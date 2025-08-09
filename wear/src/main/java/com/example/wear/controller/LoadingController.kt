package com.example.wear.controller

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.wear.R
import com.example.wear.view.LoginActivity

class LoadingController(private val context: Context) {
    
    private val TAG = "LoadingController"
    private val handler = Handler(Looper.getMainLooper())
    
    companion object {
        private const val LOADING_DURATION = 3000L // 3초
    }
    
    fun startLoading(onProgressUpdate: (Int) -> Unit, onLoadingComplete: () -> Unit) {
        Log.d(TAG, "로딩 시작")
        
        var progress = 0
        val progressIncrement = 100 / ((LOADING_DURATION / 100).toInt()) // 100ms마다 진행률 증가
        
        val progressRunnable = object : Runnable {
            override fun run() {
                progress += progressIncrement
                if (progress <= 100) {
                    onProgressUpdate(progress)
                    handler.postDelayed(this, 100)
                } else {
                    onProgressUpdate(100)
                    onLoadingComplete()
                }
            }
        }
        
        handler.post(progressRunnable)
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
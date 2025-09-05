package com.hexarhumancare.hexarwork.controller.ConnectionSuccess

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity

class ConnectionSuccessController(private val context: Context) {
    
    private val TAG = "ConnectionSuccessController"
    private val handler = Handler(Looper.getMainLooper())
    
    companion object {
        private const val SUCCESS_DISPLAY_DURATION = 3000L // 3초
    }
    
    /**
     * 성공 화면 표시 시작
     * 3초 후 자동으로 홈화면으로 이동
     */
    fun startSuccessDisplay(onComplete: () -> Unit) {
        Log.d(TAG, "성공 화면 표시 시작 - 3초 후 홈화면으로 이동")
        
        handler.postDelayed({
            Log.d(TAG, "3초 경과 - 홈화면으로 이동")
            onComplete()
        }, SUCCESS_DISPLAY_DURATION)
    }
    
    /**
     * 홈화면으로 이동
     */
    fun navigateToHome() {
        Log.d(TAG, "AfterHome 화면으로 이동")
        val intent = Intent(context, AfterHomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        context.startActivity(intent)
    }
    
    /**
     * 리소스 정리
     */
    fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        Log.d(TAG, "ConnectionSuccessController 정리 완료")
    }
}



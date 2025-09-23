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
     * 다이얼로그에서 확인 버튼을 눌러야 홈화면으로 이동
     */
    fun startSuccessDisplay(onComplete: () -> Unit) {
        Log.d(TAG, "성공 화면 표시 시작 - 다이얼로그에서 확인 버튼 대기")
        // 자동 이동 제거 - 다이얼로그에서 확인 버튼을 눌러야 이동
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



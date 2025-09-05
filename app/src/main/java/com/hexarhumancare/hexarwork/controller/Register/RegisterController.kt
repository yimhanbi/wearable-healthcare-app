package com.hexarhumancare.hexarwork.controller.Register

import android.content.Context
import android.content.Intent
import android.util.Log
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.Login.LoginActivity

class RegisterController(private val context: Context) {
    
    private val TAG = "RegisterController"
    
    companion object {
        // Button click messages
        const val MSG_LOGIN_BUTTON_CLICKED = "로그인 버튼 클릭 - 홈화면으로 이동"
        const val MSG_BACK_PRESSED = "뒤로 가기 버튼 클릭 - LoginActivity로 이동"
    }
    
    /**
     * 로그인 버튼 클릭 처리
     */
    fun handleLogin() {
        Log.d(TAG, MSG_LOGIN_BUTTON_CLICKED)
        navigateToHome()
    }
    
    /**
     * 뒤로 가기 버튼 처리
     */
    fun handleBackPressed() {
        Log.d(TAG, MSG_BACK_PRESSED)
        navigateBackToLogin()
    }
    
    /**
     * 홈 화면으로 이동
     */
    private fun navigateToHome() {
        if (context is android.app.Activity) {
            val intent = Intent(context, BeforeHomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            context.startActivity(intent)
            context.finish()
        }
    }
    
    /**
     * LoginActivity로 돌아가기
     */
    private fun navigateBackToLogin() {
        if (context is android.app.Activity) {
            val intent = Intent(context, LoginActivity::class.java)
            // 뒤로 가기 시 LoginActivity로 돌아가기
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            context.startActivity(intent)
            context.finish()
        }
    }
}

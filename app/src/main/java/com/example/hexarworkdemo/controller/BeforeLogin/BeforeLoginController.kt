package com.example.hexarworkdemo.controller.BeforeLogin

import android.content.Context
import android.util.Log
import com.example.hexarworkdemo.utils.NavigationUtils
import com.example.hexarworkdemo.view.BeforeHome.BeforeHomeActivity
import com.example.hexarworkdemo.view.Login.LoginActivity

class BeforeLoginController(private val context: Context) {
    
    private val TAG = "BeforeLoginController"
    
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
        NavigationUtils.navigateToActivity(context, BeforeHomeActivity::class.java)
    }
    
    /**
     * LoginActivity로 돌아가기
     */
    private fun navigateBackToLogin() {
        NavigationUtils.navigateBackToActivity(context, LoginActivity::class.java)
    }
} 
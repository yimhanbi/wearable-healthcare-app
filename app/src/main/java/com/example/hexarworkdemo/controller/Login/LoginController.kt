package com.example.hexarworkdemo.controller.Login

import android.content.Context
import android.util.Log
import com.example.hexarworkdemo.MainActivity
import com.example.hexarworkdemo.utils.NavigationUtils
import com.example.hexarworkdemo.view.BeforeLogin.BeforeLoginActivity

class LoginController(private val context: Context) {
    
    private val TAG = "LoginController"
    
    companion object {
        // Button click messages
        const val MSG_LOGIN_BUTTON_CLICKED = "로그인 버튼 클릭"
        const val MSG_SIGNUP_BUTTON_CLICKED = "계정만들기 버튼 클릭"
        const val MSG_LOGIN_PROCESS_START = "로그인 처리 시작"
        const val MSG_SIGNUP_PROCESS_START = "회원가입 처리 시작"
    }
    
    /**
     * 로그인 버튼 클릭 처리
     */
    fun handleLogin() {
        Log.d(TAG, MSG_LOGIN_PROCESS_START)
        navigateToBeforeLogin()
    }
    
    /**
     * 회원가입 버튼 클릭 처리
     */
    fun handleSignup() {
        Log.d(TAG, MSG_SIGNUP_PROCESS_START)
        // 임시로 메인 화면으로 이동
        navigateToMain()
    }
    
    /**
     * BeforeLogin 화면으로 이동
     */
    private fun navigateToBeforeLogin() {
        Log.d(TAG, "BeforeLogin 화면으로 이동")
        NavigationUtils.navigateToActivitySimple(context, BeforeLoginActivity::class.java)
    }
    
    /**
     * 메인 화면으로 이동
     */
    private fun navigateToMain() {
        Log.d(TAG, "메인 화면으로 이동")
        NavigationUtils.navigateToActivity(context, MainActivity::class.java)
    }
} 
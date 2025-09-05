package com.hexarhumancare.hexarwork.controller.Login

import android.content.Context
import android.content.Intent
import android.util.Log
import com.hexarhumancare.hexarwork.view.Register.RegisterActivity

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
        try {
            navigateToRegister()
        } catch (e: Exception) {
            Log.e(TAG, "로그인 처리 중 오류 발생", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 회원가입 버튼 클릭 처리
     */
    fun handleSignup() {
        Log.d(TAG, MSG_SIGNUP_PROCESS_START)
        try {
            navigateToRegister()
        } catch (e: Exception) {
            Log.e(TAG, "회원가입 처리 중 오류 발생", e)
            e.printStackTrace()
        }
    }
    
    /**
     * Register 화면으로 이동
     */
    private fun navigateToRegister() {
        Log.d(TAG, "Register 화면으로 이동 시작")
        
        try {
            // Context가 Activity인지 확인하고 안전하게 이동
            if (context is android.app.Activity) {
                Log.d(TAG, "Context 확인 완료: ${context.javaClass.simpleName}")
                
                // 더 간단하고 안전한 방법
                val intent = Intent()
                intent.setClass(context, RegisterActivity::class.java)
                Log.d(TAG, "Intent 생성 완료: ${RegisterActivity::class.java.simpleName}")
                
                // 일반적인 화면 이동 (뒤로 가기 가능)
                context.startActivity(intent)
                Log.d(TAG, "RegisterActivity 시작 완료")
                
            } else {
                Log.e(TAG, "Context가 Activity가 아닙니다: ${context.javaClass.simpleName}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "RegisterActivity 이동 중 오류 발생", e)
            e.printStackTrace()
            throw e // 상위로 오류 전파
        }
    }
} 
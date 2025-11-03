package com.hexarhumancare.hexarwork.controller.Login

import android.content.Context
import android.content.Intent
import android.util.Log
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.Register.RegisterActivity

class LoginController(private val context: Context) {

    private val TAG = "LoginController"

    companion object {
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
            // 로그인 버튼 클릭 시 RegisterActivity로 이동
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
     * 로그인 성공 후 홈 화면 이동
     */
    private fun navigateToHome() {
        Log.d(TAG, "BeforeHome 화면으로 이동 시작")

        try {
            if (context is androidx.activity.ComponentActivity) {
                val intent = Intent(context, BeforeHomeActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(intent)
                Log.d(TAG, "BeforeHomeActivity 시작 완료")
            } else {
                Log.e(TAG, "Context가 Activity가 아닙니다: ${context.javaClass.simpleName}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "BeforeHomeActivity 이동 중 오류 발생", e)
            throw e
        }
    }

    /**
     * 회원가입 화면으로 이동
     */
    private fun navigateToRegister() {
        Log.d(TAG, "Register 화면으로 이동 시작")
        Log.d(TAG, "Context 타입: ${context.javaClass.simpleName}")

        try {
            if (context is androidx.activity.ComponentActivity) {
                Log.d(TAG, "Context가 Activity임 - Intent 생성 시작")
                val intent = Intent(context, RegisterActivity::class.java)
                Log.d(TAG, "Intent 생성 완료: ${RegisterActivity::class.java.name}")
                
                context.startActivity(intent)
                Log.d(TAG, "RegisterActivity startActivity() 호출 완료")
                Log.d(TAG, "RegisterActivity 시작 완료")
            } else {
                Log.e(TAG, "Context가 Activity가 아닙니다: ${context.javaClass.simpleName}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "RegisterActivity 이동 중 오류 발생: ${e.message}", e)
            e.printStackTrace()
            // 예외를 다시 던지지 않고 로깅만 수행
        }
    }
}

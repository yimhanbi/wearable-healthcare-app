package com.hexarhumancare.hexarwork.controller.Register

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import com.hexarhumancare.hexarwork.view.Register.RegisterActivity

class RegisterController(private val context: Context) {

    private val TAG = "RegisterController"

    companion object {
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
     * 홈 화면으로 이동 (RegisterActivity에서만 허용)
     */
    private fun navigateToHome() {
        val activity = context as? Activity ?: return

        // ✅ RegisterActivity 외에서는 실행 차단
        if (activity !is RegisterActivity) {
            Log.w(TAG, "navigateToHome 차단: 현재 Activity(${activity.javaClass.simpleName})가 RegisterActivity가 아님")
            return
        }

        // ✅ Activity 종료 상태 검사
        if (activity.isFinishing || activity.isDestroyed) {
            Log.w(TAG, "navigateToHome 중단: Activity 종료 상태 (${activity.javaClass.simpleName})")
            return
        }

        Log.d(TAG, "navigateToHome 실행 (RegisterActivity → BeforeHomeActivity)")

        // ✅ Intent 생성 및 실행
        val intent = Intent(activity, BeforeHomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        activity.startActivity(intent)
        activity.finish()
    }

    /**
     * LoginActivity로 돌아가기
     */
    private fun navigateBackToLogin() {
        val activity = context as? Activity ?: return

        if (activity.isFinishing || activity.isDestroyed) {
            Log.w(TAG, "navigateBackToLogin 중단: Activity 종료 상태 (${activity.javaClass.simpleName})")
            return
        }

        val intent = Intent(activity, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        activity.startActivity(intent)
        activity.finish()
    }
}

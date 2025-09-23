package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.util.Log


//싱글톤 객체 선언 
object AutoLoginPrefs {
    private const val PREF_NAME = "auth_prefs"
    private const val KEY_AUTO_LOGIN = "auto_login_enabled"
    private const val AUTO_LOGIN_PREFS = "auto_login_prefs"
    private const val TAG = "AutoLoginPrefs"

    fun setEnabled(context: Context, enabled: Boolean) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit().putBoolean(KEY_AUTO_LOGIN, enabled).apply()
        Log.d(TAG, "자동 로그인 설정: $enabled")
    }

    //자동 로그인 ON 저장
    fun isEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getBoolean(KEY_AUTO_LOGIN, true)
    }

    /**
     * 자동 로그인 데이터 삭제 (로그아웃 시 사용)
     */
    fun clearAutoLoginData(context: Context) {
        try {
            val sharedPreferences = context.getSharedPreferences(AUTO_LOGIN_PREFS, Context.MODE_PRIVATE)
            val editor = sharedPreferences.edit()
            editor.remove("id")
            editor.remove("pw")
            editor.remove("refresh_token")
            editor.apply()
            Log.d(TAG, "자동 로그인 데이터 삭제 완료")
        } catch (e: Exception) {
            Log.w(TAG, "자동 로그인 데이터 삭제 실패: ${e.message}")
        }
    }

    /**
     * 모든 인증 데이터 삭제 (완전 로그아웃)
     */
    fun clearAllAuthData(context: Context) {
        try {
            // 자동 로그인 데이터 삭제
            clearAutoLoginData(context)
            
            // 토큰 데이터 삭제
            val tokenManager = SharedPreferencesTokenManager(context)
            tokenManager.clearTokens()
            
            // 자동 로그인 설정 비활성화
            setEnabled(context, false)
            
            Log.d(TAG, "모든 인증 데이터 삭제 완료")
        } catch (e: Exception) {
            Log.w(TAG, "인증 데이터 삭제 실패: ${e.message}")
        }
    }
}






package com.example.hexarworkdemo.utils

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences를 사용한 토큰 관리자 구현
 * 액세스 토큰을 안전하게 저장하고 조회합니다.
 */
class SharedPreferencesTokenManager(context: Context) : TokenManager {
    
    companion object {
        private const val PREF_NAME = "hexar_work_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
    }
    
    private val sharedPreferences: SharedPreferences = context.getSharedPreferences(
        PREF_NAME, 
        Context.MODE_PRIVATE
    )
    
    override fun saveAccessToken(token: String) {
        sharedPreferences.edit()
            .putString(KEY_ACCESS_TOKEN, token)
            .apply()
    }
    
    override fun getAccessToken(): String? {
        return sharedPreferences.getString(KEY_ACCESS_TOKEN, null)
    }
    
    override fun clearAccessToken() {
        sharedPreferences.edit()
            .remove(KEY_ACCESS_TOKEN)
            .apply()
    }
    
    override fun hasAccessToken(): Boolean {
        return getAccessToken() != null
    }
}

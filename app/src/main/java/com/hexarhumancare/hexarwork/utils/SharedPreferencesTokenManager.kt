package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

 // SharedPreferences를 사용한 토큰 관리자 구현 
class SharedPreferencesTokenManager(context: Context) : TokenManager {

    companion object {
        private const val PREF_NAME = "auth_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
    }

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private val TAG = "TokenManager"

    private fun mask(token: String?): String {
        if (token.isNullOrEmpty()) return "null"
        val head = token.take(6)
        return "$head... (len=${token.length})"
    }

    // 
    override fun saveAccessToken(token: String) {
        sharedPreferences.edit().putString(KEY_ACCESS_TOKEN, token).apply()
        try {
            Log.i(TAG, "saveAccessToken: ${mask(token)}")
        } catch (_: Exception) {}
    }

    override fun getAccessToken(): String? {
        return sharedPreferences.getString(KEY_ACCESS_TOKEN, null)
    }

    override fun saveRefreshToken(token: String) {
        sharedPreferences.edit().putString(KEY_REFRESH_TOKEN, token).apply()
        try {
            Log.i(TAG, "saveRefreshToken: ${mask(token)}")
        } catch (_: Exception) {}
    }

    override fun getRefreshToken(): String? {
        return sharedPreferences.getString(KEY_REFRESH_TOKEN, null)
    }

    override fun clearTokens() {
        sharedPreferences.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
        try {
            Log.w(TAG, "clearTokens: access/refresh removed")
        } catch (_: Exception) {}
    }

    override fun hasValidTokens(): Boolean {
        return !getAccessToken().isNullOrEmpty() && !getRefreshToken().isNullOrEmpty()
    }
}

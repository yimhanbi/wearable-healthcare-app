package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenRequest
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import kotlinx.coroutines.runBlocking

/**
 * SharedPreferences를 사용한 토큰 관리 구현체
 * - AccessToken / RefreshToken 저장, 갱신, 유효성 검사
 * - Refresh 실패 시 LoginActivity로 리다이렉트
 */
class SharedPreferencesTokenManager(private val context: Context) : TokenManager {

    companion object {
        private const val PREF_NAME = "auth_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_REGISTERED_DEVICE_ID = "registered_device_id"
    }

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // -----------------------------
    // 기본 토큰 관리
    // -----------------------------
    override fun saveAccessToken(token: String) {
        sharedPreferences.edit().putString(KEY_ACCESS_TOKEN, token).apply()
    }

    override fun getAccessToken(): String? {
        return sharedPreferences.getString(KEY_ACCESS_TOKEN, null)
    }

    override fun saveRefreshToken(token: String) {
        sharedPreferences.edit().putString(KEY_REFRESH_TOKEN, token).apply()
    }

    override fun getRefreshToken(): String? {
        return sharedPreferences.getString(KEY_REFRESH_TOKEN, null)
    }

    override fun clearTokens() {
        sharedPreferences.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
    }

    override fun hasValidTokens(): Boolean {
        return !getAccessToken().isNullOrEmpty() && !getRefreshToken().isNullOrEmpty()
    }


    // AccessToken 갱신 로직
    override suspend fun refreshAccessToken(): Result<String> {
        val refreshToken = getRefreshToken()
        val accessToken = getAccessToken()

        if (refreshToken.isNullOrEmpty() || accessToken.isNullOrEmpty()) {
            Log.w("TokenManager", "토큰 누락 → 로그인 필요")
            forceLogout()
            return Result.failure(Exception("No token found"))
        }

        return try {
            val apiService: HexarWorkApiService =
                NetworkUtils.getHexarWorkApiService(context)

            val request = RefreshTokenRequest(
                access_token = accessToken,
                refresh_token = refreshToken
            )

            val response = apiService.refreshToken(request)

            if (response.isSuccessful) {
                val body = response.body()?.body
                val newAccess = body?.access_token
                val newRefresh = body?.refresh_token ?: refreshToken

                if (!newAccess.isNullOrEmpty()) {
                    saveAccessToken(newAccess)
                    saveRefreshToken(newRefresh)
                    Log.d("TokenManager", "ccessToken 갱신 완료")
                    Result.success(newAccess)
                } else {
                    Log.e("TokenManager", "AccessToken 비어 있음 → 로그인 필요")
                    forceLogout()
                    Result.failure(Exception("Empty access token"))
                }
            } else {
                Log.e("TokenManager", "Refresh 실패: ${response.code()}")
                forceLogout()
                Result.failure(Exception("Refresh failed: ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("TokenManager", "Refresh 중 오류: ${e.message}")
            forceLogout()
            Result.failure(e)
        }
    }

    override fun forceLogout() {
        try {
            clearTokens()
            clearRegisteredDeviceId()

            Log.w(
                "TokenManager",
                "세션 만료 → LoginActivity로 이동 준비 (Context: ${context.javaClass.simpleName})"
            )

            val intent = Intent(context, LoginActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }

            when (context) {
                is android.app.Activity -> {
                    // Activity context일 때: 안전하게 전환
                    context.startActivity(intent)
                    context.finish()
                    Log.d("TokenManager", "Activity Context에서 Logout 처리 완료")
                }

                else -> {
                    // ApplicationContext일 때
                    context.startActivity(intent)
                    Log.d("TokenManager", "Application Context에서 Logout 처리 완료")
                }
            }

        } catch (e: Exception) {
            Log.e("TokenManager", "LoginActivity 이동 실패: ${e.message}", e)
        }
    }


    // 기기 ID 관리
    override fun saveRegisteredDeviceId(deviceId: Int) {
        sharedPreferences.edit().putInt(KEY_REGISTERED_DEVICE_ID,deviceId).apply()
        Log.d("TokenManager","기기 ID 저장: $deviceId")
    }

    override fun getRegisteredDeviceId(): Int? {
        val id = sharedPreferences.getInt(KEY_REGISTERED_DEVICE_ID, -1)
        return if (id != -1) id else null
    }

    override fun clearRegisteredDeviceId() {
        sharedPreferences.edit().remove(KEY_REGISTERED_DEVICE_ID).apply()
        Log.d("TokenManager", "기기 ID 삭제 완료")
    }

    // 토큰 유효성 검사 (ping API 없으므로 단순 갱신 시도)
    // -----------------------------
    fun validateToken() {
        runBlocking {
            try {
                val result = this@SharedPreferencesTokenManager.refreshAccessToken()
                if (result.isSuccess)
                    Log.d("TokenManager", "AccessToken 자동 갱신 성공")
                else
                    Log.e("TokenManager", "AccessToken 갱신 실패 → 로그인 필요")
            } catch (e: Exception) {
                Log.e("TokenManager", "validateToken 중 오류: ${e.message}")
            }
        }
    }

}

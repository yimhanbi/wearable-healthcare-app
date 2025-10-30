package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.util.Log
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class TokenAuthenticator(
    private val context: Context
) : Authenticator {

    companion object {
        private const val BASE_URL = "http://211.188.57.171:5000/"
    }

    // ✅ 401 Unauthorized 발생 시 자동 호출
    override fun authenticate(route: Route?, response: Response): Request? {
        Log.w("TokenAuthenticator", "401 발생 → Refresh Token 시도")

        return runBlocking {
            val result = getUpdatedToken(context)

            if (result != null) {
                Log.d("TokenAuthenticator", "새 토큰 발급 성공 → 요청 재시도")
                response.request.newBuilder()
                    .removeHeader("authorization")
                    .addHeader("authorization", "Bearer $result")
                    .build()
            } else {
                Log.e("TokenAuthenticator", "토큰 갱신 실패 → null 반환 (무한 루프 방지)")
                null
            }
        }
    }

    private suspend fun getUpdatedToken(context: Context): String? {
        val sharedPrefs = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val refreshToken = sharedPrefs.getString("refresh_token", null)
        val accessToken = sharedPrefs.getString("access_token", null)

        if (refreshToken.isNullOrEmpty() || accessToken.isNullOrEmpty()) {
            Log.e("TokenAuthenticator", "저장된 토큰 없음 → 로그인 필요")
            return null
        }

        return try {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            val api = retrofit.create(HexarWorkApiService::class.java)

            val response = api.refreshToken(
                RefreshTokenRequest(
                    access_token = accessToken,
                    refresh_token = refreshToken
                )
            )

            if (response.isSuccessful) {
                val body = response.body()?.body
                val newAccessToken = body?.access_token ?: return null
                val newRefreshToken = body.refresh_token ?: refreshToken

                sharedPrefs.edit().apply {
                    putString("access_token", newAccessToken)
                    putString("refresh_token", newRefreshToken)
                    apply()
                }

                Log.d("TokenAuthenticator", "AccessToken 갱신 완료 ")
                newAccessToken
            } else {
                Log.e("TokenAuthenticator", "갱신 실패: ${response.code()}")
                null
            }
        } catch (e: Exception) {
            Log.e("TokenAuthenticator", "Refresh 실패: ${e.message}")
            null
        }
    }
}

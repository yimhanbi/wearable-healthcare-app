package com.hexarhumancare.hexarwork.utils

import android.util.Log
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenRequest
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

class AuthInterceptor(
    private val tokenManager: TokenManager,
    private val baseUrl: String = "http://211.188.57.171:5000/"
) : Interceptor {

    private val TAG = "AuthInterceptor"

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()


        val accessToken = tokenManager.getAccessToken()
        val requestWithToken = if (!accessToken.isNullOrEmpty()) {
            originalRequest.newBuilder()
                .removeHeader("authorization")
                .addHeader("authorization", "Bearer $accessToken")
                .build()
        } else {
            originalRequest
        }

        val response = chain.proceed(requestWithToken)

        // 401 응답이면 토큰 갱신 후 재시도
        if (response.code == 401) {
            Log.w(TAG, "401 발생 → 토큰 갱신 시도")
            response.close()

            val newResponse = refreshTokenAndRetry(originalRequest, chain)
            return newResponse
        }
        return response
    }

    private fun refreshTokenAndRetry(
        originalRequest: okhttp3.Request,
        chain: Interceptor.Chain
    ): Response {
        return try {
            val accessToken = tokenManager.getAccessToken()
            val refreshToken = tokenManager.getRefreshToken()

            if (refreshToken.isNullOrEmpty()) {
                Log.w(TAG, "RefreshToken이 없어서 갱신 불가")
                return createUnauthorizedResponse(originalRequest)
            }
            // 토큰 갱신 API 호출
            val refreshResponse = refreshToken(accessToken ?: "", refreshToken)

            if (refreshResponse.isSuccessful) {
                val refreshBody = refreshResponse.body()
                if (refreshBody != null && refreshBody.code == 200) {
                    // 새 토큰 저장
                    tokenManager.saveAccessToken(refreshBody.body.access_token)
                    tokenManager.saveRefreshToken(refreshBody.body.refresh_token)

                    Log.i(TAG, "토큰 갱신 성공 → 원래 요청 재시도")

                    // 새 토큰으로 원래 요청 재시도
                    val newRequest = originalRequest.newBuilder()
                        .removeHeader("authorization")
                        .addHeader("authorization", "Bearer ${refreshBody.body.access_token}")
                        .build()

                    return chain.proceed(newRequest)
                }
            }

            Log.w(TAG, "토큰 갱신 실패")
            createUnauthorizedResponse(originalRequest)

        } catch (e: Exception) {
            Log.e(TAG, "토큰 갱신 중 오류: ${e.message}")
            createUnauthorizedResponse(originalRequest)
        }
    }

    private fun refreshToken(
        accessToken: String,
        refreshToken: String
    ): retrofit2.Response<ApiResponse<com.hexarhumancare.hexarwork.model.auth.RefreshTokenResponse>> {
        return runBlocking {
            val retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
            val apiService = retrofit.create(HexarWorkApiService::class.java)
            apiService.refreshToken(RefreshTokenRequest(accessToken, refreshToken))
        }
    }

    private fun createUnauthorizedResponse(originalRequest: okhttp3.Request): Response {
        return Response.Builder()
            .request(originalRequest)
            .protocol(originalRequest.url.scheme?.let { okhttp3.Protocol.get(it) } ?: okhttp3.Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body(okhttp3.ResponseBody.create(null, ""))
            .build()
    }
}
package com.hexarhumancare.hexarwork.model.api

import com.hexarhumancare.hexarwork.model.auth.AuthRequest
import com.hexarhumancare.hexarwork.model.auth.AuthResponse
import com.hexarhumancare.hexarwork.model.auth.CreateUserResponse
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenRequest
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenResponse
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import com.hexarhumancare.hexarwork.model.user.CreateUserRequest
import com.hexarhumancare.hexarwork.model.user.UserProfileResponse
import com.hexarhumancare.hexarwork.model.health.HealthDataRequest
import com.hexarhumancare.hexarwork.model.health.RPEPredictionRequest
import com.hexarhumancare.hexarwork.model.health.RPEPredictionResponse
import com.hexarhumancare.hexarwork.model.health.HealthDataBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT

/**
 * HexarWork API 서비스 인터페이스
 * 사용자 프로필 조회 등의 API 엔드포인트를 정의합니다.
 */
interface HexarWorkApiService {

    /**
     * 사용자 프로필 조회 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @return 사용자 프로필 응답
     */
    @GET("user/profile")
    suspend fun getUserProfile(
        @Header("authorization") authorization: String
    ): Response<ApiResponse<UserProfileResponse>>


    /**
     * 사용자 생성 API
     * @param request 사용자 생성 요청 데이터
     * @return 사용자 생성 응답
     */
    @PUT("user/create")
    suspend fun createUser(
        @Body request: CreateUserRequest,
        @Header("Content-Type") contentType: String  = "application/json"
    ): Response<ApiResponse<CreateUserResponse>>


    /**
     * 사용자 인증 API
     * @param request 사용자 인증 요청 데이터 (전화번호, 비밀번호, FCM 토큰)
     * @return 사용자 생성 응답 (Access Token, Refresh Token)
     */
    @POST("user/auth")
    suspend fun authenticate(
        @Body request: AuthRequest,
        @Header("Content-Type") contentType: String  = "application/json"
    ): Response<ApiResponse<AuthResponse>>


    @POST("user/token/refresh")
    suspend fun refreshToken(
        @Body request: RefreshTokenRequest,
        @Header("Content-Type") contentType: String = "application/json"
    ): Response<ApiResponse<RefreshTokenResponse>>


    @PUT("health/create")
    suspend fun saveHealthData(
        @Header("authorization") authorization: String,
        @Body request: HealthDataRequest
    ): Response<ApiResponse<Any>>

    @GET("health/last/one")
    suspend fun getLatestHealthData(
        @Header("authorization") authorization: String
    ): Response<ApiResponse<HealthDataBody>>

    /**
     * RPE 예측 API
     * @param request RPE 예측 요청 데이터
     * @return RPE 예측 응답 (서버가 직접 RPEPredictionResponse 반환)
     */
    @POST("predict")
    suspend fun predictRPE(
        @Body request: RPEPredictionRequest
    ): Response<RPEPredictionResponse>

}
package com.example.hexarworkdemo.model

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PUT
import retrofit2.http.POST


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




}

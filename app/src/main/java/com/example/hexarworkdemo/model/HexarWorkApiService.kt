package com.example.hexarworkdemo.model

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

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
}

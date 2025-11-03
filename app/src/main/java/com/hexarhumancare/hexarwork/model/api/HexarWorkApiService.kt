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
import com.hexarhumancare.hexarwork.model.fcm.FcmTokenRequest
import com.hexarhumancare.hexarwork.model.location.LocationCreateRequest
import com.hexarhumancare.hexarwork.model.device.CreateDeviceRequest
import com.hexarhumancare.hexarwork.model.device.CreateDeviceResponse
import com.hexarhumancare.hexarwork.model.device.DeviceResponse
import com.hexarhumancare.hexarwork.model.device.DeviceByUuidResponse
import com.hexarhumancare.hexarwork.model.device.RegisterDeviceRequest
import com.hexarhumancare.hexarwork.model.device.RegisterDeviceResponse
import com.hexarhumancare.hexarwork.model.device.RegisteredDeviceOneResponse
import com.hexarhumancare.hexarwork.utils.LumbarCreateRequest
import com.hexarhumancare.hexarwork.utils.LumbarCreateResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query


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

    /**
     * 건강 데이터 관리 API
     * @param request 사용자 인증 요청 데이터
     * @return 사용자 생성 응답 (Access Token, Refresh Token)
     */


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
     * @param request RPE 예측 요청 데이터 (hr, rr, hr_diff, rr_diff)
     * @return RPE 예측 응답 (predicted_rpe, confidence, timestamp)
     */
    @POST("predict")
    @Headers("Content-Type: application/json")
    suspend fun predictRPE(
        @Body request: RPEPredictionRequest
    ): Response<RPEPredictionResponse>


    /**
     * 허리각도 데이터 생성/수정 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @param request 허리각도 생성 요청 데이터 (fe, lb, rot, rpe)
     * @return 허리각도 생성 응답
     */
    @PUT("lumbar/create")
    suspend fun createLumbarData(
        @Header("authorization") authorization: String,
        @Body request: LumbarCreateRequest
    ): Response<LumbarCreateResponse>

    /**
     * FCM 토큰 전송 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @param request FCM 토큰 전송 요청 데이터
     * @return FCM 토큰 전송 응답
     */
    @POST("user/fcm-token")
    suspend fun sendFcmToken(
        @Header("authorization") authorization: String,
        @Body request: FcmTokenRequest
    ): Response<ApiResponse<Any>>

    /**
     * 위치 저장 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @param request 위도/경도 요청 본문
     */
    @PUT("location/create")
    suspend fun createLocation(
        @Header("authorization") authorization: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: LocationCreateRequest
    ): Response<ApiResponse<Any>>

    /**
     * 기기 추가 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @param request 기기 생성 요청 데이터 (uuid, name)
     * @return 기기 생성 응답
     */
    @PUT("device/create")
    @Headers("Content-Type: application/json")
    suspend fun createDevice(
        @Header("authorization") authorization: String,
        @Body request: CreateDeviceRequest
    ): Response<ApiResponse<CreateDeviceResponse>>

    @GET("device/one/id")
    suspend fun getDeviceById(
        @Header("authorization") authorization: String,
        @Query("device_id") deviceId: Int
    ): Response<DeviceResponse>

    /**
     * UUID 기반 단일 기기 조회 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @param uuid 기기 UUID
     * @return 기기 조회 응답
     */
    @GET("device/one/uuid")
    suspend fun getDeviceByUuid(
        @Header("authorization") authorization: String,
        @Query("uuid") uuid: String
    ): Response<ApiResponse<DeviceByUuidResponse>>

    /**
     * 등록된 기기 추가 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     * @param request 기기 등록 요청 데이터 (device_id)
     * @return 기기 등록 응답
     */
    @PUT("device/regist/create")
    @Headers(
        "Content-Type: application/json",
        "Accept: application/json"
    )
    suspend fun registerDevice(
        @Header("authorization") authorization: String,
        @Body request: RegisterDeviceRequest
    ): Response<ApiResponse<RegisterDeviceResponse>>

    /**
     * 사용자 AccessToken 기반 등록된 단일 기기 조회 API
     * @param authorization Bearer 토큰 (예: "Bearer {AccessToken}")
     */
    @GET("device/regist/one/token")
    suspend fun getRegisteredDevice(
        @Header("authorization") authorization: String
    ): Response<ApiResponse<RegisteredDeviceOneResponse>>

}
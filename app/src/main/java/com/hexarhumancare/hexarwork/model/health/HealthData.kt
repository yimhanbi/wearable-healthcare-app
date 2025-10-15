package com.hexarhumancare.hexarwork.model.health

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

data class HealthDataRequest(
    val heart_rate: Int,
    val respiratory_rate: Int,
    val body_temperature: Double,
    val ambient_temperature: Double,
    val rpe: Int? = null
)

data class HealthDataResponse(
    val code: Int,
    val message: String,
    val body: Any? = null
)

// 건강 데이터 조회용 데이터 클래스
data class HealthData(
    val id: Int,
    val heart_rate: Int,
    val respiratory_rate: Int,
    val body_temperature: Double,
    val ambient_temperature: Double,
    val rpe: Int? = null,
    val createdAt: String
)

// 건강 데이터 조회 응답
data class HealthDataGetResponse(
    val code: Int,
    val message: String,
    val body: HealthDataBody
)

data class HealthDataBody(
    val health: HealthData
)

// RPE 예측 요청 데이터 (워치 기반): hr, rr, hr_diff, rr_diff
data class RPEPredictionRequest(
    val hr: Int,
    val rr: Int,
    val hr_diff: Int,
    val rr_diff: Int
)

// RPE 예측 응답 데이터 (1-3 범위)
data class RPEPredictionResponse(
    val predicted_rpe: Int,  // 1-3 범위
    val confidence: Double,
    val timestamp: String? = null  // nullable로 변경
)




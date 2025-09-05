package com.hexarhumancare.hexarwork.model.health

data class HealthDataRequest(
    val heart_rate: Int,
    val respiratory_rate: Int,
    val body_temperature: Double,
    val ambient_temperature: Double,
    val lumbar_angle: Double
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
    val lumbar_angle: Double,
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

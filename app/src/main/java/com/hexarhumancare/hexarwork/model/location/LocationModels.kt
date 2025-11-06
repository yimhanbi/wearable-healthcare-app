package com.hexarhumancare.hexarwork.model.location

/**
 * 위치 저장 요청 모델
 * - latitude: 위도
 * - longitude: 경도
 */
data class LocationCreateRequest(
    val latitude: Double,
    val longitude: Double,
    val count: Int
)



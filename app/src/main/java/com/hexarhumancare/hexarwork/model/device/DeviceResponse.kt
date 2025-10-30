package com.hexarhumancare.hexarwork.model.device

import com.google.gson.annotations.SerializedName

/**
 * 기기 단일 조회 API 응답 모델 (/device/one/id)
 */
data class DeviceResponse(
    @SerializedName("code")
    val code: Int,

    @SerializedName("message")
    val message: String,

    @SerializedName("body")
    val body: DeviceBody?
)

/**
 * 응답 body 안의 기기 정보 래퍼
 */
data class DeviceBody(
    @SerializedName("device")
    val device: Device?
)

/**
 * 실제 기기 정보 데이터 클래스
 */
data class Device(
    @SerializedName("id")
    val id: Int,

    @SerializedName("name")
    val name: String,

    @SerializedName("uuid")
    val uuid: String,

    @SerializedName("createdAt")
    val createdAt: String?,

    @SerializedName("updatedAt")
    val updatedAt: String?,

    @SerializedName("deletedAt")
    val deletedAt: String?
)

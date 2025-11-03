package com.hexarhumancare.hexarwork.model.device

import com.google.gson.annotations.SerializedName

/**
 * UUID 기반 기기 조회 응답 데이터 클래스
 * { "device": { id, name, uuid, createdAt, updatedAt, deletedAt } }
 */
data class DeviceByUuidResponse(
    @SerializedName("device")
    val device: Device?
)


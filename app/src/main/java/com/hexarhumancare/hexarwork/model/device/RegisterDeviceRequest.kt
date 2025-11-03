package com.hexarhumancare.hexarwork.model.device

import com.google.gson.annotations.SerializedName

/**
 * 등록된 기기 추가 요청 데이터 클래스
 * @param deviceId 기기 ID
 */
data class RegisterDeviceRequest(
    @SerializedName("device_id")
    val deviceId: Int
)


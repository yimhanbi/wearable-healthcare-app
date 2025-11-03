package com.hexarhumancare.hexarwork.model.device

import com.google.gson.annotations.SerializedName

data class RegisteredDevice(
    @SerializedName("id")
    val id: Int,

    @SerializedName("device_id")
    val deviceId: Int,

    @SerializedName("user_id")
    val userId: Int,

    @SerializedName("createdAt")
    val createdAt: String?,

    @SerializedName("updatedAt")
    val updatedAt: String?,

    @SerializedName("deletedAt")
    val deletedAt: String?
)

data class RegisteredDeviceOneResponse(
    @SerializedName("regist_device")
    val registDevice: RegisteredDevice?
)



package com.hexarhumancare.hexarwork.utils

/**
 * 토큰 관리 인터페이스
 */
interface TokenManager {
    fun saveAccessToken(token: String)
    fun getAccessToken(): String?
    fun saveRefreshToken(token: String)
    fun getRefreshToken(): String?
    fun clearTokens()
    fun hasValidTokens(): Boolean
    suspend fun refreshAccessToken(): Result<String>


    fun saveRegisteredDeviceId(deviceId: Int)
    fun getRegisteredDeviceId(): Int?
    fun clearRegisteredDeviceId()


    fun forceLogout()
}
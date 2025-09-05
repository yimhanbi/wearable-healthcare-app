package com.hexarhumancare.hexarwork.utils

/**
 * TokenManager 인터페이스
 */
interface TokenManager {
    fun saveAccessToken(token: String)
    fun getAccessToken(): String?
    fun saveRefreshToken(token: String)
    fun getRefreshToken(): String?
    fun clearTokens()
    fun hasValidTokens(): Boolean
}
package com.example.hexarworkdemo.utils

/**
 * 토큰 관리 인터페이스
 * 액세스 토큰의 저장, 조회, 삭제를 담당합니다.
 */
interface TokenManager {
    
    /**
     * 액세스 토큰을 저장합니다.
     * @param token 저장할 액세스 토큰
     */
    fun saveAccessToken(token: String)
    
    /**
     * 저장된 액세스 토큰을 조회합니다.
     * @return 저장된 액세스 토큰, 없으면 null
     */
    fun getAccessToken(): String?
    
    /**
     * 저장된 액세스 토큰을 삭제합니다.
     */
    fun clearAccessToken()
    
    /**
     * 액세스 토큰이 존재하는지 확인합니다.
     * @return 토큰이 존재하면 true, 없으면 false
     */
    fun hasAccessToken(): Boolean
}


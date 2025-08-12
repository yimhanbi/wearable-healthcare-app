package com.example.hexarworkdemo.view.UserScreen

import com.example.hexarworkdemo.model.User

/**
 * 사용자 프로필 화면 뷰 인터페이스
 * 컨트롤러와 뷰 간의 계약을 정의합니다.
 */
interface UserProfileView {
    
    /**
     * 로딩 상태를 표시합니다.
     */
    fun showLoading()
    
    /**
     * 로딩 상태를 숨깁니다.
     */
    fun hideLoading()
    
    /**
     * 사용자 프로필 정보를 표시합니다.
     * @param user 표시할 사용자 정보
     */
    fun showUserProfile(user: User)
    
    /**
     * 에러 메시지를 표시합니다.
     * @param message 표시할 에러 메시지
     */
    fun showError(message: String)
    
    /**
     * 로그인 화면으로 리다이렉트합니다.
     * 토큰이 유효하지 않거나 만료된 경우 호출됩니다.
     */
    fun redirectToLogin()
}

package com.hexarhumancare.hexarwork.view.UserScreen

import com.hexarhumancare.hexarwork.model.user.User

// 사용자 프로필 조회 전용
interface UserProfileView {
    fun showLoading()
    fun hideLoading()
    fun showUserProfile(user: User)
    fun showError(message: String)
    fun redirectToLogin()
    fun clearErrors()
}
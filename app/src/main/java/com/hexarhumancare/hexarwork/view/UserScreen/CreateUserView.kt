package com.hexarhumancare.hexarwork.view.UserScreen

interface CreateUserView {
    fun showLoading()
    fun hideLoading()
    fun showValidationErrors(errors: List<String>)
    fun showCreateSuccess()
    fun showCreateError(message: String)
    fun navigateToLogin()
    fun clearErrors()
}
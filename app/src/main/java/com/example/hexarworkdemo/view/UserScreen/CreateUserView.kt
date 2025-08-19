package com.example.hexarworkdemo.view.UserScreen

interface CreateUserView {
    fun showLoading()
    fun hideLoading()
    fun showValidationErrors(errors: List<String>)
    fun showCreateSuccess()
    fun showCreateError(message: String)
    fun navigateToLogin()
    fun clearErrors()
}
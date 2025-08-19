package com.example.hexarworkdemo.view.UserScreen

interface AuthView {
    fun showLoading()
    fun hideLoading()
    fun showValidationErrors(errors: List<String>)
    fun showAuthSuccess()
    fun showAuthError(message: String)
    fun navigateToAfterHome()
    fun clearErrors()

}
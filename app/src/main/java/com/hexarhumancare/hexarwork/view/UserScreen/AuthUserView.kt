package com.hexarhumancare.hexarwork.view.UserScreen

interface AuthView {
    fun showLoading()
    fun hideLoading()
    fun showValidationErrors(errors: List<String>)
    fun showAuthSuccess()
    fun showAuthError(message: String)
    fun navigateToAfterHome()
    fun clearErrors()

}
package com.hexarhumancare.hexarwork.controller.UserScreen

import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.user.UserModel
import com.hexarhumancare.hexarwork.utils.TokenManager
import com.hexarhumancare.hexarwork.view.UserScreen.UserProfileView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

// Controller Interface
interface UserProfileController {
    fun loadUserProfile()
    fun refreshUserProfile()
    fun onDestroy()
}

// Controller Implementation
class UserProfileControllerImpl(
    private val view: UserProfileView,
    private val model: UserModel,
    private val tokenManager: TokenManager
) : UserProfileController {

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun loadUserProfile() {
        val accessToken = tokenManager.getAccessToken()
        if (accessToken.isNullOrEmpty()) {
            view.redirectToLogin()
            return
        }

        fetchUserProfile(accessToken)
    }

    override fun refreshUserProfile() {
        loadUserProfile()
    }

    private fun fetchUserProfile(accessToken: String) {
        job?.cancel()
        job = scope.launch {
            view.showLoading()

            try {
                model.getUserProfile(accessToken)
                    .onSuccess { user ->
                        view.hideLoading()
                        view.showUserProfile(user)
                    }
                    .onFailure { exception ->
                        view.hideLoading()
                        handleError(exception)
                    }
            } catch (e: Exception) {
                view.hideLoading()
                view.showError("Unexpected error: ${e.message}")
            }
        }
    }

    private fun handleError(exception: Throwable) {
        val errorMessage = when (exception) {
            is ApiException.BadRequestException -> {
                if (exception.message?.contains("Access Token") == true) {
                    view.redirectToLogin()
                    return
                }
                "잘못된 요청: ${exception.message}"
            }
            is ApiException.NotFoundException -> "사용자를 찾을 수 없습니다"
            is ApiException.ServerException -> "서버 오류: ${exception.message}"
            is ApiException.NetworkException -> "네트워크 오류: ${exception.message}"
            else -> "알 수 없는 오류: ${exception.message}"
        }
        view.showError(errorMessage)
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
    }
}
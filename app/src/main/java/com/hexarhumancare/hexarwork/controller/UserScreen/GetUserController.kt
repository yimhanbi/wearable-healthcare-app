package com.hexarhumancare.hexarwork.controller.UserScreen

import android.util.Log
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
    fun loadUserProfile(showLoading: Boolean = true, isBackground: Boolean = false)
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
    private val TAG = "UserProfileController"
    private var isLoading = false

    override fun loadUserProfile(showLoading: Boolean, isBackground: Boolean) {
        val accessToken = tokenManager.getAccessToken()
        if (accessToken.isNullOrEmpty()) {
            view.redirectToLogin()
            return
        }
        if (isLoading) {
            try { Log.d(TAG, "loadUserProfile: already loading, skip") } catch (_: Exception) {}
            return
        }
        fetchUserProfile(accessToken, showLoading, isBackground)
    }

    override fun refreshUserProfile() {
        loadUserProfile(showLoading = false, isBackground = true)
    }

    private fun fetchUserProfile(accessToken: String, showLoading: Boolean, isBackground: Boolean) {
        job?.cancel()
        job = scope.launch {
            isLoading = true
            if (showLoading) view.showLoading()

            try {
                try { Log.d(TAG, "fetchUserProfile: calling API") } catch (_: Exception) {}
                model.getUserProfile(accessToken)
                    .onSuccess { user ->
                        if (showLoading) view.hideLoading()
                        try { Log.d(TAG, "fetchUserProfile: success - user id=${'$'}{user.id}") } catch (_: Exception) {}
                        view.showUserProfile(user)
                    }
                    .onFailure { exception ->
                        if (showLoading) view.hideLoading()
                        handleError(exception, isBackground)
                    }
            } catch (e: Exception) {
                if (showLoading) view.hideLoading()
                if (!isBackground) view.showError("Unexpected error: ${'$'}{e.message}")
            } finally {
                isLoading = false
            }
        }
    }

    private fun handleError(exception: Throwable, isBackground: Boolean) {
        val errorMessage = when (exception) {
            is ApiException.BadRequestException -> {
                if (exception.message?.contains("Access Token") == true) {
                    view.redirectToLogin()
                    return
                }
                "잘못된 요청: ${exception.message}"
            }
            is ApiException.NotFoundException -> {
                if (!isBackground) view.showError("사용자가 존재하지 않습니다")
                return
            }
            is ApiException.ServerException -> "서버 오류: ${exception.message}"
            is ApiException.NetworkException -> "네트워크 오류: ${exception.message}"
            else -> "알 수 없는 오류: ${exception.message}"
        }
        if (!isBackground) view.showError(errorMessage)
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
    }
}
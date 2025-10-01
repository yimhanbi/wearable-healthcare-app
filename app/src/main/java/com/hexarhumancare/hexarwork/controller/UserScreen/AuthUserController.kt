package com.hexarhumancare.hexarwork.controller.UserScreen

import android.util.Log
import com.hexarhumancare.hexarwork.model.auth.AuthModel
import com.hexarhumancare.hexarwork.model.auth.AuthRequest
import com.hexarhumancare.hexarwork.model.auth.AuthResponse
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenRequest
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.view.UserScreen.AuthView
import kotlinx.coroutines.*

interface AuthController {
    fun authenticate(phone: String, password: String)
    fun refreshToken()
    fun onDestroy()
}

class AuthControllerImpl(
    private val view: AuthView,
    private val model: AuthModel,
    private val tokenManager: SharedPreferencesTokenManager
) : AuthController {

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val TAG = "AuthUserController"

    override fun authenticate(phone: String, password: String) {
        view.clearErrors()

        when(val validationResult = model.validateAuthInput(phone, password)) {
            is ValidationResult.Valid -> {
                performAuthentication(phone, password)
            }
            is ValidationResult.Invalid -> {
                view.showValidationErrors(validationResult.errors)
            }
        }
    }

    private fun performAuthentication(phone: String, password: String) {
        job?.cancel()
        job = scope.launch {
            view.showLoading()

            try {
                val fcmToken = getFCMToken()
                val request = AuthRequest(
                    phone = phone.trim(),
                    password = password.trim(),
                    fcm_token = fcmToken
                )

                model.authenticate(request)
                    .onSuccess { authResponse ->
                        view.hideLoading()
                        handleAuthSuccess(authResponse)
                    }
                    .onFailure { exception ->
                        view.hideLoading()
                        handleAuthFailure(exception)
                    }
            } catch (e: Exception) {
                view.hideLoading()
                view.showAuthError("예상치 못한 오류: ${e.message}")
            }
        }
    }

    override fun refreshToken() {
        val accessToken = tokenManager.getAccessToken()
        val refreshToken = tokenManager.getRefreshToken()

        if (accessToken.isNullOrEmpty() || refreshToken.isNullOrEmpty()) {
            view.showAuthError("저장된 토큰이 없습니다. 다시 로그인해주세요.")
            return
        }

        job?.cancel()
        job = scope.launch {
            try {
                val request = RefreshTokenRequest(accessToken, refreshToken)

                model.refreshToken(request)
                    .onSuccess { response ->
                        handleRefreshTokenSuccess(response)
                    }
                    .onFailure { exception ->
                        handleRefreshTokenFailure(exception)
                    }
            } catch (e: Exception) {
                handleRefreshTokenFailure(e)
            }
        }
    }

    private fun handleAuthSuccess(authResponse: AuthResponse) {
        tokenManager.saveAccessToken(authResponse.access_token)
        authResponse.refresh_token?.let {
            tokenManager.saveRefreshToken(it)
        }
        try { Log.i(TAG, "handleAuthSuccess: tokens saved; navigating to AfterHome") } catch (_: Exception) {}
        view.showAuthSuccess()
        view.navigateToAfterHome()
    }

    private fun handleAuthFailure(exception: Throwable) {
        val errorMessage = when (exception) {
            is ApiException.BadRequestException -> exception.message ?: "로그인 정보를 확인해주세요."
            is ApiException.NotFoundException -> "사용자가 존재하지 않습니다"
            is ApiException.ServerException -> exception.message ?: "서버 오류가 발생했습니다"
            is ApiException.NetworkException -> exception.message ?: "네트워크 오류가 발생했습니다"
            else -> "알 수 없는 오류: ${exception.message}"
        }
        view.showAuthError(errorMessage)
    }

    private fun handleRefreshTokenSuccess(authResponse: AuthResponse) {
        tokenManager.saveAccessToken(authResponse.access_token)
        authResponse.refresh_token?.let {
            tokenManager.saveRefreshToken(it)
        }
        try { Log.i(TAG, "handleRefreshTokenSuccess: tokens refreshed and saved") } catch (_: Exception) {}
    }

    private fun handleRefreshTokenFailure(exception: Throwable) {
        tokenManager.clearTokens()
        view.showAuthError("세션이 만료되었습니다. 다시 로그인해주세요.")
        try { Log.w(TAG, "handleRefreshTokenFailure: ${'$'}{exception.message}") } catch (_: Exception) {}
    }

    private fun getFCMToken(): String {
        return "dummy_fcm_token"
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
    }
}
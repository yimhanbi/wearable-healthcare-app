package com.hexarhumancare.hexarwork.controller.UserScreen

import com.hexarhumancare.hexarwork.model.auth.CreateUserModel
import com.hexarhumancare.hexarwork.model.user.CreateUserRequest
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.view.UserScreen.CreateUserView
import kotlinx.coroutines.*

interface CreateUserController{
    fun createUser(phone: String, password: String, nickname:String)
    fun onDestroy()
}

class UserCreateControllerImpl(
    private val view: CreateUserView,
    private val model: CreateUserModel
) : CreateUserController {

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun createUser(phone: String, password: String, nickname: String) {
        view.clearErrors()

        // 입력 유효성 검사
        when (val validationResult = model.validateInput(phone, password, nickname)) {
            is ValidationResult.Valid -> {
                performCreateUser(phone, password, nickname)
            }
            is ValidationResult.Invalid -> {
                view.showValidationErrors(validationResult.errors)
            }
        }
    }

    private fun performCreateUser(phone: String, password: String, nickname: String) {
        job?.cancel()
        job = scope.launch {
            view.showLoading()

            try {
                val request = CreateUserRequest(
                    phone = phone.trim(),
                    password = password.trim(),
                    nickname = nickname.trim()
                )

                model.createUser(request)
                    .onSuccess {
                        view.hideLoading()
                        view.showCreateSuccess()
                    }
                    .onFailure { exception ->
                        view.hideLoading()
                        handleError(exception)
                    }
            } catch (e: Exception) {
                view.hideLoading()
                view.showCreateError("예상치 못한 오류: ${e.message}")
            }
        }
    }

    private fun handleError(exception: Throwable) {
        val errorMessage = when (exception) {
            is ApiException.BadRequestException -> exception.message ?: "잘못된 요청"
            is ApiException.ServerException -> exception.message ?: "서버 오류"
            is ApiException.NetworkException -> exception.message ?: "네트워크 오류"
            else -> "알 수 없는 오류: ${exception.message}"
        }
        view.showCreateError(errorMessage)
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
    }
}
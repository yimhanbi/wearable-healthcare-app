package com.hexarhumancare.hexarwork.model.auth

import com.hexarhumancare.hexarwork.model.user.ApiError
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import com.hexarhumancare.hexarwork.model.user.CreateUserRequest
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.google.gson.Gson
import retrofit2.Response

 object CreateUserResponse


// 인터페이스명 변경하여 충돌 방지
interface CreateUserModel {
    suspend fun createUser(request: CreateUserRequest): Result<CreateUserResponse>
    fun validateInput(phone: String, password: String, nickname: String): ValidationResult
}

class CreateUserModelImpl(private val apiService: HexarWorkApiService) : CreateUserModel {

    override suspend fun createUser(request: CreateUserRequest): Result<CreateUserResponse> {
        return try {
            val response = apiService.createUser(request) // request로 통일

            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body != null) {
                        Result.success(CreateUserResponse)
                    } else {
                        Result.failure(ApiException.NetworkException("응답 데이터가 없습니다"))
                    }
                }
                400 -> {
                    val errorBody = parseErrorBody(response)
                    val errorMessage = when {
                        errorBody?.not_found_param == "phone" -> "전화번호를 입력해주세요"
                        errorBody?.not_found_param == "password" -> "비밀번호를 입력해주세요"
                        errorBody?.not_found_param == "nickname" -> "닉네임을 입력해주세요"
                        errorBody?.detail_issue?.contains("중복") == true -> "이미 사용중인 정보입니다"
                        else -> errorBody?.detail_issue ?: "잘못된 요청입니다"
                    }
                    Result.failure(ApiException.BadRequestException(errorMessage))
                }
                500 -> {
                    val errorBody = parseErrorBody(response)
                    Result.failure(
                        ApiException.ServerException(
                            errorBody?.detail ?: "서버 내부 오류가 발생했습니다"
                        )
                    )
                }
                else -> {
                    Result.failure(
                        ApiException.NetworkException("알 수 없는 오류: ${response.code()}")
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(ApiException.NetworkException(e.message ?: "네트워크 오류"))
        }
    }

    override fun validateInput(phone: String, password: String, nickname: String): ValidationResult {
        val errors = mutableListOf<String>()

        // 전화번호 검증 추가
        if (phone.isBlank()) {
            errors.add("전화번호를 입력해주세요")
        } else if (!phone.matches(Regex("^01[0-9]{9}$"))) {
            errors.add("전화번호는 11자리 숫자여야 합니다")
        }

        // 비밀번호 검증 수정
        if (password.isBlank()) {
            errors.add("비밀번호를 입력해주세요")
        } else if (password.length < 6) {
            errors.add("비밀번호는 최소 6자리 이상이어야 합니다")
        }

        if (nickname.isBlank()) {
            errors.add("닉네임을 입력해주세요")
        } else if (nickname.length < 2) {
            errors.add("닉네임은 최소 2자리 이상이어야 합니다")
        }

        return if (errors.isEmpty()) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(errors)
        }
    }

    private fun parseErrorBody(response: Response<*>): ApiError? {
        return try {
            val errorJson = response.errorBody()?.string()
            if (errorJson != null) {
                val gson = Gson()
                val errorResponse = gson.fromJson(errorJson, ApiResponse::class.java)
                gson.fromJson(gson.toJson(errorResponse.body), ApiError::class.java)
            } else null
        } catch (e: Exception) {
            null
        }
    }
}
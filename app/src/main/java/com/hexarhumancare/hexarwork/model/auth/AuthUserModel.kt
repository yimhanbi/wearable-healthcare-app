package com.hexarhumancare.hexarwork.model.auth

import android.app.AlertDialog
import com.hexarhumancare.hexarwork.model.user.ApiError
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.google.gson.Gson
import retrofit2.Response

data class AuthRequest(
    val phone: String,
    val password: String,
    val fcm_token: String
)

data class AuthResponse(
    val access_token: String,
    val refresh_token: String
)

data class RefreshTokenRequest(
    val access_token: String,
    val refresh_token: String
)

data class RefreshTokenResponse(
    val access_token: String,
    val refresh_token: String
)

sealed class AuthResult {
    data class Success(val token: AuthResponse) : AuthResult()
    data class Failed(val message: String) : AuthResult()
    data class ValidationError(val errors: List<String>) : AuthResult()
}

interface AuthModel {
    suspend fun authenticate(request: AuthRequest): Result<AuthResponse>
    fun validateAuthInput(phone: String, password: String): ValidationResult
    // refresh Token 메소드 추가
    suspend fun refreshToken(request: RefreshTokenRequest): Result<AuthResponse>
}

class AuthModelImpl(private val apiService: HexarWorkApiService) : AuthModel {

    override suspend fun authenticate(request: AuthRequest): Result<AuthResponse> {
        return try {
            val response = apiService.authenticate(request)

            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body != null) {
                        Result.success(body.body)
                    } else {
                        Result.failure(ApiException.NetworkException("응답 데이터가 없습니다"))
                    }
                }

                400 -> {
                    val errorBody = parseErrorBody(response)
                    val errorMessage = when {
                        errorBody?.not_found_param == "phone" -> "전화번호를 입력해주세요"
                        errorBody?.not_found_param == "password" -> "비밀번호를 입력해주세요"
                        errorBody?.not_found_param == "fcm_token" -> "FCM 토큰 오류가 발생했습니다"
                        else -> errorBody?.detail_issue ?: "로그인 정보를 확인해주세요"
                    }
                    Result.failure(ApiException.BadRequestException(errorMessage))
                }

                404 -> {
                    Result.failure(ApiException.NotFoundException("사용자가 존재하지 않습니다"))
                }

                500 -> {
                    val errorBody = parseErrorBody(response)
                    Result.failure(
                        ApiException.ServerException(
                            errorBody?.detail ?: "서버와 통신 중 에러가 발생했습니다"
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

    // refreshToken 메소드 반환 타입 AuthResponse로 변경
    override suspend fun refreshToken(request: RefreshTokenRequest): Result<AuthResponse> {
        return try {
            val response = apiService.refreshToken(request)
            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body != null) {
                        // RefreshTokenResponse를 AuthResponse로 변환
                        val authResponse = AuthResponse(
                            access_token = body.body.access_token,
                            refresh_token = body.body.refresh_token
                        )
                        Result.success(authResponse)
                    } else {
                        Result.failure(ApiException.NetworkException("응답 데이터가 없습니다"))
                    }
                }
                400 -> {
                    val errorBody = parseErrorBody(response)
                    Result.failure(ApiException.BadRequestException("토큰 정보를 확인해주세요"))
                }
                404 -> {
                    Result.failure(ApiException.NotFoundException("유효하지 않은 토큰입니다"))
                }
                500 -> {
                    Result.failure(ApiException.ServerException("서버 오류가 발생했습니다"))
                }
                else -> {
                    Result.failure(ApiException.NetworkException("알 수 없는 오류: ${response.code()}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(ApiException.NetworkException(e.message ?: "네트워크 오류"))
        }
    }

    override fun validateAuthInput(phone: String, password: String): ValidationResult {
        val errors = mutableListOf<String>()

        if (phone.isBlank()) {
            errors.add("전화번호를 입력해주세요.")
        } else if (!phone.matches(Regex("^01[0-9]{9}$"))) {
            errors.add("전화번호는 11자리 숫자여야 합니다.")
        }

        if (password.isBlank()) {
            errors.add("비밀번호를 입력해주세요.")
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
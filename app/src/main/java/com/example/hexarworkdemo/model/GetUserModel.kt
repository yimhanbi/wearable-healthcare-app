package com.example.hexarworkdemo.model

import com.google.gson.Gson
import retrofit2.Response

// Data Models
data class ApiResponse<T>(
    val code: Int,
    val message: String,
    val body: T
)

data class UserProfileResponse(
    val user: User
)

data class User(
    val id: Int,
    val nickname: String
)

data class ApiError(
    val detail_code: Int? = null,
    val not_found_param: String? = null,
    val detail_issue: String? = null,
    val detail: String? = null
)


// Custom Exceptions
sealed class ApiException(message: String) : Exception("정보가 누락되었습니다.") {
    class BadRequestException(message: String) : ApiException("잘못된 요청입니다.")
    class NotFoundException(message: String) : ApiException("데이터를 찾을 수 없습니다.")
    class ServerException(message: String) : ApiException("서버 오류가 발생하였습니다.")
    class NetworkException(message: String) : ApiException("네트워크 오류가 발생하였습니다.")
}

// Model Interface for Data Operations
interface UserModel {
    suspend fun getUserProfile(accessToken: String): Result<User>
}

// Model Implementation
class UserModelImpl(private val apiService: HexarWorkApiService) : UserModel {

    override suspend fun getUserProfile(accessToken: String): Result<User> {
        return try {
            val response = apiService.getUserProfile(
                authorization = "Bearer $accessToken"
            )

            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body != null) {
                        Result.success(body.body.user)
                    } else {
                        Result.failure(ApiException.NetworkException("Empty response body"))
                    }
                }
                400 -> {
                    val errorBody = parseErrorBody(response)
                    Result.failure(
                        ApiException.BadRequestException(
                            errorBody?.detail_issue ?: "Bad Request"
                        )
                    )
                }
                404 -> {
                    Result.failure(ApiException.NotFoundException("User not found"))
                }
                500 -> {
                    val errorBody = parseErrorBody(response)
                    Result.failure(
                        ApiException.ServerException(
                            errorBody?.detail ?: "Internal Server Error"
                        )
                    )
                }
                else -> {
                    Result.failure(
                        ApiException.NetworkException("Unknown error: ${response.code()}")
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(ApiException.NetworkException(e.message ?: "Network error"))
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

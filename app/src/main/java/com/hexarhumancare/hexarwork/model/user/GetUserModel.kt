package com.hexarhumancare.hexarwork.model.user

import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.user.ApiException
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
// 전달된 메시지를 그대로 노출하도록 수정
sealed class ApiException(message: String) : Exception(message) {
    class BadRequestException(message: String) : ApiException(message)
    class NotFoundException(message: String) : ApiException(message)
    class ServerException(message: String) : ApiException(message)
    class NetworkException(message: String) : ApiException(message)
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

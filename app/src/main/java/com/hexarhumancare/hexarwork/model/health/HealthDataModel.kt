package com.hexarhumancare.hexarwork.model.health

import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.auth.AuthModelImpl
import com.hexarhumancare.hexarwork.model.auth.RefreshTokenRequest
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import retrofit2.Response

// 인터페이스
interface HealthModel {
    suspend fun saveHealthData(
        accessToken: String,
        healthData: HealthDataRequest,

    ): Result<HealthDataResponse>

    fun validateHealthData(healthData: HealthDataRequest): ValidationResult

    suspend fun getLatestHealthData(accessToken: String): Result<HealthData>
    
    suspend fun predictRPE(
        predictionRequest: RPEPredictionRequest
    ): Result<RPEPredictionResponse>
}

// 구현체
class HealthModelImpl(
    private val apiService: HexarWorkApiService,
    private val tokenManager: SharedPreferencesTokenManager,
    private val predictionApiService: HexarWorkApiService? = null
) : HealthModel {

    override suspend fun saveHealthData(
        accessToken: String,
        healthData: HealthDataRequest
    ): Result<HealthDataResponse> {
        return try {
            val response = apiService.saveHealthData("Bearer $accessToken", healthData)

            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body != null) {
                        Result.success(
                            HealthDataResponse(
                                code = body.code,
                                message = body.message,
                                body = body.body
                            )
                        )
                    } else {
                        Result.failure(ApiException.NetworkException("응답 데이터가 없습니다"))
                    }
                }
                400 -> {
                    Result.failure(ApiException.BadRequestException("건강 데이터 형식을 확인해주세요"))
                }
                401 -> {
                    if(tokenManager.getAccessToken() != null && tokenManager.getRefreshToken() != null){
                        val _accessToken = tokenManager.getAccessToken().toString()
                        val _refreshToken = tokenManager.getRefreshToken().toString()
                        val response = apiService.refreshToken(RefreshTokenRequest(_accessToken, _refreshToken))

                        when(response.code()){
                            200 -> {
                                tokenManager.saveAccessToken(response.body()!!.body.access_token)
                                tokenManager.saveRefreshToken(response.body()!!.body.refresh_token)
                            }
                        }
                    }

                    Result.failure(ApiException.BadRequestException("토큰이 만료되었습니다"))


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

    override suspend fun getLatestHealthData(accessToken: String): Result<HealthData> {
        return try {
            val response = apiService.getLatestHealthData("Bearer $accessToken")

            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body?.body?.health != null) {
                        Result.success(body.body.health)
                    } else {
                        Result.failure(ApiException.NetworkException("응답 데이터가 없습니다"))
                    }
                }
                404 -> {
                    Result.failure(ApiException.NotFoundException("건강 데이터가 존재하지 않습니다"))
                }
                401 -> {
                    if(tokenManager.getAccessToken() != null && tokenManager.getRefreshToken() != null){
                        val _accessToken = tokenManager.getAccessToken().toString()
                        val _refreshToken = tokenManager.getRefreshToken().toString()
                        val response = apiService.refreshToken(RefreshTokenRequest(_accessToken, _refreshToken))

                        when(response.code()){
                            200 -> {
                                tokenManager.saveAccessToken(response.body()!!.body.access_token)
                                tokenManager.saveRefreshToken(response.body()!!.body.refresh_token)
                            }
                        }
                    }
                    Result.failure(ApiException.BadRequestException("토큰이 만료되었습니다"))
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

    override fun validateHealthData(healthData: HealthDataRequest): ValidationResult {
        val errors = mutableListOf<String>()

        if (healthData.heart_rate < 30 || healthData.heart_rate > 220) {
            errors.add("심박수는 30-220 범위여야 합니다")
        }

        if (healthData.respiratory_rate < 8 || healthData.respiratory_rate > 40) {
            errors.add("호흡수는 8-40 범위여야 합니다")
        }

        if (healthData.body_temperature < 30.0 || healthData.body_temperature > 47.0) {
            errors.add("체온은 30-47도 범위여야 합니다")
        }

        if (healthData.ambient_temperature < -20.0 || healthData.ambient_temperature > 60.0) {
            errors.add("주변온도는 -20~60도 범위여야 합니다")
        }

        /*if (healthData.lumbar_angle < 0.0 || healthData.lumbar_angle > 180.0) {
            errors.add("요추각도는 0-180도 범위여야 합니다")
        }*/

    // rpe는 선택적(Int?); 제공된 경우 1~3 범위만 허용
        healthData.rpe?.let { rpeValue ->
            if (rpeValue < 1 || rpeValue > 3) {
                errors.add("RPE는 1-3 범위여야 합니다")
            }
        }

        return if (errors.isEmpty()) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(errors)
        }
    }

    override suspend fun predictRPE(
        predictionRequest: RPEPredictionRequest
    ): Result<RPEPredictionResponse> {
        return try {
            val service = predictionApiService ?: apiService
            val response = service.predictRPE(predictionRequest)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.code == 200 && apiResponse.body != null) {
                    Result.success(apiResponse.body as RPEPredictionResponse)
                } else {
                    Result.failure(ApiException.ServerException(apiResponse?.message ?: "예측 실패"))
                }
            } else {
                when (response.code()) {
                    400 -> Result.failure(ApiException.BadRequestException("잘못된 요청"))
                    500 -> Result.failure(ApiException.ServerException("서버 오류"))
                    else -> Result.failure(ApiException.ServerException("예측 API 오류: ${response.code()}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(ApiException.NetworkException("네트워크 오류: ${e.message}"))
        }
    }
}
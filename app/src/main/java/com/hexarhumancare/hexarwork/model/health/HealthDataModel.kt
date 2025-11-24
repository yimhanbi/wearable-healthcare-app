package com.hexarhumancare.hexarwork.model.health

import android.util.Log
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import com.hexarhumancare.hexarwork.utils.LumbarCreateRequest
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import retrofit2.Response

// 인터페이스
interface HealthModel {
    suspend fun saveHealthData(
        accessToken: String,
        healthData: HealthDataRequest
    ): Result<HealthDataResponse>

    fun validateHealthData(healthData: HealthDataRequest): ValidationResult

    suspend fun getLatestHealthData(accessToken: String): Result<HealthData>
    
    suspend fun predictRPE(predictionRequest: RPEPredictionRequest): Result<RPEPredictionResponse>
}

// 구현체
class HealthModelImpl(
    private val apiService: HexarWorkApiService,
    private val tokenManager: SharedPreferencesTokenManager
) : HealthModel {

    // 건강 데이터 저장
    override suspend fun saveHealthData(
        accessToken: String,
        healthData: HealthDataRequest
    ): Result<HealthDataResponse> {
        return try {
            Log.d("HealthDataModel", "RPE in HTTP Request (1) = " + healthData.rpe.toString())
            val response = apiService.saveHealthData("Bearer $accessToken", healthData)

            when (response.code()) {
                200 -> {
                    val body = response.body()
                    if (body != null) {
                        Log.d("HealthDataModel", "HTTP Response (3)  =" + body.code)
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
                // 401 처리 제거 - AuthInterceptor에서 자동 처리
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

    //최근 건강 데이터 조회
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
                // 401 처리 제거 - AuthInterceptor에서 자동 처리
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

    override suspend fun predictRPE(predictionRequest: RPEPredictionRequest): Result<RPEPredictionResponse> {
        return try {
            android.util.Log.d("HealthDataModel", "RPE 예측 요청 시작: hr=${predictionRequest.hr}, rr=${predictionRequest.rr}, hr_diff=${predictionRequest.hr_diff}, rr_diff=${predictionRequest.rr_diff}")
            android.util.Log.d("HealthDataModel", "요청 데이터 JSON: {\"hr\":${predictionRequest.hr},\"rr\":${predictionRequest.rr},\"hr_diff\":${predictionRequest.hr_diff},\"rr_diff\":${predictionRequest.rr_diff}}")
            android.util.Log.d("HealthDataModel", "요청 객체 전체: $predictionRequest")
            
            val predictionApiService = NetworkUtils.getPredictionApiService()
            android.util.Log.d("HealthDataModel", "예측 API 서비스 생성 완료")
            
            val response = predictionApiService.predictRPE(predictionRequest)
            android.util.Log.d("HealthDataModel", "RPE 예측 API 응답: code=${response.code()}, isSuccessful=${response.isSuccessful()}")
            android.util.Log.d("HealthDataModel", "응답 헤더: ${response.headers()}")
            
            if (response.isSuccessful) {
                val predictionResponse = response.body()
                if (predictionResponse != null) {
                    android.util.Log.i("HealthDataModel", "RPE 예측 성공: predicted_rpe=${predictionResponse.predicted_rpe}, confidence=${predictionResponse.confidence}")
                    android.util.Log.d("HealthDataModel", "서버 응답 전체: $predictionResponse")
                    android.util.Log.d("HealthDataModel", "timestamp 상세: '${predictionResponse.timestamp}' (null: ${predictionResponse.timestamp == null}, blank: ${predictionResponse.timestamp.isNullOrBlank()})")
                    Result.success(predictionResponse)
                } else {
                    android.util.Log.e("HealthDataModel", "예측 응답 데이터가 null")
                    Result.failure(ApiException.ServerException("예측 응답 데이터가 없습니다"))
                }
            } else {
                android.util.Log.e("HealthDataModel", "RPE 예측 API 실패: code=${response.code()}, message=${response.message()}")
                android.util.Log.e("HealthDataModel", "응답 본문: ${response.errorBody()?.string()}")
                when (response.code()) {
                    400 -> Result.failure(ApiException.BadRequestException("잘못된 요청"))
                    500 -> Result.failure(ApiException.ServerException("서버 오류"))
                    else -> Result.failure(ApiException.ServerException("예측 API 오류: ${response.code()}"))
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("HealthDataModel", "RPE 예측 중 예외 발생", e)
            when (e) {
                is java.net.SocketTimeoutException -> {
                    android.util.Log.e("HealthDataModel", "RPE 예측 타임아웃 발생")
                    Result.failure(ApiException.NetworkException("예측 서버 응답 타임아웃"))
                }
                is java.net.ConnectException -> {
                    android.util.Log.e("HealthDataModel", "RPE 예측 서버 연결 실패")
                    Result.failure(ApiException.NetworkException("예측 서버 연결 실패"))
                }
                is java.net.UnknownHostException -> {
                    android.util.Log.e("HealthDataModel", "RPE 예측 서버 호스트를 찾을 수 없음")
                    Result.failure(ApiException.NetworkException("예측 서버를 찾을 수 없습니다"))
                }
                else -> {
                    android.util.Log.e("HealthDataModel", "RPE 예측 중 알 수 없는 오류: ${e.javaClass.simpleName}")
                    Result.failure(ApiException.NetworkException("네트워크 오류: ${e.message}"))
                }
            }
        }
    }




    // 허리 움직임 데이터 추가 API 호출
    suspend fun createLumbarData(
        feAngle: Double,
        rbAngle: Double,
        rotAngle: Double
    ): Result<Unit> {
        return try {
            val accessToken = tokenManager.getAccessToken()
            if (accessToken.isNullOrEmpty()) {
                return Result.failure(IllegalStateException("AccessToken not found"))
            }

            val angleItem = com.hexarhumancare.hexarwork.utils.LumbarAngleItem(
                fe = feAngle,
                lb = rbAngle,
                fall = false  // TODO: 낙상 플래그는 별도 파라미터로 받거나 계산 필요
            )
            val request = LumbarCreateRequest(
                angles = listOf(angleItem)
            )

            val response = apiService.createLumbarData("Bearer $accessToken", request)

            when (response.code()) {
                200 -> Result.success(Unit)
                401 -> {
                    //토큰 갱신 후 재시도
                    val refreshResult = tokenManager.refreshAccessToken()
                    if (refreshResult.isSuccess) {
                        val newAccessToken = refreshResult.getOrNull()!!
                        val retryResponse = apiService.createLumbarData("Bearer $newAccessToken", request)
                        if (retryResponse.code() == 200) {
                            Result.success(Unit)
                        } else {
                            Result.failure(ApiException.NetworkException("알 수 없는 오류: ${retryResponse.code()}"))
                        }
                    } else {
                        Result.failure(ApiException.NetworkException("토큰 갱신 실패"))
                    }
                }
                500 -> Result.failure(ApiException.NetworkException("알 수 없는 오류: ${response.code()}"))
                else -> Result.failure(ApiException.NetworkException("허리 각도 데이터 추가 실패: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
package com.hexarhumancare.hexarwork.model.device

import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.model.user.ApiResponse
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import retrofit2.Response
import android.util.Log




/**
 * 기기 관리 인터페이스
 */
interface DeviceModel {
    suspend fun createDevice(
        accessToken: String,
        uuid: String,
        name: String
    ): Result<CreateDeviceResponse>


    fun validateDeviceData(uuid: String, name: String): ValidationResult
}

/**
 * 기기 관리 구현체
 */
class DeviceModelImpl(
    private val apiService: HexarWorkApiService
) : DeviceModel {

    companion object{
        private const val TAG = "DeviceModelImpl"
    }

    override fun validateDeviceData(uuid: String, name: String): ValidationResult {
        val errors = mutableListOf<String>()

        if (uuid.isBlank()) errors.add("UUID는 필수입니다.")
        if (name.isBlank()) errors.add("기기명은 필수입니다.")
        if (uuid.length < 3) errors.add("UUID는 최소 3자 이상이어야 합니다.")
        if (name.length < 2) errors.add("기기명은 최소 2자 이상이어야 합니다.")
        if (name.length > 50) errors.add("기기명은 최대 50자까지 입력 가능합니다.")

        return if (errors.isEmpty()) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(errors)
        }
    }

    /**
     * 기기 생성
     */
    override suspend fun createDevice(
        accessToken: String,
        uuid: String,
        name: String
    ): Result<CreateDeviceResponse> {
        return try {
            // 데이터 검증
            when (val validation = validateDeviceData(uuid, name)) {
                is ValidationResult.Valid -> {
                    Log.d(TAG, "서버로 기기 추가 요청 시작")
                    Log.d(TAG, "전송 데이터: UUID=$uuid, Name=$name")
    
                    
                    val request = CreateDeviceRequest(uuid = uuid, name = name)
                    Log.d(TAG, "API 요청 데이터: {\"uuid\":\"$uuid\",\"name\":\"$name\"}")
                    Log.d(TAG, "Authorization 헤더: Bearer $accessToken")
                    
                    val response = apiService.createDevice(
                        authorization = "Bearer $accessToken",
                        request = request
                    )

                    Log.d(TAG, "서버 응답 수신 완료")
                    Log.d(TAG, "HTTP 상태 코드: ${response.code()}")

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.code == 200) {
                            Log.d(TAG, "서버에 기기 추가 성공!")
                            Log.d(TAG, "기기 정보: UUID=$uuid, Name=$name")
                            Log.d(TAG, "서버 응답 메시지: ${apiResponse.message}")
                            Log.d(TAG, "서버 처리 결과: 성공 (코드: ${apiResponse.code})")
                            Result.success(apiResponse.body)
                        } else {
                            Log.e(TAG, "서버 응답 오류")
                            Log.e(TAG, "기기 정보: UUID=$uuid, Name=$name")
                            Log.e(TAG, "서버 응답 코드: ${apiResponse?.code}")
                            Log.e(TAG, "서버 응답 메시지: ${apiResponse?.message}")
                            Result.failure(ApiException.ServerException(
                                apiResponse?.message ?: "Unknown server error"))
                        }
                    } else {
                        Log.e(TAG, "HTTP 요청 실패")
                        Log.e(TAG, "기기 정보: UUID=$uuid, Name=$name")
                        Log.e(TAG, "HTTP 상태 코드: ${response.code()}")
                        handleErrorResponse(response)
                    }
                }

                is ValidationResult.Invalid -> {

                    Result.failure(
                        IllegalArgumentException(validation.errors.joinToString(", "))
                    )

                }
            }
        } catch (e: Exception) {
            Result.failure(
                ApiException.NetworkException("Network error: ${e.message}")
            )
        }
    }


    /**
     * 에러 응답 처리
     */
    private fun handleErrorResponse(response: Response<ApiResponse<CreateDeviceResponse>>): Result<CreateDeviceResponse> {
        val errorCode = response.code()
        val errorBody = response.errorBody()?.string()
        
        Log.e(TAG, "서버 에러 응답 처리")
        Log.e(TAG, "HTTP 에러 코드: $errorCode")
        Log.e(TAG, "에러 바디: $errorBody")
        
        return when (errorCode) {
            400 -> {
                Log.e(TAG, "❌ 400 Bad Request - 잘못된 요청")
                Result.failure(
                    ApiException.BadRequestException(
                        "잘못된 요청입니다. 입력값을 확인해주세요. $errorBody"
                    )
                )
            }
            401 -> {
                Log.e(TAG, "401 Unauthorized - 인증 필요")
                Result.failure(
                    ApiException.BadRequestException("인증이 필요합니다.")
                )
            }
            500 -> {
                Log.e(TAG, "500 Internal Server Error - 서버 내부 오류")
                Result.failure(
                    ApiException.ServerException("서버 내부 오류가 발생했습니다.")
                )
            }
            else -> {
                Log.e(TAG, "알 수 없는 에러 코드: $errorCode")
                Result.failure(
                    ApiException.ServerException("알 수 없는 오류가 발생했습니다. ($errorCode)")
                )
            }
        }
    }
}

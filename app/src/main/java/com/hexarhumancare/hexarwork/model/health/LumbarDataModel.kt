package com.hexarhumancare.hexarwork.model.health

import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.utils.LumbarCreateRequest
import com.hexarhumancare.hexarwork.utils.LumbarCreateResponse
import com.hexarhumancare.hexarwork.utils.LumbarApiError
import retrofit2.Response
import android.util.Log

/**
 * 허리각도 데이터 모델 인터페이스
 * 허리각도 관련 데이터 작업을 정의
 */
interface LumbarDataModel {
    /**
     * 허리각도 데이터 생성/수정
     * @param accessToken 사용자 액세스 토큰
     * @param request 허리각도 생성 요청 데이터
     * @return 생성 결과
     */
    suspend fun createLumbarData(accessToken: String, request: LumbarCreateRequest): Result<LumbarCreateResponse>
}

/**
 * 허리각도 데이터 모델 구현체
 * API 호출 및 에러 처리를 담당
 */
class LumbarDataModelImpl(private val apiService: HexarWorkApiService) : LumbarDataModel {

    companion object {
        private const val TAG = "LumbarDataModel"
    }

    override suspend fun createLumbarData(accessToken: String, request: LumbarCreateRequest): Result<LumbarCreateResponse> {
        return try {
            Log.d(TAG, "허리각도 데이터 생성 요청: angles=${request.angles.size}개")
            
            // 요청 데이터 유효성 검증
            val validationResult = validateLumbarRequest(request)
            if (!validationResult.isSuccess) {
                Log.e(TAG, "요청 데이터 유효성 검증 실패: ${validationResult.exceptionOrNull()?.message}")
                return Result.failure(validationResult.exceptionOrNull() ?: IllegalArgumentException("Invalid request data"))
            }

            // API 호출
            val response = apiService.createLumbarData(accessToken, request)
            
            when (response.code()) {
                200 -> {
                    val responseBody = response.body()
                    if (responseBody != null) {
                        Log.d(TAG, "허리각도 데이터 생성 성공: ${responseBody.message}")
                        Result.success(responseBody)
                    } else {
                        Log.e(TAG, "응답 Body가 null입니다")
                        Result.failure(IllegalStateException("Response body is null"))
                    }
                }
                400 -> {
                    val errorBody = response.errorBody()?.string()
                    Log.e(TAG, "400 Bad Request: $errorBody")
                    Result.failure(IllegalArgumentException("Bad Request: $errorBody"))
                }
                401 -> {
                    Log.e(TAG, "401 Unauthorized: Access token is invalid or expired")
                    Result.failure(SecurityException("Unauthorized: Access token is invalid or expired"))
                }
                500 -> {
                    val errorBody = response.errorBody()?.string()
                    Log.e(TAG, "500 Internal Server Error: $errorBody")
                    Result.failure(IllegalStateException("Internal Server Error: $errorBody"))
                }
                else -> {
                    Log.e(TAG, "Unexpected response code: ${response.code()}")
                    Result.failure(IllegalStateException("Unexpected response code: ${response.code()}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "허리각도 데이터 생성 중 예외 발생: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * 허리각도 요청 데이터 유효성 검증
     * @param request 검증할 요청 데이터
     * @return 검증 결과
     */
    private fun validateLumbarRequest(request: LumbarCreateRequest): Result<Unit> {
        return try {
            // angles 배열이 비어있지 않은지 확인
            if (request.angles.isEmpty()) {
                val errorMessage = "Missing or invalid parameters: angles array is empty"
                Log.e(TAG, errorMessage)
                return Result.failure(IllegalArgumentException(errorMessage))
            }
            
            // 각 항목의 필수 필드 존재 여부 확인
            val missingFields = mutableListOf<String>()
            
            request.angles.forEachIndexed { index, item ->
                if (item.fe.isNaN() || item.fe.isInfinite()) {
                    missingFields.add("angles[$index].fe")
                }
                if (item.lb.isNaN() || item.lb.isInfinite()) {
                    missingFields.add("angles[$index].lb")
                }
                // fall은 Boolean이므로 항상 유효
            }

            if (missingFields.isNotEmpty()) {
                val errorMessage = "Missing or invalid parameters: ${missingFields.joinToString(", ")}"
                Log.e(TAG, errorMessage)
                Result.failure(IllegalArgumentException(errorMessage))
            } else {
                Log.d(TAG, "요청 데이터 유효성 검증 통과: ${request.angles.size}개 항목")
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Log.e(TAG, "유효성 검증 중 예외 발생: ${e.message}", e)
            Result.failure(e)
        }
    }
}


package com.hexarhumancare.hexarwork.controller.Device

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.google.mlkit.common.sdkinternal.model.ModelValidator
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.hexarhumancare.hexarwork.model.device.CreateDeviceRequest
import com.hexarhumancare.hexarwork.model.device.CreateDeviceResponse
import com.hexarhumancare.hexarwork.model.device.DeviceModel
import com.hexarhumancare.hexarwork.model.device.DeviceModelImpl
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 기기 관리 컨트롤러
 * 기기 추가, 수정, 삭제 등의 비즈니스 로직을 처리합니다.
 */
class DeviceController(private val context: Context) {

    private val TAG = "DeviceController"

    private val tokenManager = SharedPreferencesTokenManager(context)

    // 의존성 주입 (실제 프로젝트에서는 DI 프레임워크 사용 권장)
    private val deviceModel: DeviceModel = DeviceModelImpl(
        NetworkUtils.getHexarWorkApiService(tokenManager)
    )

    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    companion object {
        // 메시지 상수
        const val MSG_DEVICE_CREATE_SUCCESS = "기기가 성공적으로 추가되었습니다"
        const val MSG_DEVICE_CREATE_FAILED = "기기 추가에 실패했습니다"
        const val MSG_INVALID_TOKEN = "인증 토큰이 유효하지 않습니다"
        const val MSG_NETWORK_ERROR = "네트워크 오류가 발생했습니다"
        const val MSG_VALIDATION_ERROR = "입력값을 확인해주세요"
        const val MSG_SERVER_ERROR = "서버 오류가 발생했습니다"
    }

    /**
     * 기기 추가 처리
     * @param uuid 기기 UUID
     * @param name 기기명
     * @param onSuccess 성공 콜백
     * @param onError 실패 콜백
     */
    fun createDevice(
        uuid: String,
        name: String,
        onSuccess: (CreateDeviceResponse) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        Log.d(TAG, "기기 추가 요청 시작 - UUID: $uuid, Name: $name")

        // 토큰 확인
        val accessToken = tokenManager.getAccessToken()
        if (accessToken.isNullOrEmpty()) {
            Log.e(TAG, "액세스 토큰이 없습니다")
            onError(MSG_INVALID_TOKEN)
            showToast(MSG_INVALID_TOKEN)
            return
        }

        // 데이터 검증
        when (val validationResult = deviceModel.validateDeviceData(uuid, name)) {
            is ValidationResult.Valid -> {}

            is ValidationResult.Invalid -> {
                val errorMessage = validationResult.errors.joinToString(", ")
                onError(errorMessage)
                showToast(errorMessage)
                return
            }
        }

            // API 호출
            coroutineScope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        deviceModel.createDevice(accessToken, uuid, name)
                    }

                    result.fold(
                        onSuccess = { response ->
                            Log.d(TAG, "기기 추가 완료!")
                            Log.d(TAG, "서버에 정상적으로 전송됨")
                            Log.d(TAG, "기기 정보: UUID=$uuid, Name=$name")
                            Log.d(TAG, "처리 시간: ${System.currentTimeMillis()}")
                            // deviceId 저장 로직은 제거 (응답에 없음!)
                            onSuccess(response)
                            showToast(MSG_DEVICE_CREATE_SUCCESS)
                        },
                        onFailure = { exception ->
                            Log.e(TAG, "기기 추가 실패", exception)
                            Log.e(TAG, "서버 전송 실패")
                            Log.e(TAG, "기기 정보: UUID=$uuid, Name=$name")
                            Log.e(TAG, "에러 타입: ${exception.javaClass.simpleName}")
                            Log.e(TAG, "에러 메시지: ${exception.message}")
                            
                            val errorMessage = when (exception) {
                                is ApiException.BadRequestException -> exception.message
                                    ?: MSG_VALIDATION_ERROR

                                is ApiException.ServerException -> exception.message
                                    ?: MSG_SERVER_ERROR

                                is ApiException.NetworkException -> exception.message
                                    ?: MSG_NETWORK_ERROR

                                is IllegalArgumentException -> exception.message
                                    ?: MSG_VALIDATION_ERROR

                                else -> MSG_DEVICE_CREATE_FAILED
                            }
                            onError(errorMessage)
                            showToast(errorMessage)
                        }
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "예상치 못한 오류", e)
                    onError(MSG_DEVICE_CREATE_FAILED)
                    showToast(MSG_DEVICE_CREATE_FAILED)
                }
            }
        }

        /**
         * 기기 추가 처리 (간단한 버전)
         * @param uuid 기기 UUID
         * @param name 기기명
         */
        fun createDeviceSimple(uuid: String, name: String) {
            createDevice(
                uuid = uuid,
                name = name,
                onSuccess = { response ->
                    Log.d(TAG, "기기 추가 완료: $response")
                },
                onError = { error ->
                    Log.e(TAG, "기기 추가 실패: $error")
                }
            )
        }

        /**
         * 기기 데이터 검증
         * @param uuid 기기 UUID
         * @param name 기기명
         * @return 검증 결과 메시지 (null이면 성공)
         */
        fun validateDeviceInput(uuid: String, name: String): String? {
            return when (val validationResult = deviceModel.validateDeviceData(uuid, name)) {
                is ValidationResult.Valid -> null
                is ValidationResult.Invalid -> validationResult.errors.joinToString(", ")
            }
        }

        /**
         * 토스트 메시지 표시
         */
        private fun showToast(message: String) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }

        /**
         * 액세스 토큰 유효성 확인
         * @return 토큰이 유효하면 true
         */
        fun hasValidToken(): Boolean {
            return tokenManager.hasValidTokens()
        }

        /**
         * 기기 추가 가능 여부 확인
         * @param uuid 기기 UUID
         * @param name 기기명
         * @return 추가 가능하면 true
         */
        fun canCreateDevice(uuid: String, name: String): Boolean {
            return hasValidToken() && validateDeviceInput(uuid, name) == null
        }
    }


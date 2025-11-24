package com.hexarhumancare.hexarwork.controller.UserScreen

import android.util.Log
import com.hexarhumancare.hexarwork.model.health.HealthModel
import com.hexarhumancare.hexarwork.model.health.HealthDataRequest
import com.hexarhumancare.hexarwork.model.health.HealthData
import com.hexarhumancare.hexarwork.model.health.RPEPredictionRequest
import com.hexarhumancare.hexarwork.model.health.RPEPredictionResponse
import com.hexarhumancare.hexarwork.model.common.ValidationResult
import com.hexarhumancare.hexarwork.model.user.ApiException
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.view.UserScreen.HealthDataView
import kotlinx.coroutines.*

interface HealthDataController {
    fun saveHealthData(healthData: HealthDataRequest)
    fun saveWatchHealthData(
        heartRate: Int,
        respiratoryRate: Int,
        bodyTemperature: Double,
        ambientTemperature: Double,
        rpe: Int
    )
    fun loadLatestHealthData()
    fun predictRPE(
        heartRate: Int,
        respiratoryRate: Int,
        heartRateDiff: Int,
        respiratoryRateDiff: Int
    )
    fun onDestroy()
}

class HealthDataControllerImpl(
    private val view: HealthDataView,
    private val model: HealthModel,
    private val tokenManager: SharedPreferencesTokenManager
) : HealthDataController {

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var lastWatchSaveAtMs: Long = 0L

    override fun saveHealthData(healthData: HealthDataRequest) {
        view.clearErrors()

        when (val validationResult = model.validateHealthData(healthData)) {
            is ValidationResult.Valid -> {
                performSaveHealthData(healthData)
            }
            is ValidationResult.Invalid -> {
                view.showValidationErrors(validationResult.errors)
            }
        }
    }

    override fun saveWatchHealthData(
        heartRate: Int,
        respiratoryRate: Int,
        bodyTemperature: Double,
        ambientTemperature: Double,
        rpe: Int
    ) {
        val healthData = HealthDataRequest(
            heart_rate = heartRate,
            respiratory_rate = respiratoryRate,
            body_temperature = bodyTemperature,
            ambient_temperature = ambientTemperature,
            rpe = rpe
        )
        Log.d("HealthDataController", "RPE in HTTP Request (2) = " + rpe.toString())
        
        val accessToken = tokenManager.getAccessToken()
        if (accessToken.isNullOrEmpty()) {
            android.util.Log.w("HealthDataController", "토큰이 없어서 워치 데이터 저장 스킵")
            return
        }

        // Correlation: attach requestId and payload log
        val requestId: Long = System.currentTimeMillis()
        android.util.Log.d(
            "HealthDataController",
            "워치 건강 데이터 저장 요청 준비: requestId=" + requestId +
                ", heartRate=" + heartRate +
                ", respiratoryRate=" + respiratoryRate +
                ", bodyTemperature=" + bodyTemperature +
                ", ambientTemperature=" + ambientTemperature +
                ", rpe=" + (rpe?.toString() ?: "null")
        )

        // Throttle: skip if called within 1000ms since last
        val now: Long = System.currentTimeMillis()
        if (now - lastWatchSaveAtMs < 1000L) {
            android.util.Log.v(
                "HealthDataController",
                "워치 데이터 저장 스로틀링: requestId=" + requestId + ", sinceLastMs=" + (now - lastWatchSaveAtMs)
            )
            return
        }
        // In-flight guard: avoid cancelling active upload; skip instead
//        if (job?.isActive == true) {
//            android.util.Log.v(
//                "HealthDataController",
//                "워치 데이터 저장 진행 중 → 신규 요청 스킵, requestId=" + requestId
//            )
//            return
//        }
        lastWatchSaveAtMs = now
        job?.cancel()
        job = scope.launch {
            try {
                model.saveHealthData(accessToken, healthData)
                    .onSuccess { response ->
                        android.util.Log.i(
                            "HealthDataController",
                            "워치 건강 데이터 저장 완료 (토스트 없음), requestId=" + requestId
                        )
                    }
                    .onFailure { exception ->
                        android.util.Log.e(
                            "HealthDataController",
                            "워치 건강 데이터 저장 실패: " + exception.javaClass.simpleName +
                                " - " + exception.message +
                                ", requestId=" + requestId
                        )
                    }
            } catch (e: Exception) {
                android.util.Log.e(
                    "HealthDataController",
                    "워치 건강 데이터 저장 중 예외 발생, requestId=" + requestId,
                    e
                )
            }
        }
    }

    override fun loadLatestHealthData() {
        val accessToken = tokenManager.getAccessToken()

        if (accessToken.isNullOrEmpty()) {
            view.showError("로그인이 필요합니다")
            view.navigateToLogin()
            return
        }

        job?.cancel()
        job = scope.launch {
            view.showLoading()

            try {
                model.getLatestHealthData(accessToken)
                    .onSuccess { healthData ->
                        view.hideLoading()
                        view.showHealthData(healthData)
                    }
                    .onFailure { exception ->
                        view.hideLoading()
                        handleLoadFailure(exception)
                    }
            } catch (e: Exception) {
                view.hideLoading()
                view.showError("예상치 못한 오류: ${e.message}")
            }
        }
    }

    private fun performSaveHealthData(healthData: HealthDataRequest) {
        val accessToken = tokenManager.getAccessToken()

        if (accessToken.isNullOrEmpty()) {
            view.showError("로그인이 필요합니다")
            view.navigateToLogin()
            return
        }

        job?.cancel()
        job = scope.launch {
            view.showLoading()

            try {
                model.saveHealthData(accessToken, healthData)
                    .onSuccess { response ->
                        view.hideLoading()
                        view.showSaveSuccess("건강 데이터가 저장되었습니다")
                    }
                    .onFailure { exception ->
                        view.hideLoading()
                        handleSaveFailure(exception)
                    }
            } catch (e: Exception) {
                view.hideLoading()
                view.showError("예상치 못한 오류: ${e.message}")
            }
        }
    }

    private fun handleSaveFailure(exception: Throwable) {
        when (exception) {
            is ApiException.BadRequestException -> {
                if (exception.message?.contains("토큰") == true) {
                    view.navigateToLogin()
                } else {
                    view.showError(exception.message ?: "데이터 형식을 확인해주세요")
                }
            }
            is ApiException.ServerException -> {
                view.showError("서버 오류가 발생했습니다")
            }
            is ApiException.NetworkException -> {

                view.showError("네트워크 오류가 발생했습니다(${exception.message})")
            }
            else -> {
                view.showError("예상치 못한 오류: ${exception.message}")
            }
        }
    }

    private fun handleLoadFailure(exception: Throwable) {
        when (exception) {
            is ApiException.NotFoundException -> {
                view.showNoHealthData("아직 건강 데이터가 없습니다")
            }
            is ApiException.BadRequestException -> {
                if (exception.message?.contains("토큰") == true) {
                    view.navigateToLogin()
                } else {
                    view.showError(exception.message ?: "요청 처리 중 오류가 발생했습니다")
                }
            }
            is ApiException.ServerException -> {
                view.showError("서버 오류가 발생했습니다")
            }
            is ApiException.NetworkException -> {
                view.showError("네트워크 오류가 발생했습니다")
            }
            else -> {
                view.showError("알 수 없는 오류: ${exception.message}")
            }
        }
    }

    override fun predictRPE(
        heartRate: Int,
        respiratoryRate: Int,
        heartRateDiff: Int,
        respiratoryRateDiff: Int
    ) {
        android.util.Log.d("HealthDataController", "RPE 예측 요청: HR=$heartRate, RR=$respiratoryRate, HR_diff=$heartRateDiff, RR_diff=$respiratoryRateDiff")
        
        val predictionRequest = RPEPredictionRequest(
            hr = heartRate,
            rr = respiratoryRate,
            hr_diff = heartRateDiff,
            rr_diff = respiratoryRateDiff
        )

        job?.cancel()
        job = scope.launch {
            view.showRPELoading()

            try {
                model.predictRPE(predictionRequest)
                    .onSuccess { predictionResponse ->
                        android.util.Log.i("HealthDataController", "RPE 예측 성공: ${predictionResponse.predicted_rpe}")
                        view.hideRPELoading()
                        view.showRPEPrediction(predictionResponse)
                    }
                    .onFailure { exception ->
                        android.util.Log.e("HealthDataController", "RPE 예측 실패: ${exception.javaClass.simpleName} - ${exception.message}")
                        view.hideRPELoading()
                        handlePredictionFailure(exception)
                    }
            } catch (e: Exception) {
                android.util.Log.e("HealthDataController", "RPE 예측 중 예외 발생", e)
                view.hideRPELoading()
                view.showError("예측 중 예상치 못한 오류: ${e.message}")
            }
        }
    }

    private fun handlePredictionFailure(exception: Throwable) {
        when (exception) {
            is ApiException.BadRequestException -> {
                view.showError("예측 요청 형식을 확인해주세요")
            }
            is ApiException.ServerException -> {
                view.showError("예측 서버 오류가 발생했습니다")
            }
            is ApiException.NetworkException -> {
                view.showError("예측 네트워크 오류가 발생했습니다")
            }
            else -> {
                view.showError("예측 중 오류: ${exception.message}")
            }
        }
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
    }
}
package com.hexarhumancare.hexarwork.view.UserScreen

import com.hexarhumancare.hexarwork.model.health.HealthData
import com.hexarhumancare.hexarwork.model.health.RPEPredictionResponse

interface HealthDataView {
    // 기본 UI 상태 관리
    fun showLoading()
    fun hideLoading()
    fun clearErrors()

    // 건강 데이터 표시
    fun showHealthData(healthData: HealthData)
    fun showNoHealthData(message: String)
    fun updateHealthDataDisplay(healthData: HealthData)

    // 성공/실패 피드백
    fun showSaveSuccess(message: String)
    fun showLoadSuccess()
    fun showError(message: String)
    fun showValidationErrors(errors: List<String>)

    // 네비게이션
    fun navigateToLogin()
    fun refreshData()

    // 상태 확인
    fun isDataVisible(): Boolean
    fun getCurrentHealthData(): HealthData?
    
    // RPE 예측 관련
    fun showRPEPrediction(predictionResponse: RPEPredictionResponse)
    
    // RPE 예측용 로딩 (사용자 정보 로딩과 분리)
    fun showRPELoading()
    fun hideRPELoading()
}
package com.hexarhumancare.hexarwork.controller.Lumbar

import com.hexarhumancare.hexarwork.model.health.LumbarDataModel
import com.hexarhumancare.hexarwork.utils.LumbarCreateRequest
import com.hexarhumancare.hexarwork.utils.LumbarCreateResponse
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 허리각도 컨트롤러 인터페이스
 * 허리각도 관련 비즈니스 로직을 정의
 */
interface LumbarController {
    /**
     * 허리각도 데이터 생성/수정
     * @param fe 전후 굴곡각
     * @param lb 좌우 측굴각
     * @param rot 회전각
     * @param rpe RPE Scale 값
     */
    fun createLumbarData(fe: Double, lb: Double, rot: Double, rpe: Int)
}

/**
 * 허리각도 컨트롤러 구현체
 * 허리각도 관련 비즈니스 로직을 처리하고 뷰에 결과를 전달
 */
class LumbarControllerImpl(
    private val lumbarDataModel: LumbarDataModel,
    private val view: LumbarView,
    private val coroutineScope: CoroutineScope
) : LumbarController {

    companion object {
        private const val TAG = "LumbarController"
    }

    override fun createLumbarData(fe: Double, lb: Double, rot: Double, rpe: Int) {
        Log.d(TAG, "허리각도 데이터 생성 요청: fe=$fe, lb=$lb, rot=$rot, rpe=$rpe")
        
        // 뷰에 로딩 상태 표시
        view.showLoading()

        coroutineScope.launch(Dispatchers.IO) {
            try {
                // 액세스 토큰 가져오기 (실제 구현에서는 TokenManager 사용)
                val accessToken = "Bearer YOUR_ACCESS_TOKEN_HERE" // TODO: 실제 토큰 관리 로직 구현
                
                val angleItem = com.hexarhumancare.hexarwork.utils.LumbarAngleItem(
                    fe = fe,
                    lb = lb,
                    fall = false  // TODO: 낙상 플래그는 별도 파라미터로 받거나 계산 필요
                )
                val request = LumbarCreateRequest(
                    angles = listOf(angleItem)
                )

                val result = lumbarDataModel.createLumbarData(accessToken, request)
                
                result.fold(
                    onSuccess = { response ->
                        Log.d(TAG, "허리각도 데이터 생성 성공: ${response.message}")
                        coroutineScope.launch(Dispatchers.Main) {
                            view.hideLoading()
                            view.onLumbarDataCreated(response)
                        }
                    },
                    onFailure = { exception ->
                        Log.e(TAG, "허리각도 데이터 생성 실패: ${exception.message}", exception)
                        coroutineScope.launch(Dispatchers.Main) {
                            view.hideLoading()
                            view.showError(exception.message ?: "Unknown error occurred")
                        }
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "허리각도 데이터 생성 중 예외 발생: ${e.message}", e)
                coroutineScope.launch(Dispatchers.Main) {
                    view.hideLoading()
                    view.showError("허리각도 데이터 생성 중 오류가 발생했습니다: ${e.message}")
                }
            }
        }
    }
}

/**
 * 허리각도 뷰 인터페이스
 * 허리각도 관련 UI 상태 관리를 정의
 */
interface LumbarView {
    /**
     * 로딩 상태 표시
     */
    fun showLoading()

    /**
     * 로딩 상태 숨김
     */
    fun hideLoading()

    /**
     * 허리각도 데이터 생성 성공 처리
     * @param response 생성된 허리각도 데이터 응답
     */
    fun onLumbarDataCreated(response: LumbarCreateResponse)

    /**
     * 에러 메시지 표시
     * @param message 에러 메시지
     */
    fun showError(message: String)
}


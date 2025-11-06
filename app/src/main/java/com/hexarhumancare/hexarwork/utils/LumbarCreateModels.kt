package com.hexarhumancare.hexarwork.utils

import com.hexarhumancare.hexarwork.model.health.LumbarAngleData

/**
 * 허리각도 생성 요청 데이터 모델
 * PUT /lumbar/create API의 요청 Body에 사용
 */
data class LumbarCreateRequest(
//    val fe: Double,    // Flexion-Extension Angle (전후 굴곡각)
//    val lb: Double,    // Lateral Bending Angle (좌우 측굴각)
////    val rot: Double,   // Rotation Angle (회전각)
//    val rpe: Int       // RPE Scale 값 (1-10 범위)

    val angles: List<LumbarAngleItem>
)

data class LumbarAngleItem(
    val fe: Double,
    val lb: Double,
    val fall: Boolean
)


/**
 * 허리각도 생성 응답 데이터 모델
 * PUT /lumbar/create API의 응답 Body에 사용
 */
data class LumbarCreateResponse(
    val code: Int,
    val message: String,
    val body: LumbarCreateBody?
)

/**
 * 허리각도 생성 응답 Body
 */
data class LumbarCreateBody(
    val lumbar_id: Int? = null,
    val created_at: String? = null
)

/**
 * API 에러 응답 모델
 * 400, 500 에러 시 사용
 */
data class LumbarApiError(
    val code: Int,
    val message: String,
    val not_found_param: String? = null,
    val detail_issue: String? = null
)
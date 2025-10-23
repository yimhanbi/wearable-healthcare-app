package com.hexarhumancare.hexarwork.model.device

import com.google.gson.annotations.SerializedName

/**
 * 기기 생성 요청 데이터 클래스
 * @param uuid 기기 UUID (예: "00:00:00:00:00:00")
 * @param name 기기명 (예: "MSP-01")
 */
data class CreateDeviceRequest(
    @SerializedName("uuid")
    val uuid: String,
    
    @SerializedName("name")
    val name: String
)

/**
 * 기기 생성 응답 데이터 클래스
 * API 응답의 body 부분이 비어있으므로 빈 객체로 처리
 */
 class CreateDeviceResponse

/**
 * 기기 생성 API 에러 응답 상세 정보
 * @param detailCode 에러 상세 코드
 * @param notFoundParam 누락된 파라미터명
 * @param detailIssue 에러 상세 내용
 */
data class CreateDeviceErrorDetail(
    @SerializedName("detail_code")
    val detailCode: Int,
    
    @SerializedName("not_found_param")
    val notFoundParam: String,
    
    @SerializedName("detail_issue")
    val detailIssue: String
)

/**
 * 기기 생성 API 에러 응답
 * @param detail 에러 내용
 */
data class CreateDeviceServerErrorDetail(
    @SerializedName("detail")
    val detail: String
)

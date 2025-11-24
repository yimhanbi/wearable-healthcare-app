package com.hexarhumancare.hexarwork.model.health

import android.util.Log
import com.hexarhumancare.hexarwork.utils.LumbarState
import kotlin.math.pow

/**
 * 허리각도 데이터 모델
 * 아두이노에서 전송되는 허리각도 관련 데이터를 저장
 */
data class LumbarAngleData(
    val timestamp: Long,
    val feAngle: Float,    // Flexion-Extension Angle (전후 굴곡각)
    val lbAngle: Float,    // Lateral Bending Angle (좌우 측굴각)
    val freeFallFlag: Int  // 낙상 감지 플래그 (0: 정상, 1: 낙상 감지)
) {
    /**
     * CSV 행 데이터로 변환
     */
    fun toCsvRow(): String {
        return "$timestamp,$feAngle,$lbAngle,$freeFallFlag"
    }

    companion object {
        /**
         * CSV 헤더 반환
         */
        fun getCsvHeader(): String {
            return "timestamp,feAngle,lbAngle,rotAngle,freeFallFlag"
        }

        /**
         * 파싱된 문자열 데이터로부터 LumbarAngleData 생성
         * @return LumbarAngleData 객체 또는 null (파싱 실패 시)
         */
        fun parseFromString(dataString: String): LumbarAngleData? {
            return try {
                Log.d("LumbarAngleData", "파싱 시도: $dataString")
                
                var sampleTime: Long = 0
                var feAngle: Float = 0f
                var lbAngle: Float = 0f
                var freeFallFlag: Int = 0

                // 파이프 형식 파싱 (|elapsed:0|angle:74.00|fall:0)
                if (dataString.contains('|') && dataString.contains(':')) {
                    val parts = dataString.split('|').filter { it.isNotBlank() }
                    for (part in parts) {
                        if (part.contains(':')) {
                            val keyValue = part.split(':', limit = 2)

                            if (keyValue.size == 2) {
                                val key = keyValue[0].trim()
                                val value = keyValue[1].trim()
                                Log.d("LumbarAngleData", "Key :" + keyValue[0] + ", Value : " + keyValue[1])
                                when (key) {
                                    "sampleTime" -> sampleTime = value.toLongOrNull() ?: 0L
                                    "feAngle" -> feAngle = value.toFloatOrNull() ?: 0f
                                    "lbAngle" -> lbAngle = value.toFloatOrNull() ?: 0f

                                    "pickUpCnt" -> {
                                        val cnt = value.toIntOrNull() ?: 0
                                        LumbarState.pickUpCount = cnt
                                        Log.d("LumbarAngleData", "[픽업카운트 파싱] pickUpCnt=$cnt → LumbarState 업데이트")
                                    }

                                    "fall" -> {
                                        val oldFlag = freeFallFlag
                                        freeFallFlag = value.toIntOrNull() ?: 0
                                        Log.d("LumbarAngleData", "[낙상플래그 파싱] 파이프 형식: fall=$value → freeFallFlag=$freeFallFlag (변경: ${oldFlag != freeFallFlag})")
                                    }
                                }
                            }
                        }
                    }
                    Log.d("LumbarAngleData", "파이프 형식 파싱: elapsed=$sampleTime, angle=$feAngle, fall=$freeFallFlag")
                }
                // 공백 형식 파싱 (sampleTime:0 LumbarFEAng:74.18 LumbarLBAng:-58.84 LumbarRotAng:129.86 freeFallFlag:0)
                else {
                    val parts = dataString.trim().split(" ")
                    for (part in parts) {
                        if (part.contains(":")) {
                            val keyValue = part.split(":", limit = 2)
                            if (keyValue.size == 2) {
                                val key = keyValue[0]
                                val value = keyValue[1]

                                when (key) {
                                    "sampleTime" -> sampleTime = value.toLongOrNull() ?: 0L
                                    "FeAngle" -> feAngle = value.toFloatOrNull() ?: 0f
                                    "lbAngle" -> lbAngle = value.toFloatOrNull() ?: 0f


                                    "pickUpCnt" -> {
                                        val cnt = value.toIntOrNull(2) ?:0
                                        if(cnt > 0){
                                            LumbarState.pickUpCount = cnt
                                        }

                                        Log.d("LumbarAngleData", "[픽업 카운트 파싱] pickUpCnt=$cnt → LumbarState 업데이트 완료")
                                    }

                                    "freeFallFlag" -> {
                                        val oldFlag = freeFallFlag
                                        freeFallFlag = value.toIntOrNull() ?: 0
                                        Log.d("LumbarAngleData", "[낙상플래그 파싱] 공백 형식: freeFallFlag=$value → freeFallFlag=$freeFallFlag (변경: ${oldFlag != freeFallFlag})")
                                    }
                                }
                            }
                        }
                    }
                    Log.d("LumbarAngleData", "공백 형식 파싱: sampleTime=$sampleTime, feAngle=$feAngle, lbAngle=$lbAngle, freeFallFlag=$freeFallFlag")
                }

                Log.d("LumbarAngleData", "최종 파싱 결과: sampleTime=$sampleTime, feAngle=$feAngle, lbAngle=$lbAngle,freeFallFlag=$freeFallFlag")

                LumbarAngleData(
                    timestamp = System.currentTimeMillis() + sampleTime,
                    feAngle = feAngle,
                    lbAngle = lbAngle,
                    freeFallFlag = freeFallFlag
                )
            } catch (e: Exception) {
                Log.e("LumbarAngleData", "파싱 실패: ${e.message}")
                null
            }
        }
    }
}

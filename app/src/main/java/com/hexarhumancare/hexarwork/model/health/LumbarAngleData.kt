package com.hexarhumancare.hexarwork.model.health

/**
 * 허리각도 데이터 모델
 * 아두이노에서 전송되는 허리각도 관련 데이터를 저장
 */
data class LumbarAngleData(
    val timestamp: Long,
    val feAngle: Float,    // Flexion-Extension Angle (전후 굴곡각)
    val lbAngle: Float,    // Lateral Bending Angle (좌우 측굴각)
    val rotAngle: Float,   // Rotation Angle (회전각)
    val freeFallFlag: Int  // 낙상 감지 플래그 (0: 정상, 1: 낙상 감지)
) {
    /**
     * CSV 행 데이터로 변환
     */
    fun toCsvRow(): String {
        return "$timestamp,$feAngle,$lbAngle,$rotAngle,$freeFallFlag"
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
         * @param dataString 파싱할 데이터 문자열 (예: "|elapsed:123|feAngle:86.68|lbAngle:-75.90|rotAngle:231.28|fall:0")
         * @return LumbarAngleData 객체 또는 null (파싱 실패 시)
         */
        fun parseFromString(dataString: String): LumbarAngleData? {
            return try {
                val parts = dataString.trim().split('|')
                var elapsed: Long = 0
                var feAngle: Float = 0f
                var lbAngle: Float = 0f
                var rotAngle: Float = 0f
                var freeFallFlag: Int = 0

                for (part in parts) {
                    if (part.startsWith("elapsed:")) {
                        elapsed = part.substringAfter("elapsed:").toLongOrNull() ?: 0L
                    } else if (part.startsWith("feAngle:")) {
                        feAngle = part.substringAfter("feAngle:").toFloatOrNull() ?: 0f
                    } else if (part.startsWith("lbAngle:")) {
                        lbAngle = part.substringAfter("lbAngle:").toFloatOrNull() ?: 0f
                    } else if (part.startsWith("rotAngle:")) {
                        rotAngle = part.substringAfter("rotAngle:").toFloatOrNull() ?: 0f
                    } else if (part.startsWith("fall:")) {
                        freeFallFlag = part.substringAfter("fall:").toIntOrNull() ?: 0
                    }
                }

                LumbarAngleData(
                    timestamp = System.currentTimeMillis() + elapsed,
                    feAngle = feAngle,
                    lbAngle = lbAngle,
                    rotAngle = rotAngle,
                    freeFallFlag = freeFallFlag
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

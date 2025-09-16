package com.hexarhumancare.hexarwork.model.health

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 워치 센서 데이터 모델
 */
data class SensorData(
    val timestamp: Long,
    val heartRate: Int? = null,           // 심박수 (BPM)
    val temperature: Float? = null,       // 체온 (°C)
    val ambientTemperature: Float? = null, // 주변 온도 (°C)
    val respiratory: Float? = null,       // 호흡수 (breaths/min)
    val ppgAvg: Float? = null,           // PPG 평균값
    val rpeScale: Int? = null            // RPE Scale (0-10)
) {
    companion object {
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

        /**
         * CSV 헤더 반환
         */
        fun getCsvHeader(): String {
            return "Timestamp,DateTime,HeartRate,Temperature,AmbientTemperature,Respiratory,PPGAvg,RPEScale"
        }
    }

    /**
     * CSV 행 데이터로 변환
     */
    fun toCsvRow(): String {
        return "${timestamp},${SensorData.dateFormat.format(Date(timestamp))},${heartRate ?: ""},${temperature ?: ""},${ambientTemperature ?: ""},${respiratory ?: ""},${ppgAvg ?: ""},${rpeScale ?: ""}"
    }
}
package com.hexarhumancare.hexarwork.model

import android.util.Log
import java.text.SimpleDateFormat
import java.util.*

data class SensorData(
    val timestamp: Long = System.currentTimeMillis(),
    val heartRate: Int = -1,
    val objectTemperature: Float = -1f,
    val ambientTemperature: Float = -1f,
    val respiratoryRate: Int = -1,
    val ppgAvg: Float = -1f
) {
    companion object {
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
        
        /**
         * CSV 헤더 반환
         */
        fun getCsvHeader(): String {
            return "Timestamp,DateTime,HeartRate,ObjectTemperature,AmbientTemperature,RespiratoryRate,PPGAvg"
        }
    }
    
    /**
     * CSV 행 데이터로 변환
     */
    fun toCsvRow(): String {
        return "${timestamp},${SensorData.dateFormat.format(Date(timestamp))},${if (heartRate != -1) heartRate else ""},${if (objectTemperature != -1f) objectTemperature else ""},${if (ambientTemperature != -1f) ambientTemperature else ""},${if (respiratoryRate != -1) respiratoryRate else ""},${if (ppgAvg != -1f) ppgAvg else ""}"
    }
    
    /**
     * 데이터가 유효한지 확인
     */
    fun isValid(): Boolean {
        val isValid = heartRate != -1 || objectTemperature != -1f || ambientTemperature != -1f || respiratoryRate != -1 || ppgAvg != -1f
        Log.d("SensorData", "데이터 유효성 검사: HR=$heartRate, Temp=$objectTemperature, RR=$respiratoryRate, PPG=$ppgAvg -> $isValid")
        return isValid
    }
}

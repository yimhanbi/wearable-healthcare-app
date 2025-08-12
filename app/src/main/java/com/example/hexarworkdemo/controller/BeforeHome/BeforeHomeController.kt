package com.example.hexarworkdemo.controller.BeforeHome

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.example.hexarworkdemo.model.SensorData
import com.example.hexarworkdemo.utils.CsvExporter
import com.example.hexarworkdemo.utils.NavigationUtils
import com.example.hexarworkdemo.view.QRScan.QRScanActivity
import kotlinx.coroutines.*
import java.util.*
import java.text.SimpleDateFormat
import java.io.File
import android.content.Intent

class BeforeHomeController(private val context: Context) {

    private val TAG = "BeforeHomeController"

    // CSV 내보내기 유틸리티 (Samsung Sensor Data 폴더에 저장)
    private val csvExporter = CsvExporter(context, "Samsung Sensor Data")
    
    // 센서 데이터 수집 관련 변수들
    private var isCollecting = false
    private val sensorDataList = mutableListOf<SensorData>()
    private var dataCollectionJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    companion object {
        // Button click messages
        const val MSG_QR_SCAN_CLICKED = "QR 스캔하고 연동하기 클릭"
        const val MSG_QR_SCAN_NAVIGATION = "QR 스캔 화면으로 이동"
        const val MSG_HEXAR_HUMANCARE_CLICKED = "Hexar Humancare 클릭"
        const val MSG_CSV_EXPORT_SUCCESS = "CSV 파일 저장 완료"
        const val MSG_CSV_EXPORT_FAILED = "CSV 파일 저장 실패"
        const val MSG_DATA_COLLECTION_STARTED = "센서 데이터 수집이 시작되었습니다"
        const val MSG_DATA_COLLECTION_STOPPED = "센서 데이터 수집이 중단되었습니다"
        const val MSG_ALREADY_COLLECTING = "이미 데이터 수집 중입니다"
        const val MSG_NOT_COLLECTING = "데이터 수집이 진행 중이 아닙니다"
    }

    /**
     * QR 스캔 버튼 클릭 처리
     */
    fun handleQrScanClick() {
        Log.d(TAG, MSG_QR_SCAN_CLICKED)
        navigateToQrScan()
    }
    
    /**
     * Hexar Humancare 버튼 클릭 처리
     * 센서 데이터 수집 시작/중단 토글
     */
    fun handleHexarHumancareClick() {
        Log.d(TAG, MSG_HEXAR_HUMANCARE_CLICKED)
        
        if (isCollecting) {
            stopDataCollection()
        } else {
            startDataCollection()
        }
    }
    
    /**
     * 센서 데이터 수집 시작
     */
    private fun startDataCollection() {
        if (isCollecting) {
            Log.w(TAG, MSG_ALREADY_COLLECTING)
            Toast.makeText(context, MSG_ALREADY_COLLECTING, Toast.LENGTH_SHORT).show()
            return
        }
        
        isCollecting = true
        Log.i(TAG, "📱 [앱 모듈] === 센서 데이터 수집 시작 ===")
        
        Toast.makeText(context, MSG_DATA_COLLECTION_STARTED, Toast.LENGTH_SHORT).show()
        
        // 데이터 수집 시작 (1초마다 시뮬레이션 데이터 생성)
        dataCollectionJob = coroutineScope.launch {
            var dataIndex = 1
            while (isCollecting) {
                try {
                    delay(1000) // 1초마다 데이터 생성
                    
                    val sensorData = generateSimulatedSensorData(dataIndex++)
                    sensorDataList.add(sensorData)
                    
                    Log.i(TAG, "📱 [앱 모듈] 센서 데이터 수집: $sensorData")
                    
                    dataIndex++
                } catch (e: Exception) {
                    Log.e(TAG, "📱 [앱 모듈] 데이터 수집 중 오류", e)
                }
            }
        }
        
        Log.i(TAG, "📱 [앱 모듈] 센서 데이터 수집 작업 시작됨")
    }
    
    /**
     * 센서 데이터 수집 중단
     */
    private fun stopDataCollection() {
        if (!isCollecting) {
            Log.w(TAG, MSG_NOT_COLLECTING)
            Toast.makeText(context, MSG_NOT_COLLECTING, Toast.LENGTH_SHORT).show()
            return
        }
        
        isCollecting = false
        Log.i(TAG, "📱 [앱 모듈] === 센서 데이터 수집 중단 ===")
        
        // 데이터 수집 작업 중단
        dataCollectionJob?.cancel()
        dataCollectionJob = null
        
        Toast.makeText(context, MSG_DATA_COLLECTION_STOPPED, Toast.LENGTH_LONG).show()
        
        // 수집된 데이터가 있으면 CSV로 저장
        if (sensorDataList.isNotEmpty()) {
            saveDataToCsv()
            logDataStatistics(sensorDataList)
        } else {
            Log.w(TAG, "📱 [앱 모듈] 저장할 센서 데이터가 없습니다")
            Toast.makeText(context, "수집된 센서 데이터가 없습니다", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 시뮬레이션된 센서 데이터 생성 (테스트용)
     */
    private fun generateSimulatedSensorData(index: Int): SensorData {
        val currentTime = System.currentTimeMillis()
        
        return SensorData(
            timestamp = currentTime,
            heartRate = (60 + (Math.random() * 40)).toInt(), // 60-100 BPM
            temperature = 36.5f + (Math.random() * 1.0f).toFloat(), // 36.5-37.5°C
            ambientTemperature = 20.0f + (Math.random() * 15.0f).toFloat(), // 20-35°C
            respiratory = (12 + (Math.random() * 8)).toFloat(), // 12-20 breaths/min
            ppgAvg = 0.5f + (Math.random() * 0.5f).toFloat() // 0.5-1.0
        )
    }
    
    /**
     * 수집된 데이터를 CSV로 저장
     */
    private fun saveDataToCsv() {
        if (sensorDataList.isEmpty()) {
            Log.w(TAG, "📱 [앱 모듈] 저장할 센서 데이터가 없습니다")
            return
        }
        
        Log.i(TAG, "📱 [앱 모듈] === CSV 파일 저장 시작 ===")
        Log.i(TAG, "📱 [앱 모듈] 저장할 데이터 수: ${sensorDataList.size}개")
        
        try {
            val filePath = csvExporter.exportToCsv(sensorDataList)
            
            if (filePath != null) {
                Log.i(TAG, "📱 [앱 모듈] CSV 파일 저장 성공: $filePath")
                Toast.makeText(context, "$MSG_CSV_EXPORT_SUCCESS\n$filePath", Toast.LENGTH_LONG).show()
                
                // CSV 저장 완료 로그
                logCsvExportSuccess(sensorDataList, filePath)
                
            } else {
                Log.e(TAG, "📱 [앱 모듈] CSV 파일 저장 실패")
                Toast.makeText(context, MSG_CSV_EXPORT_FAILED, Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "📱 [앱 모듈] CSV 저장 중 오류 발생", e)
            Toast.makeText(context, "CSV 저장 중 오류가 발생했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        
        Log.i(TAG, "📱 [앱 모듈] === CSV 파일 저장 완료 ===")
    }
    
    /**
     * 데이터 수집 상태 확인
     */
    fun isDataCollecting(): Boolean = isCollecting
    
    /**
     * 수집된 데이터 개수 반환
     */
    fun getCollectedDataCount(): Int = sensorDataList.size
    
    /**
     * 워치에서 수집된 센서 데이터 추가
     * 워치 모듈에서 데이터를 전송받아 저장할 때 사용
     */
    fun addSensorDataFromWatch(sensorData: SensorData) {
        try {
            sensorDataList.add(sensorData)
            Log.i(TAG, "📱 [앱 모듈] 워치에서 센서 데이터 수신: $sensorData")
            Log.i(TAG, "📱 [앱 모듈] 현재 저장된 데이터 수: ${sensorDataList.size}개")
        } catch (e: Exception) {
            Log.e(TAG, "📱 [앱 모듈] 센서 데이터 추가 실패", e)
        }
    }
    
    /**
     * 워치에서 수집된 센서 데이터 목록 추가
     */
    fun addSensorDataListFromWatch(sensorDataList: List<SensorData>) {
        try {
            this.sensorDataList.addAll(sensorDataList)
            Log.i(TAG, "📱 [앱 모듈] 워치에서 센서 데이터 목록 수신: ${sensorDataList.size}개")
            Log.i(TAG, "📱 [앱 모듈] 총 저장된 데이터 수: ${this.sensorDataList.size}개")
        } catch (e: Exception) {
            Log.e(TAG, "📱 [앱 모듈] 센서 데이터 목록 추가 실패", e)
        }
    }

    /**
     * 외부에서 수집된 센서 데이터를 CSV로 저장
     * 워치 모듈에서 데이터를 전송받아 저장할 때 사용
     */
    fun exportSensorDataToCsv(sensorDataList: List<SensorData>) {
        if (sensorDataList.isEmpty()) {
            Log.w(TAG, "📱 [앱 모듈] 저장할 센서 데이터가 없습니다.")
            Toast.makeText(context, "저장할 센서 데이터가 없습니다.", Toast.LENGTH_SHORT).show()
            return
        }
        
        Log.i(TAG, "📱 [앱 모듈] === CSV 파일 저장 시작 ===")
        Log.i(TAG, "📱 [앱 모듈] 저장할 데이터 수: ${sensorDataList.size}개")
        Log.i(TAG, "📱 [앱 모듈] 저장 경로: Samsung Sensor Data 폴더")
        
        try {
            val filePath = csvExporter.exportToCsv(sensorDataList)
            
            if (filePath != null) {
                Log.i(TAG, "📱 [앱 모듈] CSV 파일 저장 성공: $filePath")
                Log.i(TAG, "📱 [앱 모듈] 파일명: ${filePath.substringAfterLast("/")}")
                Log.i(TAG, "📱 [앱 모듈] 폴더 경로: ${filePath.substringBeforeLast("/")}")
                
                Toast.makeText(context, "$MSG_CSV_EXPORT_SUCCESS\n$filePath", Toast.LENGTH_LONG).show()
                
                // 저장된 데이터 통계 로그
                logDataStatistics(sensorDataList)
                
                // CSV 저장 완료 로그
                logCsvExportSuccess(sensorDataList, filePath)
                
            } else {
                Log.e(TAG, "📱 [앱 모듈] CSV 파일 저장 실패")
                Toast.makeText(context, MSG_CSV_EXPORT_FAILED, Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "📱 [앱 모듈] CSV 저장 중 오류 발생", e)
            Toast.makeText(context, "CSV 저장 중 오류가 발생했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        
        Log.i(TAG, "📱 [앱 모듈] === CSV 파일 저장 완료 ===")
    }

    /**
     * 저장된 데이터 통계 로그
     */
    private fun logDataStatistics(sensorDataList: List<SensorData>) {
        if (sensorDataList.isEmpty()) return
        val heartRateData = sensorDataList.mapNotNull { it.heartRate }
        val temperatureData = sensorDataList.mapNotNull { it.temperature }
        val ambientTemperatureData = sensorDataList.mapNotNull { it.ambientTemperature }
        val respiratoryData = sensorDataList.mapNotNull { it.respiratory }
        val ppgAvgData = sensorDataList.mapNotNull { it.ppgAvg }

        Log.i(TAG, "📱 [앱 모듈] === 센서 데이터 통계 ===")
        Log.i(TAG, "📱 [앱 모듈] 총 데이터 수: ${sensorDataList.size}")
        Log.i(TAG, "📱 [앱 모듈] 심박수 데이터: ${heartRateData.size}개 (평균: ${if (heartRateData.isNotEmpty()) heartRateData.average().toInt() else 0})")
        Log.i(TAG, "📱 [앱 모듈] 체온 데이터: ${temperatureData.size}개 (평균: ${if (temperatureData.isNotEmpty()) temperatureData.average().toFloat() else 0f})")
        Log.i(TAG, "📱 [앱 모듈] 주변 온도 데이터: ${ambientTemperatureData.size}개 (평균: ${if (ambientTemperatureData.isNotEmpty()) ambientTemperatureData.average().toFloat() else 0f})")
        Log.i(TAG, "📱 [앱 모듈] 호흡수 데이터: ${respiratoryData.size}개 (평균: ${if (respiratoryData.isNotEmpty()) respiratoryData.average().toFloat() else 0f})")
        Log.i(TAG, "📱 [앱 모듈] PPG 평균 데이터: ${ppgAvgData.size}개 (평균: ${if (ppgAvgData.isNotEmpty()) ppgAvgData.average().toFloat() else 0f})")
        Log.i(TAG, "📱 [앱 모듈] =================================")
    }
    
    /**
     * CSV 저장 완료 상세 로그
     */
    private fun logCsvExportSuccess(sensorDataList: List<SensorData>, filePath: String) {
        val timestamp = System.currentTimeMillis()
        val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
        
        Log.i(TAG, "💾 [CSV 저장 완료] === CSV 파일 저장 성공 [$timeStr] ===")
        Log.i(TAG, "💾 [CSV 저장 완료] 파일 경로: $filePath")
        Log.i(TAG, "💾 [CSV 저장 완료] 저장된 데이터 수: ${sensorDataList.size}개")
        Log.i(TAG, "💾 [CSV 저장 완료] 파일 크기: ${getFileSize(filePath)}")
        Log.i(TAG, "💾 [CSV 저장 완료] 저장 시간: $timeStr")
        Log.i(TAG, "💾 [CSV 저장 완료] =================================")
    }
    
    /**
     * 파일 크기 가져오기
     */
    private fun getFileSize(filePath: String): String {
        return try {
            val file = File(filePath)
            if (file.exists()) {
                val sizeInBytes = file.length()
                when {
                    sizeInBytes < 1024 -> "${sizeInBytes} B"
                    sizeInBytes < 1024 * 1024 -> "${String.format("%.1f", sizeInBytes / 1024.0)} KB"
                    else -> "${String.format("%.1f", sizeInBytes / (1024.0 * 1024.0))} MB"
                }
            } else {
                "알 수 없음"
            }
        } catch (e: Exception) {
            "알 수 없음"
        }
    }

    /**
     * QR 스캔 화면으로 이동
     */
    private fun navigateToQrScan() {
        Log.d(TAG, MSG_QR_SCAN_NAVIGATION)
        try {
            val intent = Intent(context, com.example.hexarworkdemo.view.QRScan.QRScanActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "QR 스캔 화면 이동 실패", e)
        }
    }

    /**
     * 액티비티 종료 시 리소스 정리
     */
    fun onDestroy() {
        // 데이터 수집 중이면 중단
        if (isCollecting) {
            stopDataCollection()
        }
        
        // 코루틴 정리
        coroutineScope.cancel()
        
        Log.d(TAG, "📱 [앱 모듈] BeforeHomeController 리소스 정리")
    }
}
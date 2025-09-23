package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.os.Environment
import android.util.Log
import com.hexarhumancare.hexarwork.model.health.SensorData
import com.hexarhumancare.hexarwork.model.health.LumbarAngleData
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

/**
 * 센서 데이터를 CSV 파일로 내보내는 유틸리티
 */
class CsvExporter(
    private val context: Context,
    private val folderName: String = "HexarWorkData"
) {
    
    companion object {
        private const val TAG = "CsvExporter"
        private const val FILE_PREFIX = "sensor_data"
        private const val FILE_EXTENSION = ".csv"
    }
    
    /**
     * 센서 데이터를 CSV 파일로 저장
     * @param sensorDataList 저장할 센서 데이터 리스트
     * @return 저장된 파일 경로 또는 null (실패 시)
     */
    fun exportToCsv(sensorDataList: List<SensorData>): String? {
        if (sensorDataList.isEmpty()) {
            Log.w(TAG, "💾 [CSV 내보내기] 저장할 센서 데이터가 없습니다.")
            return null
        }
        
        Log.i(TAG, "💾 [CSV 내보내기] === CSV 파일 저장 시작 ===")
        Log.i(TAG, "💾 [CSV 내보내기] 저장할 데이터 수: ${sensorDataList.size}개")
        Log.i(TAG, "💾 [CSV 내보내기] 저장 폴더: $folderName")
        
        // 권한 및 환경 상태 확인
        checkEnvironmentStatus()
        
        try {
            // 외부 저장소 디렉토리 생성
            val folder = createDataFolder()
            if (folder == null) {
                Log.e(TAG, "💾 [CSV 내보내기] 데이터 폴더를 생성할 수 없습니다.")
                return null
            }
            
            // 파일명 생성 (현재 시간 기준)
            val fileName = generateFileName()
            val file = File(folder, fileName)
            
            Log.i(TAG, "💾 [CSV 내보내기] 파일명: $fileName")
            Log.i(TAG, "💾 [CSV 내보내기] 전체 경로: ${file.absolutePath}")
            
            // 파일 쓰기 권한 확인
            if (!checkFileWritePermission(folder)) {
                Log.e(TAG, "💾 [CSV 내보내기] 파일 쓰기 권한이 없습니다.")
                return null
            }
            
            // CSV 파일 작성
            FileWriter(file).use { writer ->
                // 헤더 작성
                val header = SensorData.getCsvHeader()
                writer.append(header)
                writer.append("\n")
                Log.i(TAG, "💾 [CSV 내보내기] 헤더 작성 완료: $header")
                
                // 데이터 행 작성
                var rowCount = 0
                sensorDataList.forEach { sensorData ->
                    val csvRow = sensorData.toCsvRow()
                    writer.append(csvRow)
                    writer.append("\n")
                    rowCount++
                    
                    // 100개마다 진행 상황 로그
                    if (rowCount % 100 == 0) {
                        Log.d(TAG, "💾 [CSV 내보내기] 데이터 행 작성 진행: $rowCount/${sensorDataList.size}")
                    }
                }
                
                writer.flush()
                Log.i(TAG, "💾 [CSV 내보내기] 총 ${rowCount}개 데이터 행 작성 완료")
            }
            
            // 파일 생성 확인
            if (!file.exists()) {
                Log.e(TAG, "💾 [CSV 내보내기] 파일이 생성되지 않았습니다.")
                return null
            }
            
            // 파일 크기 확인
            val fileSize = getFileSize(file.absolutePath)
            Log.i(TAG, "💾 [CSV 내보내기] 파일 크기: $fileSize")
            
            Log.i(TAG, "💾 [CSV 내보내기] CSV 파일 저장 완료: ${file.absolutePath}")
            Log.i(TAG, "💾 [CSV 내보내기] 저장된 데이터 수: ${sensorDataList.size}")
            Log.i(TAG, "💾 [CSV 내보내기] =================================")
            
            return file.absolutePath
            
        } catch (e: IOException) {
            Log.e(TAG, "💾 [CSV 내보내기] CSV 파일 저장 중 IOException 발생", e)
            Log.e(TAG, "💾 [CSV 내보내기] 오류 메시지: ${e.message}")
            return null
        } catch (e: Exception) {
            Log.e(TAG, "💾 [CSV 내보내기] 예상치 못한 오류 발생", e)
            Log.e(TAG, "💾 [CSV 내보내기] 오류 타입: ${e.javaClass.simpleName}")
            Log.e(TAG, "💾 [CSV 내보내기] 오류 메시지: ${e.message}")
            return null
        }
    }
    
    /**
     * 각도 데이터를 CSV 파일로 저장
     * @param angleDataList 저장할 각도 데이터 리스트
     * @param fileName 파일명 (확장자 포함)
     * @return 저장된 파일 경로 또는 null (실패 시)
     */
    fun exportAngleDataToCsv(angleDataList: List<String>, fileName: String): String? {
        if (angleDataList.isEmpty()) {
            Log.w(TAG, "💾 [각도 CSV 내보내기] 저장할 각도 데이터가 없습니다.")
            return null
        }
        
        Log.i(TAG, "💾 [각도 CSV 내보내기] === 각도 CSV 파일 저장 시작 ===")
        Log.i(TAG, "💾 [각도 CSV 내보내기] 저장할 데이터 수: ${angleDataList.size}개")
        Log.i(TAG, "💾 [각도 CSV 내보내기] 저장 폴더: $folderName")
        
        // 권한 및 환경 상태 확인
        checkEnvironmentStatus()
        
        try {
            // 외부 저장소 디렉토리 생성
            val folder = createDataFolder()
            if (folder == null) {
                Log.e(TAG, "💾 [각도 CSV 내보내기] 데이터 폴더를 생성할 수 없습니다.")
                return null
            }
            
            // 파일명 생성 (현재 시간 기준)
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val finalFileName = if (fileName.endsWith(".csv")) fileName else "${fileName}_${timestamp}.csv"
            val file = File(folder, finalFileName)
            
            Log.i(TAG, "💾 [각도 CSV 내보내기] 파일명: $finalFileName")
            Log.i(TAG, "💾 [각도 CSV 내보내기] 전체 경로: ${file.absolutePath}")
            
            // 파일 쓰기 권한 확인
            if (!checkFileWritePermission(folder)) {
                Log.e(TAG, "💾 [각도 CSV 내보내기] 파일 쓰기 권한이 없습니다.")
                return null
            }
            
            // CSV 파일 작성
            FileWriter(file).use { writer ->
                // 헤더 작성
                val header = "timestamp,angle_value"
                writer.append(header)
                writer.append("\n")
                Log.i(TAG, "💾 [각도 CSV 내보내기] 헤더 작성 완료: $header")
                
                // 데이터 행 작성
                var rowCount = 0
                angleDataList.forEachIndexed { index, angleValue ->
                    val timestamp = System.currentTimeMillis() + index * 1000L
                    val csvRow = "$timestamp,$angleValue"
                    writer.append(csvRow)
                    writer.append("\n")
                    rowCount++
                    
                    // 100개마다 진행 상황 로그
                    if (rowCount % 100 == 0) {
                        Log.d(TAG, "💾 [각도 CSV 내보내기] 데이터 행 작성 진행: $rowCount/${angleDataList.size}")
                    }
                }
                
                writer.flush()
                Log.i(TAG, "💾 [각도 CSV 내보내기] 총 ${rowCount}개 데이터 행 작성 완료")
            }
            
            // 파일 생성 확인
            if (!file.exists()) {
                Log.e(TAG, "💾 [각도 CSV 내보내기] 파일이 생성되지 않았습니다.")
                return null
            }
            
            // 파일 크기 확인
            val fileSize = getFileSize(file.absolutePath)
            Log.i(TAG, "💾 [각도 CSV 내보내기] 파일 크기: $fileSize")
            
            Log.i(TAG, "💾 [각도 CSV 내보내기] CSV 파일 저장 완료: ${file.absolutePath}")
            Log.i(TAG, "💾 [각도 CSV 내보내기] 저장된 데이터 수: ${angleDataList.size}")
            Log.i(TAG, "💾 [각도 CSV 내보내기] =================================")
            
            return file.absolutePath
            
        } catch (e: IOException) {
            Log.e(TAG, "💾 [각도 CSV 내보내기] CSV 파일 저장 중 IOException 발생", e)
            Log.e(TAG, "💾 [각도 CSV 내보내기] 오류 메시지: ${e.message}")
            return null
        } catch (e: Exception) {
            Log.e(TAG, "💾 [각도 CSV 내보내기] 예상치 못한 오류 발생", e)
            Log.e(TAG, "💾 [각도 CSV 내보내기] 오류 타입: ${e.javaClass.simpleName}")
            Log.e(TAG, "💾 [각도 CSV 내보내기] 오류 메시지: ${e.message}")
            return null
        }
    }
    
    /**
     * 허리각도(모션 센서) 데이터를 CSV 파일로 저장
     * 파일명 규칙: motion_sensor_data_YYYYMMDD_HHmmss.csv
     * @param lumbarAngleDataList 저장할 허리각도 데이터 리스트
     * @return 저장된 파일 경로 또는 null (실패 시)
     */
    fun exportLumbarAngleDataToCsv(lumbarAngleDataList: List<LumbarAngleData>): String? {
        if (lumbarAngleDataList.isEmpty()) {
            Log.w(TAG, "💾 [허리각 CSV 내보내기] 저장할 허리각도 데이터가 없습니다.")
            return null
        }
        
        Log.i(TAG, "💾 [허리각 CSV 내보내기] === 허리각도 CSV 파일 저장 시작 ===")
        Log.i(TAG, "💾 [허리각 CSV 내보내기] 저장할 데이터 수: ${lumbarAngleDataList.size}개")
        Log.i(TAG, "💾 [허리각 CSV 내보내기] 저장 폴더: $folderName")
        
        // 권한 및 환경 상태 확인
        checkEnvironmentStatus()
        
        try {
            // 외부 저장소 디렉토리 생성
            val folder = createDataFolder()
            if (folder == null) {
                Log.e(TAG, "💾 [허리각 CSV 내보내기] 데이터 폴더를 생성할 수 없습니다.")
                return null
            }
            
            // 파일명 생성 (현재 시간 기준)
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val finalFileName = "motion_sensor_data_${timestamp}.csv"
            val file = File(folder, finalFileName)
            
            Log.i(TAG, "💾 [허리각 CSV 내보내기] 파일명: $finalFileName")
            Log.i(TAG, "💾 [허리각 CSV 내보내기] 전체 경로: ${file.absolutePath}")
            
            // 파일 쓰기 권한 확인
            if (!checkFileWritePermission(folder)) {
                Log.e(TAG, "💾 [허리각 CSV 내보내기] 파일 쓰기 권한이 없습니다.")
                return null
            }
            
            // CSV 파일 작성
            FileWriter(file).use { writer ->
                // 헤더 작성
                val header = LumbarAngleData.getCsvHeader()
                writer.append(header)
                writer.append("\n")
                Log.i(TAG, "💾 [허리각 CSV 내보내기] 헤더 작성 완료: $header")
                
                // 데이터 행 작성
                var rowCount = 0
                lumbarAngleDataList.forEach { lumbarData ->
                    val csvRow = lumbarData.toCsvRow()
                    writer.append(csvRow)
                    writer.append("\n")
                    rowCount++
                    
                    // 100개마다 진행 상황 로그
                    if (rowCount % 100 == 0) {
                        Log.d(TAG, "💾 [허리각 CSV 내보내기] 데이터 행 작성 진행: $rowCount/${lumbarAngleDataList.size}")
                    }
                }
                
                writer.flush()
                Log.i(TAG, "💾 [허리각 CSV 내보내기] 총 ${rowCount}개 데이터 행 작성 완료")
            }
            
            // 파일 생성 확인
            if (!file.exists()) {
                Log.e(TAG, "💾 [허리각 CSV 내보내기] 파일이 생성되지 않았습니다.")
                return null
            }
            
            // 파일 크기 확인
            val fileSize = getFileSize(file.absolutePath)
            Log.i(TAG, "💾 [허리각 CSV 내보내기] 파일 크기: $fileSize")
            
            Log.i(TAG, "💾 [허리각 CSV 내보내기] CSV 파일 저장 완료: ${file.absolutePath}")
            Log.i(TAG, "💾 [허리각 CSV 내보내기] 저장된 데이터 수: ${lumbarAngleDataList.size}")
            Log.i(TAG, "💾 [허리각 CSV 내보내기] =================================")
            
            return file.absolutePath
            
        } catch (e: IOException) {
            Log.e(TAG, "💾 [허리각 CSV 내보내기] CSV 파일 저장 중 IOException 발생", e)
            Log.e(TAG, "💾 [허리각 CSV 내보내기] 오류 메시지: ${e.message}")
            return null
        } catch (e: Exception) {
            Log.e(TAG, "💾 [허리각 CSV 내보내기] 예상치 못한 오류 발생", e)
            Log.e(TAG, "💾 [허리각 CSV 내보내기] 오류 타입: ${e.javaClass.simpleName}")
            Log.e(TAG, "💾 [허리각 CSV 내보내기] 오류 메시지: ${e.message}")
            return null
        }
    }
    
    /**
     * 환경 상태 확인
     */
    private fun checkEnvironmentStatus() {
        Log.d(TAG, "💾 [환경 확인] === 환경 상태 확인 ===")
        
        // 외부 저장소 상태 확인
        val externalState = Environment.getExternalStorageState()
        Log.d(TAG, "💾 [환경 확인] 외부 저장소 상태: $externalState")
        
        // 외부 저장소 디렉토리 확인
        val externalDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        Log.d(TAG, "💾 [환경 확인] Documents 디렉토리: ${externalDir.absolutePath}")
        Log.d(TAG, "💾 [환경 확인] Documents 디렉토리 존재: ${externalDir.exists()}")
        Log.d(TAG, "💾 [환경 확인] Documents 디렉토리 쓰기 가능: ${externalDir.canWrite()}")
        
        // 앱 전용 외부 저장소 확인
        val appExternalDir = context.getExternalFilesDir(null)
        Log.d(TAG, "💾 [환경 확인] 앱 전용 외부 저장소: ${appExternalDir?.absolutePath}")
        Log.d(TAG, "💾 [환경 확인] 앱 전용 외부 저장소 존재: ${appExternalDir?.exists()}")
        Log.d(TAG, "💾 [환경 확인] 앱 전용 외부 저장소 쓰기 가능: ${appExternalDir?.canWrite()}")
        
        Log.d(TAG, "💾 [환경 확인] =================================")
    }
    
    /**
     * 파일 쓰기 권한 확인
     */
    private fun checkFileWritePermission(folder: File): Boolean {
        try {
            // 테스트 파일 생성 시도
            val testFile = File(folder, "test_write_permission.tmp")
            testFile.writeText("test")
            val canWrite = testFile.exists()
            testFile.delete()
            
            Log.d(TAG, "💾 [권한 확인] 폴더 쓰기 권한: $canWrite")
            return canWrite
        } catch (e: Exception) {
            Log.e(TAG, "💾 [권한 확인] 파일 쓰기 권한 확인 실패", e)
            return false
        }
    }
    
    /**
     * 데이터 폴더 생성
     * @return 생성된 폴더 또는 null (실패 시)
     */
    private fun createDataFolder(): File? {
        try {
            // 1. 공용 Documents 폴더 우선 시도 (USB 연결 시 접근 가능)
            val externalDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val hexarWorkFolder = File(externalDir, folderName)
            if (createFolderIfNotExists(hexarWorkFolder)) {
                Log.d(TAG, "💾 [폴더 생성] 공용 Documents 폴더에 폴더 생성: ${hexarWorkFolder.absolutePath}")
                return hexarWorkFolder
            }
            
            // 2. 공용 Downloads 폴더 시도 (USB 연결 시 접근 가능)
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val hexarWorkDownloadsFolder = File(downloadsDir, folderName)
            if (createFolderIfNotExists(hexarWorkDownloadsFolder)) {
                Log.d(TAG, "💾 [폴더 생성] 공용 Downloads 폴더에 폴더 생성: ${hexarWorkDownloadsFolder.absolutePath}")
                return hexarWorkDownloadsFolder
            }
            
            // 3. 외부 저장소 루트에 직접 생성 시도
            val externalStorageDir = Environment.getExternalStorageDirectory()
            val hexarWorkRootFolder = File(externalStorageDir, folderName)
            if (createFolderIfNotExists(hexarWorkRootFolder)) {
                Log.d(TAG, "💾 [폴더 생성] 외부 저장소 루트에 폴더 생성: ${hexarWorkRootFolder.absolutePath}")
                return hexarWorkRootFolder
            }
            
            // 4. 앱 전용 외부 저장소 시도 (Android 11+ 권장, USB 접근 제한적)
            val appExternalDir = context.getExternalFilesDir(null)
            if (appExternalDir != null) {
                val hexarWorkAppFolder = File(appExternalDir, folderName)
                if (createFolderIfNotExists(hexarWorkAppFolder)) {
                    Log.d(TAG, "💾 [폴더 생성] 앱 전용 외부 저장소에 폴더 생성: ${hexarWorkAppFolder.absolutePath}")
                    return hexarWorkAppFolder
                }
            }
            
            // 5. 앱 내부 저장소 시도 (최후 수단, USB 접근 불가)
            val internalDir = File(context.filesDir, folderName)
            if (createFolderIfNotExists(internalDir)) {
                Log.d(TAG, "💾 [폴더 생성] 앱 내부 저장소에 폴더 생성: ${internalDir.absolutePath}")
                return internalDir
            }
            
            Log.e(TAG, "💾 [폴더 생성] 모든 저장소에 폴더 생성 실패")
            return null
            
        } catch (e: Exception) {
            Log.e(TAG, "💾 [폴더 생성] 폴더 생성 중 오류 발생", e)
            return null
        }
    }
    
    /**
     * 폴더가 존재하지 않으면 생성
     */
    private fun createFolderIfNotExists(folder: File): Boolean {
        return try {
            if (!folder.exists()) {
                if (folder.mkdirs()) {
                    Log.d(TAG, "💾 [폴더 생성] 폴더 생성 성공: ${folder.absolutePath}")
                    true
                } else {
                    Log.e(TAG, "💾 [폴더 생성] 폴더 생성 실패: ${folder.absolutePath}")
                    false
                }
            } else {
                Log.d(TAG, "💾 [폴더 생성] 폴더 이미 존재: ${folder.absolutePath}")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "💾 [폴더 생성] 폴더 생성 중 오류", e)
            false
        }
    }
    
    /**
     * 파일명 생성 (현재 시간 기준)
     */
    private fun generateFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return "${FILE_PREFIX}_${timestamp}${FILE_EXTENSION}"
    }
    
    /**
     * 저장된 CSV 파일 목록 조회
     */
    fun getSavedCsvFiles(): List<File> {
        return try {
            val folder = createDataFolder()
            if (folder != null && folder.exists()) {
                folder.listFiles { file ->
                    file.isFile && file.name.endsWith(FILE_EXTENSION)
                }?.toList() ?: emptyList()
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "저장된 CSV 파일 목록 조회 중 오류 발생", e)
            emptyList()
        }
    }
    
    /**
     * 가장 최근 CSV 파일 경로 반환
     */
    fun getLatestCsvFilePath(): String? {
        val files = getSavedCsvFiles()
        if (files.isEmpty()) return null
        
        val latestFile = files.maxByOrNull { it.lastModified() }
        return latestFile?.absolutePath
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
}

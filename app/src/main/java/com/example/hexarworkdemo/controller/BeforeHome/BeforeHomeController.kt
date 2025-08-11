package com.example.hexarworkdemo.controller.BeforeHome

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.example.hexarworkdemo.utils.NavigationUtils
import com.example.hexarworkdemo.view.QRScan.QRScanActivity
import kotlinx.coroutines.*

class BeforeHomeController(private val context: Context) {

    private val TAG = "BeforeHomeController"

    //Raw data 수집 관련 변수들
    private var isCollecting = false
    private val rawDataList = mutableListOf<String>()
    private var dataCollectionJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    companion object {
        // Button click messages
        const val MSG_QR_SCAN_CLICKED = "QR 스캔하고 연동하기 클릭"
        const val MSG_QR_SCAN_NAVIGATION = "QR 스캔 화면으로 이동"
        const val MSG_HEXAR_HUMANCARE_CLICKED = "Hexar Humancare 클릭"
        const val MSG_DATA_COLLECTION_START = "수집 시작"
        const val MSG_DATA_COLLECTION_STOP = "수집 중지"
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
     */
    fun handleHexarHumancareClick() {
        Log.d(TAG, MSG_HEXAR_HUMANCARE_CLICKED)

        if (!isCollecting) {
            startDataCollection()
        } else {
            stopDataCollection()
        }
    }

    /**
     *  Raw data 수집 시작
     */
    private fun startDataCollection() {
        isCollecting = true
        rawDataList.clear()
        Log.d(TAG, MSG_DATA_COLLECTION_START)

        Toast.makeText(context,"수집을 시작합니다", Toast.LENGTH_SHORT).show()

        dataCollectionJob = coroutineScope.launch {
            var dataIndex = 1
            while (isCollecting) {
                delay(1000)
                if (isCollecting) {
                    val rawData = "Raw Data ${dataIndex++}: ${System.currentTimeMillis()}"
                    rawDataList.add(rawData)
                    Log.d(TAG, "Raw Data 수집: $rawData")
                }
            }
        }
    }

    /**
     *  Raw data 수집 중단
     */
    private fun stopDataCollection() {
        isCollecting = false
        dataCollectionJob?.cancel()
        Log.d(TAG, MSG_DATA_COLLECTION_STOP)

        Toast.makeText(context,"수집을 중단합니다", Toast.LENGTH_SHORT).show()

        if (rawDataList.isNotEmpty()) {
            Log.d(TAG, "===수집된 Raw Data 목록===")
            rawDataList.forEachIndexed { index, rawData ->
                Log.d(TAG, "[$index] $rawData")
            }
            Log.d(TAG, "총 ${rawDataList.size}개의 데이터 수집되었습니다.")
        } else {
            Log.d(TAG, "수집된 데이터가 없습니다.")
        }
    }


    /**
     * QR 스캔 화면으로 이동
     */
    private fun navigateToQrScan() {
        Log.d(TAG, MSG_QR_SCAN_NAVIGATION)
        NavigationUtils.navigateToActivitySimple(context, QRScanActivity::class.java, false)
    }

    /**
     * 리소스 정리
     */
    fun onDestroy() {
        isCollecting = false
        dataCollectionJob?.cancel()
        coroutineScope.cancel()
    }
}
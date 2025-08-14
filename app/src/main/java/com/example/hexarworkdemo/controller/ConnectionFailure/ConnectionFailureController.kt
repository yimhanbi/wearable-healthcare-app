package com.example.hexarworkdemo.controller.QRScanFailure

import android.util.Log

class QRScanFailureController(
    private val host: Any // Placeholder, can be Activity/Fragment in future
) {
    private val TAG = "QRScanFailureController"

    init {
        Log.d(TAG, "컨트롤러 초기화")
    }

    fun retryConnection() {
        Log.d(TAG, "다시 연결 시도")
        // TODO: BLE 연결 재시도 로직 추가 (스캔/연결 재시작 등)
    }
}

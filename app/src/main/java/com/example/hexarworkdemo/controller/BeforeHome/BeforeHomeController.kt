package com.example.hexarworkdemo.controller.BeforeHome

import android.content.Context
import android.util.Log
import com.example.hexarworkdemo.utils.NavigationUtils
import com.example.hexarworkdemo.view.QRScan.QRScanActivity

class BeforeHomeController(private val context: Context) {
    
    private val TAG = "BeforeHomeController"
    
    companion object {
        // Button click messages
        const val MSG_QR_SCAN_CLICKED = "QR 스캔하고 연동하기 클릭"
        const val MSG_QR_SCAN_NAVIGATION = "QR 스캔 화면으로 이동"
    }
    
    /**
     * QR 스캔 버튼 클릭 처리
     */
    fun handleQrScanClick() {
        Log.d(TAG, MSG_QR_SCAN_CLICKED)
        navigateToQrScan()
    }
    
    /**
     * QR 스캔 화면으로 이동
     */
    private fun navigateToQrScan() {
        Log.d(TAG, MSG_QR_SCAN_NAVIGATION)
        NavigationUtils.navigateToActivitySimple(context, QRScanActivity::class.java, false)
    }
} 
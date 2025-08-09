package com.example.hexarworkdemo.view.BeforeHome

import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.BeforeHome.BeforeHomeController

class BeforeHomeActivity : ComponentActivity() {

    private val TAG = "BeforeHomeActivity"
    private lateinit var ivQrScan: ImageView
    
    private lateinit var beforeHomeController: BeforeHomeController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_before_home)

        Log.d(TAG, "BeforeHomeActivity 시작")
        initializeViews()
        initializeController()
        setupClickListeners()
    }

    private fun initializeViews() {
        ivQrScan = findViewById(R.id.iv_qr_scan_card)
        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun initializeController() {
        beforeHomeController = BeforeHomeController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun setupClickListeners() {
        ivQrScan.setOnClickListener {
            Log.d(TAG, BeforeHomeController.MSG_QR_SCAN_CLICKED)
            beforeHomeController.handleQrScanClick()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "BeforeHomeActivity 종료")
    }
} 
package com.example.hexarworkdemo.view.BeforeHome

import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.BeforeHome.BeforeHomeController

class BeforeHomeActivity : ComponentActivity() {

    private val TAG = "BeforeHomeActivity"

    private val ivQrScan: ImageView by lazy { findViewById(R.id.iv_qr_scan_card) }
    private val tvHexarHumancare: TextView by lazy { findViewById(R.id.tv_hexar_humancare) }

    private val beforeHomeController: BeforeHomeController by lazy { BeforeHomeController(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_before_home)

        Log.d(TAG, "BeforeHomeActivity 시작")
        setupClickListeners()
        Log.d(TAG, "초기화 완료")
    }

    private fun setupClickListeners() {
        ivQrScan.setOnClickListener {
            Log.d(TAG, BeforeHomeController.MSG_QR_SCAN_CLICKED)
            beforeHomeController.handleQrScanClick()
        }

        tvHexarHumancare.setOnClickListener {
            Log.d(TAG, BeforeHomeController.MSG_HEXAR_HUMANCARE_CLICKED)
            beforeHomeController.handleHexarHumancareClick()
        }
        Log.d(TAG, "클릭 리스너 설정 완료")
    }

    override fun onDestroy() {
        beforeHomeController.onDestroy()
        super.onDestroy()
        Log.d(TAG, "BeforeHomeActivity 종료")
    }
}
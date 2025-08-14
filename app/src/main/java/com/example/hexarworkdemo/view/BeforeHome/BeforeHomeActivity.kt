package com.example.hexarworkdemo.view.BeforeHome

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.BeforeHome.BeforeHomeController

class BeforeHomeActivity : ComponentActivity() {

    private val TAG = "BeforeHomeActivity"

    private lateinit var ivQrScan: ImageView
    private lateinit var tvHexarHumancare: TextView
    private lateinit var beforeHomeController: BeforeHomeController
    
    // 데이터 수집 상태 관리
    private var isDataCollecting = false
    


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            setContentView(R.layout.activity_before_home)
            Log.d(TAG, "BeforeHomeActivity 시작")
            
            initializeViews()
            initializeController()
            setupClickListeners()
            
            Log.d(TAG, "초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "BeforeHomeActivity 초기화 실패", e)
            // 에러 발생 시 간단한 텍스트 표시
            val textView = TextView(this)
            textView.text = "화면 로드 실패\n${e.message}"
            textView.textSize = 16f
            setContentView(textView)
        }
    }
    
    /**
     * 데이터 수집 토글 기능
     */
    private fun toggleDataCollection() {
        if (isDataCollecting) {
            // 데이터 수집 중단
            Log.d(TAG, "데이터 수집 중단")
            isDataCollecting = false
            beforeHomeController.handleHexarHumancareClick()
        } else {
            // 데이터 수집 시작
            Log.d(TAG, "데이터 수집 시작")
            isDataCollecting = true
            beforeHomeController.handleHexarHumancareClick()
        }
    }
    
    private fun initializeViews() {
        try {
            ivQrScan = findViewById(R.id.iv_qr_scan_card)
            tvHexarHumancare = findViewById(R.id.tv_hexar_humancare)
            
            Log.d(TAG, "뷰 초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "뷰 초기화 실패", e)
            throw e
        }
    }
    
    private fun initializeController() {
        try {
            beforeHomeController = BeforeHomeController(this)
            Log.d(TAG, "컨트롤러 초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "컨트롤러 초기화 실패", e)
            throw e
        }
    }

    private fun setupClickListeners() {
        try {
            ivQrScan.setOnClickListener {
                Log.d(TAG, BeforeHomeController.MSG_QR_SCAN_CLICKED)
                beforeHomeController.handleQrScanClick()
            }

            tvHexarHumancare.setOnClickListener {
                Log.d(TAG, "Hexar Humancare 클릭 - 데이터 수집 토글")
                toggleDataCollection()
            }
            
            Log.d(TAG, "클릭 리스너 설정 완료")
        } catch (e: Exception) {
            Log.e(TAG, "클릭 리스너 설정 실패", e)
        }
    }
    

    

    

    


    override fun onDestroy() {
        try {
            if (::beforeHomeController.isInitialized) {
                beforeHomeController.onDestroy()
            }
        } catch (e: Exception) {
            Log.e(TAG, "컨트롤러 정리 실패", e)
        }
        super.onDestroy()
        Log.d(TAG, "BeforeHomeActivity 종료")
    }
}
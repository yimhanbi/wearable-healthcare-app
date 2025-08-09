package com.example.wear.view

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.example.wear.R
import com.example.wear.controller.LoadingController

class LoadingActivity : ComponentActivity() {
    
    private val TAG = "LoadingActivity"
    private lateinit var loadingController: LoadingController
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_loading)
        
        Log.d(TAG, "LoadingActivity 시작")
        
        initializeViews()
        initializeController()
        startLoading()
    }
    
    private fun initializeViews() {
        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun initializeController() {
        loadingController = LoadingController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }
    
    private fun startLoading() {
        loadingController.startLoading(
            onProgressUpdate = { progress ->
                // 진행률 표시 제거
            },
            onLoadingComplete = {
                Log.d(TAG, "로딩 완료 - 로그인 화면으로 이동")
                loadingController.navigateToLogin()
                finish()
            }
        )
    }
    
    override fun onDestroy() {
        super.onDestroy()
        loadingController.cleanup()
        Log.d(TAG, "LoadingActivity 종료")
    }
} 
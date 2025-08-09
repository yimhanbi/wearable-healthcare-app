package com.example.hexarworkdemo.view.Loading

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.Loading.LoadingController

class LoadingActivity : ComponentActivity() {

    private val TAG = "LoadingActivity"
    private lateinit var loadingController: LoadingController
    private lateinit var tvSubtitle: TextView
    private lateinit var tvCompanyName: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_loading)

        Log.d(TAG, "LoadingActivity 시작")

        initializeViews()
        initializeController()
        startLoading()
    }

    private fun initializeViews() {
        tvSubtitle = findViewById(R.id.tv_subtitle)
        tvCompanyName = findViewById(R.id.tv_company_name)
        Log.d(TAG, "뷰 초기화 완료")
    }

    private fun initializeController() {
        loadingController = LoadingController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun startLoading() {
        loadingController.startLoading(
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
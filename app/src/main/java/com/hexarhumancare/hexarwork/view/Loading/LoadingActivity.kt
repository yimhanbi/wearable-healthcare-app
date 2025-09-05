package com.hexarhumancare.hexarwork.view.Loading

import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.Loading.LoadingController

class LoadingActivity : ComponentActivity() {

    private val TAG = "LoadingActivity"
    private lateinit var loadingController: LoadingController
    private lateinit var ivLogo: ImageView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvCompanyName: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            Log.d(TAG, "LoadingActivity 시작 - 레이아웃 설정 시작")
            setContentView(R.layout.activity_loading)
            Log.d(TAG, "레이아웃 설정 완료")

            initializeViews()
            initializeController()
            startLoading()
            
        } catch (e: Exception) {
            Log.e(TAG, "LoadingActivity 초기화 실패", e)
            // 에러 발생 시 간단한 텍스트 표시
            val textView = TextView(this)
            textView.text = "로딩 화면 로드 실패\n${e.message}"
            textView.textSize = 16f
            textView.setPadding(32, 32, 32, 32)
            setContentView(textView)
        }
    }

    private fun initializeViews() {
        try {
            Log.d(TAG, "뷰 초기화 시작")
            
            // 각 View를 개별적으로 찾기
            ivLogo = findViewById(R.id.iv_logo)
            Log.d(TAG, "ivLogo 찾기 완료")
            
            tvSubtitle = findViewById(R.id.tv_subtitle)
            Log.d(TAG, "tvSubtitle 찾기 완료")
            
            tvCompanyName = findViewById(R.id.tv_company_name)
            Log.d(TAG, "tvCompanyName 찾기 완료")
            
            Log.d(TAG, "뷰 초기화 완료")
            
        } catch (e: Exception) {
            Log.e(TAG, "뷰 초기화 실패", e)
            throw e
        }
    }

    private fun initializeController() {
        try {
            Log.d(TAG, "컨트롤러 초기화 시작")
            loadingController = LoadingController(this)
            Log.d(TAG, "컨트롤러 초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "컨트롤러 초기화 실패", e)
            throw e
        }
    }

    private fun startLoading() {
        try {
            Log.d(TAG, "로딩 시작")
            loadingController.startLoading(
                onLoadingComplete = {
                    Log.d(TAG, "로딩 완료 - 로그인 화면으로 이동")
                    loadingController.navigateToLogin()
                    finish()
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "로딩 시작 실패", e)
        }
    }

    override fun onDestroy() {
        try {
            if (::loadingController.isInitialized) {
                loadingController.cleanup()
            }
        } catch (e: Exception) {
            Log.e(TAG, "컨트롤러 정리 실패", e)
        }
        super.onDestroy()
        Log.d(TAG, "LoadingActivity 종료")
    }
}
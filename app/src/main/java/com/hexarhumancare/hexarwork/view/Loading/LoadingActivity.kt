package com.hexarhumancare.hexarwork.view.Loading

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.Loading.LoadingController
import com.hexarhumancare.hexarwork.utils.SessionNavigator
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class LoadingActivity : ComponentActivity() {

    private val TAG = "LoadingActivity"
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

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
            
            // 서버 상태 확인 후 로딩 시작 (비활성화)
            // checkServerStatus()
            startLoading() // 바로 로딩 시작
            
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

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        Log.d(TAG, "onNewIntent 호출 - 앱이 다시 포그라운드로 돌아옴")
        // singleTop 모드에서 이미 존재하는 Activity로 Intent가 전달될 때 호출됨
        // SessionNavigator gate 리셋 후 로딩 다시 시작
        SessionNavigator.resetGate()
        if (::loadingController.isInitialized) {
            loadingController.cleanup()
        }
        initializeController()
        startLoading()
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume 호출")
        // 앱이 백그라운드에서 포그라운드로 돌아올 때도 체크
        // 단, 이미 로딩이 진행 중이면 다시 시작하지 않음
    }

    private fun checkServerStatus() {
        lifecycleScope.launch(Dispatchers.IO) {
            val mainServerOk = checkServer("http://211.188.57.171:5000")
            val predictionServerOk = checkServer("http://211.188.57.171:6000")
            
            withContext(Dispatchers.Main) {
                if (mainServerOk && predictionServerOk) {
                    // 서버 정상 → 로딩 시작
                    startLoading()
                } else {
                    // 서버 오류 → 다이얼로그 표시
                    showServerErrorDialog()
                }
            }
        }
    }

    private suspend fun checkServer(url: String): Boolean {
        return try {
            val request = Request.Builder()
                .url(url)
                .build()
            
            val response = client.newCall(request).execute()
            response.isSuccessful && response.code == 200
        } catch (e: Exception) {
            Log.e(TAG, "서버 연결 실패: $url", e)
            false
        }
    }

    private fun showServerErrorDialog() {
        runOnUiThread {
            AlertDialog.Builder(this)
                .setTitle("서버 연결 오류")
                .setMessage("서버와 연결할 수 없습니다. 앱을 종료합니다.")
                .setPositiveButton("확인") { dialog, _ ->
                    dialog.dismiss()
                    finishAffinity() // 앱 완전 종료
                }
                .setCancelable(false)
                .show()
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
                    Log.d(TAG, "로딩 완료 - 자동 로그인 체크 완료")
                    // SessionNavigator가 이미 LoginActivity를 시작했으므로
                    // 약간의 지연 후 finish하여 LoginActivity가 제대로 표시되도록 함
                    Handler(Looper.getMainLooper()).postDelayed({
                        finish()
                    }, 300)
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
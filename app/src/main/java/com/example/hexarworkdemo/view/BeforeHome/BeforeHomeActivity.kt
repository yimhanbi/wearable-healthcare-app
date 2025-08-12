package com.example.hexarworkdemo.view.BeforeHome

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.BeforeHome.BeforeHomeController
import com.example.hexarworkdemo.view.UserScreen.UserProfileActivity
import kotlinx.coroutines.*

class BeforeHomeActivity : ComponentActivity() {

    private val TAG = "BeforeHomeActivity"

    private lateinit var ivQrScan: ImageView
    private lateinit var tvHexarHumancare: TextView
    private lateinit var btnUserProfile: com.google.android.material.button.MaterialButton
    private lateinit var beforeHomeController: BeforeHomeController
    
    // 데이터 수집 상태 표시용 UI
    private lateinit var tvDataStatus: TextView
    private lateinit var tvDataCount: TextView
    
    // UI 업데이트를 위한 코루틴
    private val uiUpdateJob = Job()
    private val uiUpdateScope = CoroutineScope(Dispatchers.Main + uiUpdateJob)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            setContentView(R.layout.activity_before_home)
            Log.d(TAG, "BeforeHomeActivity 시작")
            
            initializeViews()
            initializeController()
            setupClickListeners()
            startUIUpdates()
            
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
    
    private fun initializeViews() {
        try {
            ivQrScan = findViewById(R.id.iv_qr_scan_card)
            tvHexarHumancare = findViewById(R.id.tv_hexar_humancare)
            btnUserProfile = findViewById(R.id.btn_user_profile)
            
            // 데이터 수집 상태 표시용 TextView들
            tvDataStatus = findViewById(R.id.tv_data_status)
            tvDataCount = findViewById(R.id.tv_data_count)
            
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
                Log.d(TAG, BeforeHomeController.MSG_HEXAR_HUMANCARE_CLICKED)
                beforeHomeController.handleHexarHumancareClick()
                // 버튼 텍스트 업데이트
                updateHexarHumancareButton()
            }

            btnUserProfile.setOnClickListener {
                Log.d(TAG, "사용자 프로필 버튼 클릭")
                val intent = Intent(this, UserProfileActivity::class.java)
                startActivity(intent)
            }
            
            Log.d(TAG, "클릭 리스너 설정 완료")
        } catch (e: Exception) {
            Log.e(TAG, "클릭 리스너 설정 실패", e)
        }
    }
    
    /**
     * Hexar Humancare 버튼 텍스트 업데이트
     */
    private fun updateHexarHumancareButton() {
        try {
            val isCollecting = beforeHomeController.isDataCollecting()
            if (isCollecting) {
                tvHexarHumancare.text = "Hexar Humancare (수집 중단)"
                tvHexarHumancare.setTextColor(getColor(R.color.hexar_blue))
            } else {
                tvHexarHumancare.text = "Hexar Humancare (수집 시작)"
                tvHexarHumancare.setTextColor(getColor(R.color.text_black))
            }
        } catch (e: Exception) {
            Log.e(TAG, "버튼 텍스트 업데이트 실패", e)
        }
    }
    
    /**
     * UI 업데이트 시작
     */
    private fun startUIUpdates() {
        uiUpdateScope.launch {
            while (isActive) {
                try {
                    updateDataStatus()
                    delay(1000) // 1초마다 업데이트
                } catch (e: Exception) {
                    Log.e(TAG, "UI 업데이트 실패", e)
                }
            }
        }
    }
    
    /**
     * 데이터 수집 상태 업데이트
     */
    private fun updateDataStatus() {
        try {
            val isCollecting = beforeHomeController.isDataCollecting()
            val dataCount = beforeHomeController.getCollectedDataCount()
            
            if (isCollecting) {
                tvDataStatus.text = "📊 센서 데이터 수집 중..."
                tvDataStatus.setTextColor(getColor(R.color.hexar_blue))
                tvDataStatus.visibility = View.VISIBLE
                
                tvDataCount.text = "수집된 데이터: ${dataCount}개"
                tvDataCount.visibility = View.VISIBLE
                
            } else {
                if (dataCount > 0) {
                    tvDataStatus.text = "✅ 센서 데이터 수집 완료"
                    tvDataStatus.setTextColor(getColor(R.color.hexar_brand))
                    tvDataStatus.visibility = View.VISIBLE
                    
                    tvDataCount.text = "총 수집된 데이터: ${dataCount}개"
                    tvDataCount.visibility = View.VISIBLE
                } else {
                    tvDataStatus.text = "⏸️ 센서 데이터 수집 대기"
                    tvDataStatus.setTextColor(getColor(R.color.text_gray))
                    tvDataStatus.visibility = View.VISIBLE
                    
                    tvDataCount.text = "Hexar Humancare 버튼을 클릭하여 수집을 시작하세요"
                    tvDataCount.visibility = View.VISIBLE
                }
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "데이터 상태 업데이트 실패", e)
        }
    }
    
    /**
     * 워치에서 센서 데이터 수신 시 호출
     * 외부에서 데이터를 받아올 때 사용
     */
    fun onSensorDataReceivedFromWatch(sensorData: com.example.hexarworkdemo.model.SensorData) {
        try {
            beforeHomeController.addSensorDataFromWatch(sensorData)
            Log.i(TAG, "워치에서 센서 데이터 수신 완료")
        } catch (e: Exception) {
            Log.e(TAG, "워치 센서 데이터 처리 실패", e)
        }
    }
    
    /**
     * 워치에서 센서 데이터 목록 수신 시 호출
     */
    fun onSensorDataListReceivedFromWatch(sensorDataList: List<com.example.hexarworkdemo.model.SensorData>) {
        try {
            beforeHomeController.addSensorDataListFromWatch(sensorDataList)
            Log.i(TAG, "워치에서 센서 데이터 목록 수신 완료: ${sensorDataList.size}개")
        } catch (e: Exception) {
            Log.e(TAG, "워치 센서 데이터 목록 처리 실패", e)
        }
    }

    override fun onDestroy() {
        try {
            // UI 업데이트 중단
            uiUpdateJob.cancel()
            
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
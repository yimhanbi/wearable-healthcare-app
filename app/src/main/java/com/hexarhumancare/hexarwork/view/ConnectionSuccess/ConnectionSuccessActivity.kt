package com.hexarhumancare.hexarwork.view.ConnectionSuccess

import android.app.AlertDialog
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.ConnectionSuccess.ConnectionSuccessController

class ConnectionSuccessActivity : ComponentActivity() {

    private val TAG = "ConnectionSuccessActivity"


    private val connectionSuccessController by lazy {
        ConnectionSuccessController(this)
    }

    private val tvDeviceLabel by lazy {
        findViewById<TextView>(R.id.tv_device_label)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connection_success)

        Log.d(TAG, "ConnectionSuccessActivity 시작")

        initializeViews()
        startSuccessDisplay()
    }

    private fun initializeViews() {
        Log.d(TAG, "뷰 초기화 완료")
    }


    private fun startSuccessDisplay() {
        // 기기 정보 설정
        setupDeviceInfo()

        // 성공 다이얼로그 표시
        showSuccessDialog()
    }

    private fun setupDeviceInfo() {
        // 연결된 기기 정보 설정
        val deviceName = intent.getStringExtra("DEVICE_INFO") ?: "LAB-4856"
        
        // lazy로 초기화된 TextView 사용
        tvDeviceLabel.text = getString(R.string.connection_success_device_label, deviceName)
        
        Log.d(TAG, "연결 완료 화면 표시: device=$deviceName")
    }

    private fun showSuccessDialog() {
        AlertDialog.Builder(this)
            .setTitle("연동 완료")
            .setMessage("성공적으로 연동되었습니다")
            .setPositiveButton("확인") { dialog, _ ->
                dialog.dismiss()
                Log.d(TAG, "성공 다이얼로그 확인 클릭 - 홈화면으로 이동")
                navigateToHome()
            }
            .setCancelable(false) // 뒤로가기로 닫기 방지
            .show()
    }

    private fun navigateToHome() {
        // 홈화면으로 이동
        connectionSuccessController.navigateToHome()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        connectionSuccessController.cleanup()
        Log.d(TAG, "ConnectionSuccessActivity 종료")
    }
}
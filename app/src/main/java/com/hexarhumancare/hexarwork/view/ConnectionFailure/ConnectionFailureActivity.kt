package com.hexarhumancare.hexarwork.view.ConnectionFailure

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.ConnectionFailure.ConnectionFailureController
import com.hexarhumancare.hexarwork.view.Connection.ConnectionActivity

class ConnectionFailureActivity : ComponentActivity() {

    private val TAG = "QRScanFailureActivity"

    private lateinit var btnRetry: Button
    private lateinit var controller: ConnectionFailureController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connection_failure)

        Log.d(TAG, "QRScanFailureActivity 시작")

        btnRetry = findViewById(R.id.btn_retry_connection)
        controller = ConnectionFailureController(this)

        btnRetry.setOnClickListener {
            Log.d(TAG, "다시 연결하기 버튼 클릭")
            // 연결 화면으로 이동 (QR 코드 정보 전달)
            val intent = Intent(this, ConnectionActivity::class.java).apply {
                putExtra("QR_CODE", intent.getStringExtra("QR_CODE"))
                putExtra("DEVICE_INFO", "재연결 시도")
            }
            startActivity(intent)
            finish()
        }
    }
}

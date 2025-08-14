package com.example.hexarworkdemo.view.QRScanFailure

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.QRScanFailure.QRScanFailureController
import com.example.hexarworkdemo.view.Connection.ConnectionActivity

class QRScanFailureActivity : ComponentActivity() {

    private val TAG = "QRScanFailureActivity"

    private lateinit var btnRetry: Button
    private lateinit var controller: QRScanFailureController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_qr_scan_failure)

        Log.d(TAG, "QRScanFailureActivity 시작")

        btnRetry = findViewById(R.id.btn_retry_connection)
        controller = QRScanFailureController(this)

        btnRetry.setOnClickListener {
            Log.d(TAG, "다시 연결하기 버튼 클릭")
            // 연결 화면으로 이동
            val intent = Intent(this, ConnectionActivity::class.java)
            startActivity(intent)
            finish()
        }
    }
}

package com.example.hexarworkdemo.view.ConnectionFailure

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.ConnectionFailure.ConnectionFailureController
import com.example.hexarworkdemo.view.Connection.ConnectionActivity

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
            // 연결 화면으로 이동
            val intent = Intent(this, ConnectionActivity::class.java)
            startActivity(intent)
            finish()
        }
    }
}

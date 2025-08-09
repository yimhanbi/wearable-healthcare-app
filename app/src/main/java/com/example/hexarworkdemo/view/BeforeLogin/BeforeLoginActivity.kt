package com.example.hexarworkdemo.view.BeforeLogin

import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.BeforeLogin.BeforeLoginController

class BeforeLoginActivity : ComponentActivity() {

    private val TAG = "BeforeLoginActivity"
    private lateinit var btnLogin: Button
    
    private lateinit var beforeLoginController: BeforeLoginController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_before_login)

        Log.d(TAG, "BeforeLoginActivity 시작")
        
        initializeViews()
        initializeController()
        setupClickListeners()
    }

    private fun initializeViews() {
        btnLogin = findViewById(R.id.btn_login)
        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun initializeController() {
        beforeLoginController = BeforeLoginController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, BeforeLoginController.MSG_LOGIN_BUTTON_CLICKED)
            beforeLoginController.handleLogin()
        }
    }

    override fun onBackPressed() {
        super.onBackPressed()
        Log.d(TAG, BeforeLoginController.MSG_BACK_PRESSED)
        beforeLoginController.handleBackPressed()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "BeforeLoginActivity 종료")
    }
} 
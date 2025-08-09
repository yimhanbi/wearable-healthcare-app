package com.example.hexarworkdemo.view.Login

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.Login.LoginController

class LoginActivity : ComponentActivity() {

    private val TAG = "LoginActivity"
    private lateinit var btnLogin: Button
    private lateinit var btnSignup: Button
    private lateinit var tvAppName: TextView
    private lateinit var tvSubtitleLine1: TextView
    private lateinit var tvSubtitleLine2: TextView
    private lateinit var tvSubtitleLine3: TextView
    
    private lateinit var loginController: LoginController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        Log.d(TAG, "LoginActivity 시작")

        initializeViews()
        initializeController()
        setupClickListeners()
    }

    private fun initializeViews() {
        btnLogin = findViewById(R.id.btn_login)
        btnSignup = findViewById(R.id.btn_signup)

        // 텍스트 뷰 초기화
        tvAppName = findViewById(R.id.tv_app_name2)
        tvSubtitleLine1 = findViewById(R.id.tv_subtitle_line1)
        tvSubtitleLine2 = findViewById(R.id.tv_subtitle_line2)
        tvSubtitleLine3 = findViewById(R.id.tv_subtitle_line3)

        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun initializeController() {
        loginController = LoginController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, LoginController.MSG_LOGIN_BUTTON_CLICKED)
            loginController.handleLogin()
        }

        btnSignup.setOnClickListener {
            Log.d(TAG, LoginController.MSG_SIGNUP_BUTTON_CLICKED)
            loginController.handleSignup()
        }

        Log.d(TAG, "클릭 리스너 설정 완료")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "LoginActivity 종료")
    }
}
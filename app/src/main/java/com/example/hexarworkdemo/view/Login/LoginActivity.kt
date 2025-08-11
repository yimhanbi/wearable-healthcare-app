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

    // lazy 초기화로 뷰들을 선언
    private val btnLogin: Button by lazy { findViewById(R.id.btn_login) }
    private val btnSignup: Button by lazy { findViewById(R.id.btn_signup) }
    private val tvAppName: TextView by lazy { findViewById(R.id.tv_app_name2) }
    private val tvSubtitleLine1: TextView by lazy { findViewById(R.id.tv_subtitle_line1) }
    private val tvSubtitleLine2: TextView by lazy { findViewById(R.id.tv_subtitle_line2) }
    private val tvSubtitleLine3: TextView by lazy { findViewById(R.id.tv_subtitle_line3) }

    private val loginController: LoginController by lazy { LoginController(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        Log.d(TAG, "LoginActivity 시작")
        setupClickListeners()
        Log.d(TAG, "초기화 완료")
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
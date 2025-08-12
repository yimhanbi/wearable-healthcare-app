package com.example.hexarworkdemo.view.Login

import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.Login.LoginController

class LoginActivity : ComponentActivity() {

    private val TAG = "LoginActivity"
    private lateinit var btnLogin: Button
    private lateinit var btnSignup: Button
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
        Log.d(TAG, "뷰 초기화 완료")
    }

    private fun initializeController() {
        loginController = LoginController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, "로그인 버튼 클릭")
            loginController.handleLogin()
        }

        btnSignup.setOnClickListener {
            Log.d(TAG, "계정만들기 버튼 클릭")
            loginController.handleSignup()
        }

        Log.d(TAG, "클릭 리스너 설정 완료")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "LoginActivity 종료")
    }
}
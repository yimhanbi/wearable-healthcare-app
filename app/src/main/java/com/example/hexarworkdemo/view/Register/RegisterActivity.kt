package com.example.hexarworkdemo.view.Register

import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.Register.RegisterController

class RegisterActivity : ComponentActivity() {

    private val TAG = "RegisterActivity"
    private lateinit var btnLogin: Button
    private lateinit var btnBack: Button
    
    private lateinit var registerController: RegisterController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        Log.d(TAG, "RegisterActivity 시작")
        
        initializeViews()
        initializeController()
        setupClickListeners()
        setupBackPressHandler()
    }

    private fun initializeViews() {
        btnLogin = findViewById(R.id.btn_login)
        btnBack = findViewById(R.id.btn_back)
        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun initializeController() {
        registerController = RegisterController(this)
        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, RegisterController.MSG_LOGIN_BUTTON_CLICKED)
            registerController.handleLogin()
        }
        
        btnBack.setOnClickListener {
            Log.d(TAG, RegisterController.MSG_BACK_PRESSED)
            registerController.handleBackPressed()
        }
    }

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Log.d(TAG, RegisterController.MSG_BACK_PRESSED)
                registerController.handleBackPressed()
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "RegisterActivity 종료")
    }
}

package com.example.hexarworkdemo.view.Register

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.Register.RegisterController

class RegisterActivity : ComponentActivity() {

    private val TAG = "RegisterActivity"
    private lateinit var btnLogin: Button
    private lateinit var tvSignup: TextView
    private lateinit var tvFindId: TextView
    private lateinit var tvFindPassword: TextView
    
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
        tvSignup = findViewById(R.id.tv_signup)
        tvFindId = findViewById(R.id.tv_find_id)
        tvFindPassword = findViewById(R.id.tv_find_password)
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
        
        // 하단 액션 링크들에 클릭 리스너 추가
        tvSignup.setOnClickListener {
            Log.d(TAG, "회원가입 링크 클릭")
            Toast.makeText(this, "회원가입 기능 구현 예정입니다", Toast.LENGTH_SHORT).show()
        }
        
        tvFindId.setOnClickListener {
            Log.d(TAG, "아이디 찾기 링크 클릭")
            Toast.makeText(this, "아이디 찾기 기능 구현 예정입니다", Toast.LENGTH_SHORT).show()
        }
        
        tvFindPassword.setOnClickListener {
            Log.d(TAG, "비밀번호 찾기 링크 클릭")
            Toast.makeText(this, "비밀번호 찾기 기능 구현 예정입니다", Toast.LENGTH_SHORT).show()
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

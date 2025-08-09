package com.example.wear.view

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.example.wear.R
import com.example.wear.WearMainActivity

class LoginActivity : ComponentActivity() {
    
    private val TAG = "LoginActivity"
    private lateinit var btnLogin: Button
    private lateinit var btnSignup: Button
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        
        Log.d(TAG, "LoginActivity 시작")
        
        initializeViews()
        setupClickListeners()
    }
    
    private fun initializeViews() {
        btnLogin = findViewById(R.id.btn_login)
        btnSignup = findViewById(R.id.btn_signup)
        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, "로그인 버튼 클릭")
            handleLogin()
        }
        
        btnSignup.setOnClickListener {
            Log.d(TAG, "계정만들기 버튼 클릭")
            handleSignup()
        }
        
        Log.d(TAG, "클릭 리스너 설정 완료")
    }
    
    private fun handleLogin() {
        // TODO: 실제 로그인 로직 구현
        Log.d(TAG, "로그인 처리 시작")
        Toast.makeText(this, "로그인 기능은 추후 구현 예정입니다", Toast.LENGTH_SHORT).show()
        
        // 임시로 메인 화면으로 이동
        navigateToMain()
    }
    
    private fun handleSignup() {
        // TODO: 실제 회원가입 로직 구현
        Log.d(TAG, "회원가입 처리 시작")
        Toast.makeText(this, "회원가입 기능은 추후 구현 예정입니다", Toast.LENGTH_SHORT).show()
        
        // 임시로 메인 화면으로 이동
        navigateToMain()
    }
    
    private fun navigateToMain() {
        Log.d(TAG, "메인 화면으로 이동")
        val intent = Intent(this, WearMainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "LoginActivity 종료")
    }
} 
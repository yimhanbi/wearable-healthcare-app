package com.hexarhumancare.hexarwork.view.Login

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.Login.LoginController
import com.hexarhumancare.hexarwork.view.TermsAgree.TermsAgreementActivity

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
            Log.d(TAG, "로그인 버튼 클릭됨 - LoginController.handleLogin() 호출 시작")
            try {
                // 버튼 중복 클릭 방지
                btnLogin.isEnabled = false
                btnSignup.isEnabled = false
                
                loginController.handleLogin()
                Log.d(TAG, "LoginController.handleLogin() 호출 완료")
                
                // 1초 후 버튼 다시 활성화
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    btnLogin.isEnabled = true
                    btnSignup.isEnabled = true
                }, 1000)
                
            } catch (e: Exception) {
                Log.e(TAG, "로그인 버튼 클릭 처리 중 오류 발생", e)
                e.printStackTrace()
                
                // 오류 발생 시 버튼 다시 활성화
                btnLogin.isEnabled = true
                btnSignup.isEnabled = true
            }
        }

        btnSignup.setOnClickListener {
            Log.d(TAG, "계정만들기 버튼 클릭됨 - TermsAgreementActivity로 이동")
            val intent = Intent(this, TermsAgreementActivity::class.java)
            startActivity(intent)
        }

        Log.d(TAG, "클릭 리스너 설정 완료")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "LoginActivity 종료")
    }
}
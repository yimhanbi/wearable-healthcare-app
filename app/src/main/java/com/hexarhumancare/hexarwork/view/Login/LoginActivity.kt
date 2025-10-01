package com.hexarhumancare.hexarwork.view.Login

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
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

        // LoginActivity는 단순 랜딩 페이지 - 실제 로그인 폼은 RegisterActivity에서 처리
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
            Log.d(TAG, "계정만들기 버튼 클릭됨 - 기능 구현 중 안내 표시")

            AlertDialog.Builder(this)
                .setTitle("안내")
                .setMessage("기능 구현중입니다.")
                .setPositiveButton("확인") { dialog, _ ->
                    dialog.dismiss() //확인 버튼 누르면 다이얼로그 닫힘
                }
                .show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "LoginActivity 종료")
    }
}
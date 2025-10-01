package com.hexarhumancare.hexarwork.view.Register

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.UserScreen.AuthController
import com.hexarhumancare.hexarwork.controller.UserScreen.AuthControllerImpl
import com.hexarhumancare.hexarwork.model.auth.AuthModelImpl
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.UserScreen.AuthView

class RegisterActivity : ComponentActivity(), AuthView {

    // 뷰 요소 초기화
    private val TAG = "RegisterActivity"
    private lateinit var btnLogin: Button
    private lateinit var etId: EditText
    private lateinit var etPassword: EditText
    private lateinit var tvSignup: TextView
    private lateinit var tvFindId: TextView
    private lateinit var tvFindPassword: TextView


    private lateinit var authController: AuthController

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
        etId = findViewById(R.id.et_id)
        etPassword = findViewById(R.id.et_password)
        tvSignup = findViewById(R.id.tv_signup)
        tvFindId = findViewById(R.id.tv_find_id)
        tvFindPassword = findViewById(R.id.tv_find_password)

        Log.d(TAG, "뷰 초기화 완료")
    }

    private fun initializeController() {
        val tokenManager = SharedPreferencesTokenManager(this)
        val apiService = NetworkUtils.getHexarWorkApiService()
        val authModel = AuthModelImpl(apiService)
        authController = AuthControllerImpl(this, authModel, tokenManager)

        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    //버튼 및 클릭 리스너 
    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, "로그인 버튼 클릭")
            val phone = etId.text?.toString()?.trim() ?: ""
            val password = etPassword.text?.toString()?.trim() ?: ""
            authController.authenticate(phone, password)
        }

        tvSignup.setOnClickListener {
            Log.d(TAG, "회원가입 링크 클릭")
            showAlertDialog("안내", "회원가입 기능 구현 중입니다")
        }

        tvFindId.setOnClickListener {
            Log.d(TAG, "아이디 찾기 링크 클릭")
            showAlertDialog("안내", "아이디 찾기 기능 구현 중입니다")
        }

        tvFindPassword.setOnClickListener {
            Log.d(TAG, "비밀번호 찾기 링크 클릭")
            showAlertDialog("안내", "비밀번호 찾기 기능 구현 중입니다")
        }
    }

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Log.d(TAG, "뒤로가기 버튼 클릭")
                finish()
            }
        })
    }



    override fun showLoading() {
        btnLogin.isEnabled = false
        btnLogin.text = "로그인 중..."
    }

    override fun hideLoading() {
        btnLogin.isEnabled = true
        btnLogin.text = "로그인"
    }

    override fun showValidationErrors(errors: List<String>) {
        AlertDialog.Builder(this)
            .setTitle("입력 오류")
            .setMessage(errors.joinToString("\n"))
            .setPositiveButton("확인") { dialog, _ -> dialog.dismiss() }
            .setCancelable(false)
            .show()
        Log.w(TAG, "검증 오류: ${errors.joinToString()}")
    }

    override fun showAuthSuccess() {
        Log.d(TAG, "로그인 성공")
    }

    override fun showAuthError(message: String) {
        AlertDialog.Builder(this)
            .setTitle("오류")
            .setMessage(message)
            .setPositiveButton("확인") { dialog, _ -> dialog.dismiss() }
            .setCancelable(false)
            .show()
        Log.e(TAG, "로그인 실패: $message")
    }

    private fun showAlertDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("확인") { dialog, _ -> dialog.dismiss() }
            .setCancelable(false)
            .show()
    }

    override fun navigateToAfterHome() {
        // 요구사항: 로그인 성공 시 BeforeHome 화면으로 이동
        val intent = Intent(this, BeforeHomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun clearErrors() {
    }

    override fun onDestroy() {
        super.onDestroy()
        authController.onDestroy()
        Log.d(TAG, "RegisterActivity 종료")
    }
}
package com.hexarhumancare.hexarwork.view.Register

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import android.widget.CheckBox
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.UserScreen.AuthController
import com.hexarhumancare.hexarwork.controller.UserScreen.AuthControllerImpl
import com.hexarhumancare.hexarwork.model.auth.AuthModelImpl
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.view.BeforeHome.BeforeHomeActivity
import com.hexarhumancare.hexarwork.view.UserScreen.AuthView

class RegisterActivity : ComponentActivity(), AuthView {

    private val TAG = "RegisterActivity"
    private lateinit var btnLogin: Button
    private lateinit var etId: EditText
    private lateinit var etPassword: EditText
    private lateinit var tvSignup: TextView
    private lateinit var tvFindId: TextView
    private lateinit var tvFindPassword: TextView
    private lateinit var cbAutoLogin: CheckBox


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
        cbAutoLogin = findViewById(R.id.cb_auto_login)

        Log.d(TAG, "뷰 초기화 완료")
    }

    private fun initializeController() {
        val tokenManager = SharedPreferencesTokenManager(this)
        val apiService = NetworkUtils.getHexarWorkApiService()
        val authModel = AuthModelImpl(apiService)
        authController = AuthControllerImpl(this, authModel, tokenManager)

        Log.d(TAG, "컨트롤러 초기화 완료")
    }

    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            Log.d(TAG, "로그인 버튼 클릭")
            val phone = etId.text?.toString()?.trim() ?: ""
            val password = etPassword.text?.toString()?.trim() ?: ""
            authController.authenticate(phone, password)
        }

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

        // 체크박스 상태 변경 시 저장/해제만 처리 (실제 저장은 로그인 성공 시 최종 반영)
        cbAutoLogin.setOnCheckedChangeListener { _, isChecked ->
            Log.d(TAG, "자동 로그인 체크 상태: $isChecked")
            if (!isChecked) {
                val sp = getSharedPreferences("auto_login_prefs", MODE_PRIVATE)
                sp.edit().clear().apply()
                Log.i(TAG, "자동 로그인 정보 초기화")
            }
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
        Toast.makeText(this, errors.joinToString("\n"), Toast.LENGTH_LONG).show()
        Log.w(TAG, "검증 오류: ${errors.joinToString()}")
    }

    override fun showAuthSuccess() {
        Toast.makeText(this, "로그인 성공!", Toast.LENGTH_SHORT).show()
        Log.d(TAG, "로그인 성공")

        // 자동 로그인 저장: 체크된 경우 마지막 로그인 자격증명 + refresh token 보관
        if (cbAutoLogin.isChecked) {
            val lastId = etId.text?.toString()?.trim()
            val lastPw = etPassword.text?.toString()?.trim()
            val refresh = SharedPreferencesTokenManager(this).getRefreshToken()
            val sp = getSharedPreferences("auto_login_prefs", MODE_PRIVATE)
            sp.edit()
                .putString("id", lastId)
                .putString("pw", lastPw)
                .putString("refresh_token", refresh)
                .apply()
            Log.i(TAG, "자동 로그인 저장: id=$lastId, rt=${refresh?.let { it.take(6)+"..." } ?: "null"}")
        }
    }

    override fun showAuthError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        Log.e(TAG, "로그인 실패: $message")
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

    override fun onStart() {
        super.onStart()
        // 저장된 자동 로그인 정보가 있으면 필드 프리필 및 체크박스 활성화
        val sp = getSharedPreferences("auto_login_prefs", MODE_PRIVATE)
        val savedId = sp.getString("id", null)
        val savedPw = sp.getString("pw", null)
        if (!savedId.isNullOrBlank() && !savedPw.isNullOrBlank()) {
            etId.setText(savedId)
            etPassword.setText(savedPw)
            cbAutoLogin.isChecked = true
            Log.d(TAG, "저장된 자격증명 프리필 완료(id=${savedId})")
        }
    }
}
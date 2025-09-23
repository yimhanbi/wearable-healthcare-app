package com.hexarhumancare.hexarwork.view.Register

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.CheckBox
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.UserScreen.AuthController
import com.hexarhumancare.hexarwork.controller.UserScreen.AuthControllerImpl
import com.hexarhumancare.hexarwork.model.auth.AuthModelImpl
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.AutoLoginPrefs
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

        // 자동 로그인 체크 - 저장된 자격증명이 있으면 자동 로그인 시도
        checkAutoLogin()

        // 체크박스 토글 시 플래그/저장 상태 동기화
        cbAutoLogin.setOnCheckedChangeListener { _, isChecked ->
            AutoLoginPrefs.setEnabled(this, isChecked)
            if (!isChecked) {
                clearAutoLoginData()
                Log.i(TAG, "자동 로그인 해제 - 저장된 자격증명 삭제")
            }
        }
    }

    /**
     * 자동 로그인 체크 - 저장된 자격증명이 있으면 필드에만 프리필
     */
    private fun checkAutoLogin() {
        try {
            val sharedPreferences = getSharedPreferences("auto_login_prefs", MODE_PRIVATE)
            val savedId = sharedPreferences.getString("id", null)
            val savedPw = sharedPreferences.getString("pw", null)
            
            Log.d(TAG, "자동 로그인 체크: id=${savedId}, pw_null=${savedPw.isNullOrBlank()}")
            
            if (!savedId.isNullOrBlank() && !savedPw.isNullOrBlank()) {
                // 저장된 자격증명이 있으면 필드에 프리필만
                Log.d(TAG, "저장된 자격증명 발견 - 필드 프리필")
                cbAutoLogin.isChecked = true
                AutoLoginPrefs.setEnabled(this, true)
                
                // 필드에 자격증명 프리필
                etId.setText(savedId)
                etPassword.setText(savedPw)
                Log.d(TAG, "자격증명 프리필 완료: id=$savedId")
            } else {
                // 저장된 자격증명이 없으면 체크박스 상태만 설정
                val isAutoLoginEnabled = AutoLoginPrefs.isEnabled(this)
                cbAutoLogin.isChecked = isAutoLoginEnabled
                Log.d(TAG, "저장된 자격증명 없음 - 체크박스 상태만 설정: $isAutoLoginEnabled")
            }
        } catch (e: Exception) {
            Log.w(TAG, "자동 로그인 체크 실패: ${e.message}")
        }
    }


    /**
     * 자동 로그인 데이터 삭제
     */
    private fun clearAutoLoginData() {
        try {
            val sharedPreferences = getSharedPreferences("auto_login_prefs", MODE_PRIVATE)
            val editor = sharedPreferences.edit()
            editor.remove("id")
            editor.remove("pw")
            editor.remove("refresh_token")
            editor.apply()
            Log.d(TAG, "자동 로그인 데이터 삭제 완료")
        } catch (e: Exception) {
            Log.w(TAG, "자동 로그인 데이터 삭제 실패: ${e.message}")
        }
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
            AlertDialog.Builder(this)
                .setTitle("안내")
                .setMessage("기능 구현 중입니다")
                .setPositiveButton("확인") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }

        tvFindId.setOnClickListener {
            Log.d(TAG, "아이디 찾기 링크 클릭")
            AlertDialog.Builder(this)
                .setTitle("안내")
                .setMessage("기능 구현 중입니다")
                .setPositiveButton("확인") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()

        }

        tvFindPassword.setOnClickListener {
            Log.d(TAG, "비밀번호 찾기 링크 클릭")
            AlertDialog.Builder(this)
                .setTitle("안내")
                .setMessage("기능 구현 중입니다")
                .setPositiveButton("확인") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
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
        saveCredentialsIfEnabled()
        Toast.makeText(this, "로그인 성공!", Toast.LENGTH_SHORT).show()
        Log.d(TAG, "로그인 성공")
    }

    override fun showAuthError(message: String) {
        AlertDialog.Builder(this)
            .setTitle("안내")
            .setMessage(message)
            .setPositiveButton("확인") { dialog, _ ->
                dialog.dismiss()
            }
            .show()

        Log.e(TAG, "로그인 실패: $message")
    }

    override fun navigateToAfterHome() {
        saveCredentialsIfEnabled()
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

    /**
     * 자동 로그인 자격증명 저장
     */
    private fun saveCredentialsIfEnabled() {
        try {
            if (cbAutoLogin.isChecked) {
                val lastId = etId.text?.toString()?.trim()
                val lastPw = etPassword.text?.toString()?.trim()
                val refresh = SharedPreferencesTokenManager(this).getRefreshToken()
                
                val sharedPreferences = getSharedPreferences("auto_login_prefs", MODE_PRIVATE)
                val editor = sharedPreferences.edit()
                
                editor.putString("id", lastId)
                editor.putString("pw", lastPw)
                editor.putString("refresh_token", refresh)
                editor.apply()
                
                Log.i(TAG, "자동 로그인 저장 완료: id=$lastId, rt=${refresh?.let { it.take(6)+"..." } ?: "null"}")
            } else {
                Log.d(TAG, "자동 로그인 체크박스 비활성화 - 저장 생략")
            }
        } catch (e: Exception) {
            Log.w(TAG, "자동 로그인 저장 실패: ${e.message}")
        }
    }
}
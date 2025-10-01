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
import com.hexarhumancare.hexarwork.utils.AutoLoginPrefs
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
        
        // 자동로그인 설정 시 저장된 자격정보로 필드 자동 채우기
        loadSavedCredentials()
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

        // 자동로그인 체크박스 상태 저장 (자격정보는 로그인 성공 시에만 저장)
        try {
            val cb = findViewById<android.widget.CheckBox>(R.id.cb_auto_login)
            cb.setOnCheckedChangeListener { _, isChecked ->
                AutoLoginPrefs.setEnabled(this, isChecked)
                Log.d(TAG, "자동로그인 체크박스 상태 변경: $isChecked")
            }
        } catch (e: Exception) {
            Log.w(TAG, "자동로그인 체크박스 초기화 실패: ${e.message}")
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
        
        // 자동로그인이 체크되어 있으면 자격정보 저장
        try {
            val cb = findViewById<android.widget.CheckBox>(R.id.cb_auto_login)
            if (cb.isChecked) {
                val id = etId.text?.toString()?.trim().orEmpty()
                val pw = etPassword.text?.toString()?.trim().orEmpty()
                if (id.isNotEmpty() && pw.isNotEmpty()) {
                    AutoLoginPrefs.saveCredentials(this, id, pw)
                    Log.d(TAG, "자동로그인 설정 - 자격정보 저장 완료")
                }
            } else {
                // 자동로그인이 체크되지 않았으면 저장된 자격정보 삭제
                AutoLoginPrefs.clearAutoLoginData(this)
                Log.d(TAG, "자동로그인 미설정 - 저장된 자격정보 삭제")
            }
        } catch (e: Exception) {
            Log.w(TAG, "자격정보 저장/삭제 실패: ${e.message}")
        }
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

    /**
     * 자동로그인 설정 시 저장된 자격정보로 필드 자동 채우기
     */
    private fun loadSavedCredentials() {
        try {
            Log.d(TAG, "저장된 자격정보 로드 시작")
            val isAutoLoginEnabled = AutoLoginPrefs.isEnabled(this)
            Log.d(TAG, "자동로그인 설정 상태: $isAutoLoginEnabled")
            
            // 자동로그인 체크박스 상태 설정
            val cb = findViewById<android.widget.CheckBox>(R.id.cb_auto_login)
            cb.isChecked = isAutoLoginEnabled
            Log.d(TAG, "자동로그인 체크박스 상태 설정: $isAutoLoginEnabled")
            
            if (isAutoLoginEnabled) {
                val savedId = AutoLoginPrefs.getSavedId(this)
                val savedPw = AutoLoginPrefs.getSavedPassword(this)
                Log.d(TAG, "저장된 자격정보 - ID: $savedId, PW: ${if (savedPw.isNullOrEmpty()) "없음" else "있음"}")
                
                if (!savedId.isNullOrEmpty()) {
                    etId.setText(savedId)
                    Log.d(TAG, "ID 필드 자동 채움 완료: $savedId")
                }
                if (!savedPw.isNullOrEmpty()) {
                    etPassword.setText(savedPw)
                    Log.d(TAG, "비밀번호 필드 자동 채움 완료")
                }
                Log.d(TAG, "자동로그인 설정 감지 - 입력 필드 자동 채움 완료")
            } else {
                Log.d(TAG, "자동로그인 설정이 비활성화되어 있음")
            }
        } catch (e: Exception) {
            Log.w(TAG, "자격정보 로드 실패: ${e.message}")
            e.printStackTrace()
        }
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
package com.example.hexarworkdemo.view.UserScreen

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.UserScreen.UserProfileController
import com.example.hexarworkdemo.controller.UserScreen.UserProfileControllerImpl
import com.example.hexarworkdemo.model.HexarWorkApiService
import com.example.hexarworkdemo.model.User
import com.example.hexarworkdemo.model.UserModelImpl
import com.example.hexarworkdemo.utils.MockApiService
import com.example.hexarworkdemo.utils.SharedPreferencesTokenManager
import com.example.hexarworkdemo.view.Login.LoginActivity
import com.example.hexarworkdemo.view.QRScan.QRScanActivity

/**
 * 사용자 프로필 화면
 * 사용자의 기본 정보를 표시하고 관리합니다.
 */
class UserProfileActivity : AppCompatActivity(), UserProfileView {
    
    private lateinit var controller: UserProfileController
    private lateinit var progressBar: ProgressBar
    private lateinit var tvUserId: TextView
    private lateinit var tvUserNickname: TextView
    private lateinit var tvError: TextView
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_profile)
        
        initializeViews()
        setupController()
        loadUserProfile()
    }
    
    private fun initializeViews() {
        progressBar = findViewById(R.id.progressBar)
        tvUserId = findViewById(R.id.tvUserId)
        tvUserNickname = findViewById(R.id.tvUserNickname)
        tvError = findViewById(R.id.tvError)
        
        // QR 스캔 버튼 클릭 리스너
        findViewById<View>(R.id.btnQrScan).setOnClickListener {
            startActivity(Intent(this, QRScanActivity::class.java))
        }
    }
    
    private fun setupController() {
        val tokenManager = SharedPreferencesTokenManager(this)
        
        // 테스트를 위해 더미 토큰 추가 (실제 구현에서는 제거)
        if (!tokenManager.hasAccessToken()) {
            tokenManager.saveAccessToken("test_token_12345")
        }
        
        val apiService = createApiService()
        val userModel = UserModelImpl(apiService)
        
        controller = UserProfileControllerImpl(this, userModel, tokenManager)
    }
    
    private fun createApiService(): HexarWorkApiService {
        // 테스트를 위해 MockApiService 사용
        // 실제 구현에서는 NetworkUtils.getHexarWorkApiService() 사용
        return MockApiService()
    }
    
    private fun loadUserProfile() {
        controller.loadUserProfile()
    }
    
    override fun showLoading() {
        progressBar.visibility = View.VISIBLE
        tvError.visibility = View.GONE
    }
    
    override fun hideLoading() {
        progressBar.visibility = View.GONE
    }
    
    override fun showUserProfile(user: User) {
        tvUserId.text = "사용자 ID: ${user.id}"
        tvUserNickname.text = "닉네임: ${user.nickname}"
        tvError.visibility = View.GONE
    }
    
    override fun showError(message: String) {
        tvError.text = message
        tvError.visibility = View.VISIBLE
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
    
    override fun redirectToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        controller.onDestroy()
    }
}

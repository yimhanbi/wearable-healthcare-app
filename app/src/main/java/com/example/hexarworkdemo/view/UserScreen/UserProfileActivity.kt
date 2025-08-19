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
import com.example.hexarworkdemo.model.User
import com.example.hexarworkdemo.model.UserModelImpl
import com.example.hexarworkdemo.utils.NetworkUtils
import com.example.hexarworkdemo.utils.SharedPreferencesTokenManager
import com.example.hexarworkdemo.view.Login.LoginActivity
import com.example.hexarworkdemo.view.QRScan.QRScanActivity

class UserProfileActivity : AppCompatActivity(), UserProfileView {

    private lateinit var controller: UserProfileController
    private lateinit var progressBar: ProgressBar
    private lateinit var tvUserId: TextView
    private lateinit var tvUserName: TextView
    private lateinit var tvError: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_profile)

        initializeViews()
        setupController()
        // setupClickListeners()
        controller.loadUserProfile()
    }

    private fun initializeViews() {
        progressBar = findViewById(R.id.progressBar)
        tvUserId = findViewById(R.id.tvUserId)
        tvUserName = findViewById(R.id.tvUserName)
        tvError = findViewById(R.id.tvError)
    }

    private fun setupController() {
        val tokenManager = SharedPreferencesTokenManager(this)
        val apiService = NetworkUtils.getHexarWorkApiService()
        val userModel = UserModelImpl(apiService)
        controller = UserProfileControllerImpl(this, userModel, tokenManager)
    }

//    private fun setupClickListeners() {
//        findViewById<View>(R.id.btnQrScan).setOnClickListener {
//            startActivity(Intent(this, QRScanActivity::class.java))
//        }
//
//        findViewById<View>(R.id.btnRefresh)?.setOnClickListener {
//            controller.refreshUserProfile()
//        }
//    }

    // TODO() 제거하고 실제 구현
    override fun showLoading() {
        progressBar.visibility = View.VISIBLE
        tvError.visibility = View.GONE
    }

    override fun hideLoading() {
        progressBar.visibility = View.GONE
    }

    override fun showUserProfile(user: User) {
        tvUserId.text = "사용자 ID: ${user.id}"
        tvUserName.text = "닉네임: ${user.nickname}"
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

    override fun clearErrors() {
        tvError.visibility = View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.onDestroy()
    }
}
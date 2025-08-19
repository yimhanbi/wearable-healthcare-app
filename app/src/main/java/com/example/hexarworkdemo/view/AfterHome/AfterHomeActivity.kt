package com.example.hexarworkdemo.view.AfterHome

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.UserScreen.UserProfileController
import com.example.hexarworkdemo.controller.UserScreen.UserProfileControllerImpl
import com.example.hexarworkdemo.model.User
import com.example.hexarworkdemo.model.UserModelImpl
import com.example.hexarworkdemo.utils.NetworkUtils
import com.example.hexarworkdemo.utils.SharedPreferencesTokenManager
import com.example.hexarworkdemo.view.Login.LoginActivity
import com.example.hexarworkdemo.view.UserScreen.UserProfileView

class AfterHomeActivity : ComponentActivity(), UserProfileView {
    private val TAG = "AfterHomeActivity"

    private lateinit var controller: UserProfileController
    private lateinit var tvUserNickname: TextView
    private lateinit var tvUserId: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_after_home)

        initializeViews()
        setupController()
        controller.loadUserProfile()
    }

    private fun initializeViews(){
        tvUserNickname = findViewById(R.id.tv_user_nickname)
        tvUserId = findViewById(R.id.tv_user_id)
    }


    private fun setupController() {
        val tokenManager = SharedPreferencesTokenManager(this)
        val apiService = NetworkUtils.getHexarWorkApiService()
        val userModel= UserModelImpl (apiService)
        controller = UserProfileControllerImpl(this, userModel, tokenManager)
    }

    override fun showLoading() {
        tvUserNickname.text = "사용자 정보 로딩 중..."
        tvUserId.text = " ID: 로딩 중 ..."
        Log.d(TAG,"사용자 정보 로딩 시작")
    }

    override fun hideLoading(){

        Log.d(TAG,"사용자 정보 로딩 완료")
    }

    override fun showUserProfile(user: User) {
        try{
            tvUserNickname.text= "${user.nickname}님"
            tvUserId.text = "ID: ${user.id}"
            Log.d(TAG,"사용자 정보 표시 완료: ${user.nickname}")
        }catch (e: Exception){
            Log.e(TAG,"사용자 정보 바인딩 실패",e)
        }
    }

    override fun showError(message: String){
        tvUserNickname.text = "사용자 정보 로딩 실패"
        tvUserId.text = "오류 발생"
        Toast.makeText(this,"사용자 정보 로딩 실패",Toast.LENGTH_SHORT).show()
        Log.e(TAG,"사용자 정보 로딩 실패: $message")
    }

    override fun redirectToLogin() {
        Log.w(TAG,"AccessToken 없음. 로그인 화면으로 이동")
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun clearErrors() {
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.onDestroy()
    }
}

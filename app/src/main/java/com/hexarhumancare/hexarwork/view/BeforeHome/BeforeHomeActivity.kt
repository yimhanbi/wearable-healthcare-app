package com.hexarhumancare.hexarwork.view.BeforeHome

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.model.user.User
import com.hexarhumancare.hexarwork.model.user.UserModelImpl
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import androidx.activity.ComponentActivity
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.BeforeHome.BeforeHomeController
import com.hexarhumancare.hexarwork.controller.UserScreen.UserProfileController
import com.hexarhumancare.hexarwork.controller.UserScreen.UserProfileControllerImpl
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity
import com.hexarhumancare.hexarwork.view.UserScreen.UserProfileView
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class BeforeHomeActivity : ComponentActivity(), UserProfileView {

    private val TAG = "BeforeHomeActivity"

    private lateinit var ivQrScan: ImageView
    private lateinit var ivLogo: ImageView
    private lateinit var tvHexarHumancare: TextView
    private lateinit var beforeHomeController: BeforeHomeController
    private lateinit var tvUserName: TextView
    private lateinit var tvUserNameEn: TextView
    private lateinit var tvRecentDeviceName: TextView
    private lateinit var userProfileController: UserProfileController
    


    // 데이터 수집 상태 관리
    private var isDataCollecting = false


    private var profileRefreshHandler: android.os.Handler? = null
    private var profileRefreshRunnable: Runnable? = null
    private val PROFILE_REFRESH_INTERVAL: Long = 60_000L // 1분
    

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            setContentView(R.layout.activity_before_home)
            Log.d(TAG, "BeforeHomeActivity 시작")

            initializeViews()
            initializeController()
            setupUserProfileController()
            setupClickListeners()
            userProfileController.loadUserProfile()
            loadDeviceName()

            Log.d(TAG, "초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "BeforeHomeActivity 초기화 실패", e)
            // 에러 발생 시 간단한 텍스트 표시
            val textView = TextView(this)
            textView.text = "화면 로드 실패\n${e.message}"
            textView.textSize = 16f
            setContentView(textView)
        }
    }

//    /**
//     * 데이터 수집 토글 기능
//     */
//    private fun toggleDataCollection() {
//        if (isDataCollecting) {
//            // 데이터 수집 중단
//            Log.d(TAG, "데이터 수집 중단")
//            isDataCollecting = false
//            beforeHomeController.handleHexarHumancareClick()
//        } else {
//            // 데이터 수집 시작
//            Log.d(TAG, "데이터 수집 시작")
//            isDataCollecting = true
//            beforeHomeController.handleHexarHumancareClick()
//        }
//    }


    private fun startProfileRefresh() {
        if (profileRefreshHandler == null) {
            profileRefreshHandler = android.os.Handler(android.os.Looper.getMainLooper())
        }
        profileRefreshRunnable = object : Runnable {
            override fun run() {
                userProfileController.loadUserProfile(showLoading = false, isBackground = true)
                profileRefreshHandler?.postDelayed(this, PROFILE_REFRESH_INTERVAL)
            }
        }
        profileRefreshRunnable?.let { profileRefreshHandler?.post(it) }
    }

    private fun stopProfileRefresh() {
        profileRefreshRunnable?.let { profileRefreshHandler?.removeCallbacks(it) }
        profileRefreshRunnable = null
        }


	private fun startPeriodicProfileRefresh() {
		startProfileRefresh()
	}

	private fun stopPeriodicProfileRefresh() {
		stopProfileRefresh()
	}

	override fun onResume() {
		super.onResume()
		startPeriodicProfileRefresh()
        try {
            beforeHomeController.startBleScanLoop()
        } catch (e: Exception) {
            Log.e(TAG, "BLE 스캔 루프 시작 실패", e)
        }
	}

	override fun onPause() {
        stopPeriodicProfileRefresh()
        try {
            beforeHomeController.stopBleScanLoop()
        } catch (e: Exception) {
            Log.e(TAG, "BLE 스캔 루프 중지 실패", e)
        }
		super.onPause()
	}


    private fun initializeViews() {
        try {
            ivQrScan = findViewById(R.id.iv_qr_scan_card)
            ivLogo = findViewById(R.id.iv_logo)
            tvHexarHumancare = findViewById(R.id.tv_hexar_humancare)
            tvUserName = findViewById(R.id.tv_user_name)
            tvUserNameEn = findViewById(R.id.tv_user_name_en)
            tvRecentDeviceName = findViewById(R.id.tv_recent_device_name)

            Log.d(TAG, "뷰 초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "뷰 초기화 실패", e)
            throw e
        }
    }

    private fun setupUserProfileController() {
        val tokenManager = SharedPreferencesTokenManager(this)
        val apiService = NetworkUtils.getHexarWorkApiService(this)
        val userModel = UserModelImpl(apiService)
        userProfileController = UserProfileControllerImpl(this, userModel, tokenManager)
    }

    private fun initializeController() {
        try {
            beforeHomeController = BeforeHomeController(this)
            Log.d(TAG, "컨트롤러 초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "컨트롤러 초기화 실패", e)
            throw e
        }
    }

    private fun setupClickListeners() {
        try {
            ivQrScan.setOnClickListener {
                Log.d(TAG, BeforeHomeController.MSG_QR_SCAN_CLICKED)
                beforeHomeController.handleQrScanClick()
            }

            ivLogo.setOnClickListener{
                val intent = Intent(this, AfterHomeActivity::class.java)
                startActivity(intent)
            }

            tvHexarHumancare.setOnClickListener {
                Log.d(TAG, "Hexar Humancare 클릭 - 데이터 수집 토글")
                //toggleDataCollection()
            }

            Log.d(TAG, "클릭 리스너 설정 완료")
        } catch (e: Exception) {
            Log.e(TAG, "클릭 리스너 설정 실패", e)
        }
    }

    // UserProfileView 구현 메서드들
    override fun showLoading() {
        tvUserName.text = "사용자 정보 로딩 중..."
        tvUserNameEn.text = "Loading..."
        Log.d(TAG, "사용자 정보 로딩 시작")
    }

    override fun hideLoading() {
        Log.d(TAG, "사용자 정보 로딩 완료")
    }

    override fun showUserProfile(user: User) {
        try {
            tvUserName.text = "${user.nickname}님"
            tvUserNameEn.text = "ID: ${user.id}"
            Log.d(TAG, "사용자 정보 표시 완료: ${user.nickname}")
        } catch (e: Exception) {
            Log.e(TAG, "사용자 정보 바인딩 실패", e)
        }
    }

    override fun showError(message: String) {
        AlertDialog.Builder(this)
            .setTitle("안내")
            .setMessage(message)
            .setPositiveButton("확인") { dialog, _ ->
                dialog.dismiss()
                if (message.contains("사용자가 존재하지 않습니다")){
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
            }
            .setCancelable(false)
            .show()
    }

    override fun redirectToLogin() {
        Log.w(TAG, "AccessToken 없음. 로그인 화면으로 이동")
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun clearErrors() {
        // 필요시 에러 상태 초기화
    }

    /**
     * 등록된 기기 이름을 DB에서 가져와서 표시
     */
    private fun loadDeviceName() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val tokenManager = SharedPreferencesTokenManager(this@BeforeHomeActivity)
                val accessToken = tokenManager.getAccessToken()
                if (accessToken.isNullOrEmpty()) {
                    Log.w(TAG, "AccessToken 없음 - 기기 이름 조회 생략")
                    return@launch
                }
                val api = NetworkUtils.getHexarWorkApiService(this@BeforeHomeActivity)
                Log.d(TAG, "등록된 기기 조회 시작")
                val registResp = api.getRegisteredDevice("Bearer $accessToken")
                if (!registResp.isSuccessful) {
                    Log.w(TAG, "등록된 기기 조회 실패: http=${registResp.code()}")
                    withContext(Dispatchers.Main) {
                        tvRecentDeviceName.text = getString(R.string.recent_device_name)
                    }
                    return@launch
                }
                val registDevice = registResp.body()?.body?.registDevice
                val deviceId = registDevice?.deviceId
                if (deviceId == null) {
                    Log.w(TAG, "등록된 기기 없음")
                    withContext(Dispatchers.Main) {
                        tvRecentDeviceName.text = getString(R.string.recent_device_name)
                    }
                    return@launch
                }
                Log.d(TAG, "기기 상세 조회 시작: deviceId=$deviceId")
                val deviceResp = api.getDeviceById(
                    authorization = "Bearer $accessToken",
                    deviceId = deviceId
                )
                if (deviceResp.isSuccessful) {
                    val device = deviceResp.body()?.body?.device
                    val deviceName = device?.name
                    Log.d(TAG, "기기 이름 조회 성공: $deviceName")
                    withContext(Dispatchers.Main) {
                        tvRecentDeviceName.text = deviceName ?: getString(R.string.recent_device_name)
                    }
                } else {
                    Log.w(TAG, "기기 상세 조회 실패: http=${deviceResp.code()}")
                    withContext(Dispatchers.Main) {
                        tvRecentDeviceName.text = getString(R.string.recent_device_name)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "기기 이름 조회 중 오류: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    tvRecentDeviceName.text = getString(R.string.recent_device_name)
                }
            }
        }
    }

    // 로딩 오버레이 표시 (ProgressBar + 배경 페이드인)
    private fun showLoadingOverlay() {
        val overlay = findViewById<View>(R.id.loading_overlay)
        overlay.apply {
            alpha = 0f
            visibility = View.VISIBLE
            animate()
                .alpha(1f)
                .setDuration(200)
                .setListener(null)
        }
    }

    // 로딩 오버레이 숨김 (페이드아웃)
    private fun hideLoadingOverlay() {
        val overlay = findViewById<View>(R.id.loading_overlay)
        overlay.animate()
            .alpha(0f)
            .setDuration(200)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    overlay.visibility = View.GONE
                }
            })
    }

    // 기기 ID 기반 단일 조회 (API 요청 예시)
    private fun checkDeviceConnection(deviceId: Int) {
        showLoadingOverlay()
        Log.d(TAG, "기기 단일 조회 API 호출 시작: deviceId=$deviceId")

        val tokenManager = SharedPreferencesTokenManager(this)
        val accessToken = tokenManager.getAccessToken()

        if (accessToken.isNullOrEmpty()) {
            Toast.makeText(this, "토큰이 없습니다. 다시 로그인 해주세요.", Toast.LENGTH_SHORT).show()
            hideLoading()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val api = NetworkUtils.getHexarWorkApiService(this@BeforeHomeActivity)
                val response = api.getDeviceById(
                    authorization = "Bearer $accessToken",
                    deviceId = deviceId
                )

                withContext(Dispatchers.Main) {
                    hideLoading()
                    if (response.isSuccessful && response.body()?.body?.device != null) {
                        Toast.makeText(this@BeforeHomeActivity, "연결을 성공하였습니다", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this@BeforeHomeActivity, AfterHomeActivity::class.java))
                        finish()
                    } else {
                        Toast.makeText(this@BeforeHomeActivity, "연결을 실패하였습니다", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    hideLoading()
                    Toast.makeText(this@BeforeHomeActivity, "연결 중 오류가 발생했습니다", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Device connection error: ${e.message}")
                }
            }
        }
    }

    override fun onDestroy() {
        try {
            if (::beforeHomeController.isInitialized) {
                beforeHomeController.onDestroy()
            }
            if (::userProfileController.isInitialized) {
                userProfileController.onDestroy()
            }
        } catch (e: Exception) {
            Log.e(TAG, "컨트롤러 정리 실패", e)
        }
        super.onDestroy()
        Log.d(TAG, "BeforeHomeActivity 종료")
    }
}
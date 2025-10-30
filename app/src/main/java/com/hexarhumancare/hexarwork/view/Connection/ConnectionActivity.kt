package com.hexarhumancare.hexarwork.view.Connection

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.cardview.widget.CardView
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.Connection.ConnectionController
import com.hexarhumancare.hexarwork.view.ConnectionFailure.ConnectionFailureActivity

class ConnectionActivity : ComponentActivity() {

    private val TAG = "ConnectionActivity"
    
    private lateinit var tvCountdown: TextView
    private lateinit var tvConnecting: TextView
    private lateinit var cvConnectionCard: CardView
    private lateinit var vWave1: View
    private lateinit var vWave2: View
    private lateinit var vWave3: View
    
    private lateinit var connectionController: ConnectionController
    
    private var qrCode: String? = null
    private var deviceInfo: String? = null
    private var bleAddressFromQr: String? = null
    
    // Animation management
    private var waveAnimatorSet: AnimatorSet? = null
    
    // Prevent multiple initializations
    private var isInitialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connection)

        // Ensure notification channels exist for local push
        try {
            com.hexarhumancare.hexarwork.utils.NotificationHelper.createNotificationChannels(this)
        } catch (_: Exception) {}

        qrCode = intent.getStringExtra("QR_CODE")
        deviceInfo = intent.getStringExtra("DEVICE_INFO")
        bleAddressFromQr = intent.getStringExtra("BLE_ADDRESS")

        Log.d(TAG, "QR 코드: $qrCode, 기기 정보: $deviceInfo, BLE: $bleAddressFromQr")

        initializeViews()
        initializeController()
        startConnectionProcess()
    }

    private fun initializeViews() {
        try {
            tvCountdown = findViewById(R.id.tv_countdown)
            tvConnecting = findViewById(R.id.tv_connecting)
            cvConnectionCard = findViewById(R.id.cv_connection_card)
            vWave1 = findViewById(R.id.v_wave_1)
            vWave2 = findViewById(R.id.v_wave_2)
            vWave3 = findViewById(R.id.v_wave_3)
            
            Log.d(TAG, "뷰 초기화 완료")
        } catch (e: Exception) {
            Log.e(TAG, "뷰 초기화 실패", e)
            throw e
        }
    }
    
    private fun initializeController() {
        connectionController = ConnectionController(
            context = this,
            targetMacAddress = bleAddressFromQr,
            onCountdownUpdate = { timeLeft -> updateCountdownDisplay(timeLeft) },
            onConnectionSuccess = { handleConnectionSuccess() },
            onConnectionFailed = { errorMessage -> handleConnectionFailed(errorMessage) }
        )
    }

    private fun startConnectionProcess() {
        // Prevent multiple initializations
        if (isInitialized) {
            Log.d(TAG, "이미 초기화됨 - 중복 실행 방지")
            return
        }
        
        isInitialized = true
        
        // 카운트다운 시작
        connectionController.startCountdown()
        
        // 블루투스 연결 애니메이션 시작
        startBluetoothAnimation()
        
        Log.d(TAG, "연결 프로세스 시작")
    }

    private fun updateCountdownDisplay(timeLeft: String) {
        runOnUiThread {
            tvCountdown.text = timeLeft
        }
    }

    private fun handleConnectionSuccess() {
        runOnUiThread {
            Log.d(TAG, "연결 성공")
            tvConnecting.text = "연결이 완료되었습니다!"

            // Local push for sensor connection success
            try {
                com.hexarhumancare.hexarwork.utils.NotificationHelper.showCombinedCautionNotification(
                    this,
                    "센서가 연결되었습니다"
                )
            } catch (_: Exception) {}
            val intent = Intent(this, com.hexarhumancare.hexarwork.view.ConnectionSuccess.ConnectionSuccessActivity::class.java)
            intent.putExtra("DEVICE_INFO", deviceInfo)
            startActivity(intent)
            finish()
        }
    }

    private fun handleConnectionFailed(errorMessage: String) {
        runOnUiThread {
            Log.e(TAG, "연결 실패: $errorMessage")
            tvConnecting.text = "연결에 실패했습니다.\n다시 시도해주세요."
            
            // 실패 화면으로 이동 (QR 코드 정보 전달)
            val intent = Intent(this, ConnectionFailureActivity::class.java).apply {
                putExtra("QR_CODE", qrCode)
                putExtra("FAILURE_REASON", errorMessage)
            }
            startActivity(intent)
            finish()
        }
    }

    private fun startBluetoothAnimation() {
        // Clean up any existing animation
        waveAnimatorSet?.cancel()
        
        // Create smooth wave animations with coordinated timing
        val wave1ScaleX = ObjectAnimator.ofFloat(vWave1, "scaleX", 1f, 1.1f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
        }
        
        val wave1ScaleY = ObjectAnimator.ofFloat(vWave1, "scaleY", 1f, 1.1f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
        }

        val wave2ScaleX = ObjectAnimator.ofFloat(vWave2, "scaleX", 1f, 1.15f, 1f).apply {
            duration = 2200
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            startDelay = 300
        }
        
        val wave2ScaleY = ObjectAnimator.ofFloat(vWave2, "scaleY", 1f, 1.15f, 1f).apply {
            duration = 2200
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            startDelay = 300
        }

        val wave3ScaleX = ObjectAnimator.ofFloat(vWave3, "scaleX", 1f, 1.2f, 1f).apply {
            duration = 2400
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            startDelay = 600
        }
        
        val wave3ScaleY = ObjectAnimator.ofFloat(vWave3, "scaleY", 1f, 1.2f, 1f).apply {
            duration = 2400
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            startDelay = 600
        }

        // Create coordinated animation set
        waveAnimatorSet = AnimatorSet().apply {
            playTogether(
                wave1ScaleX, wave1ScaleY,
                wave2ScaleX, wave2ScaleY,
                wave3ScaleX, wave3ScaleY
            )
            start()
        }

    }

    override fun onDestroy() {
        super.onDestroy()
        
        // Clean up animations
        waveAnimatorSet?.cancel()
        waveAnimatorSet = null
        
        // Clean up controller
        connectionController.cleanup()
        
        Log.d(TAG, "ConnectionActivity 종료 - 모든 리소스 정리 완료")
    }
}

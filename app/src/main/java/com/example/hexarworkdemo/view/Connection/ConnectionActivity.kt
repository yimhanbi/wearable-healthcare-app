package com.example.hexarworkdemo.view.Connection

import android.animation.ObjectAnimator
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.cardview.widget.CardView
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.Connection.ConnectionController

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connection)

        Log.d(TAG, "ConnectionActivity 시작")
        
        // Intent에서 QR 코드 정보 가져오기
        qrCode = intent.getStringExtra("QR_CODE")
        deviceInfo = intent.getStringExtra("DEVICE_INFO")
        
        Log.d(TAG, "QR 코드: $qrCode, 기기 정보: $deviceInfo")
        
        initializeViews()
        initializeController()
        startConnectionProcess()
    }

    private fun initializeViews() {
        tvCountdown = findViewById(R.id.tv_countdown)
        tvConnecting = findViewById(R.id.tv_connecting)
        cvConnectionCard = findViewById(R.id.cv_connection_card)
        vWave1 = findViewById(R.id.v_wave_1)
        vWave2 = findViewById(R.id.v_wave_2)
        vWave3 = findViewById(R.id.v_wave_3)
        
        Log.d(TAG, "뷰 초기화 완료")
    }
    
    private fun initializeController() {
        connectionController = ConnectionController(
            onCountdownUpdate = { timeLeft ->
                updateCountdownDisplay(timeLeft)
            },
            onConnectionSuccess = {
                handleConnectionSuccess()
            },
            onConnectionFailed = { errorMessage ->
                handleConnectionFailed(errorMessage)
            }
        )
    }

    private fun startConnectionProcess() {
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
            
            // 성공 후 다음 화면으로 이동하거나 현재 화면 종료
            finish()
        }
    }

    private fun handleConnectionFailed(errorMessage: String) {
        runOnUiThread {
            Log.e(TAG, "연결 실패: $errorMessage")
            tvConnecting.text = "연결에 실패했습니다.\n다시 시도해주세요."
            
            // 실패 후 처리 로직
            finish()
        }
    }

    private fun startBluetoothAnimation() {
        // 웨이브 애니메이션 설정
        val wave1Animator = ObjectAnimator.ofFloat(vWave1, "scaleX", 1f, 1.2f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = DecelerateInterpolator()
            startDelay = 0
        }
        
        val wave1AnimatorY = ObjectAnimator.ofFloat(vWave1, "scaleY", 1f, 1.2f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = DecelerateInterpolator()
            startDelay = 0
        }

        val wave2Animator = ObjectAnimator.ofFloat(vWave2, "scaleX", 1f, 1.3f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = DecelerateInterpolator()
            startDelay = 300
        }
        
        val wave2AnimatorY = ObjectAnimator.ofFloat(vWave2, "scaleY", 1f, 1.3f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = DecelerateInterpolator()
            startDelay = 300
        }

        val wave3Animator = ObjectAnimator.ofFloat(vWave3, "scaleX", 1f, 1.4f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = DecelerateInterpolator()
            startDelay = 600
        }
        
        val wave3AnimatorY = ObjectAnimator.ofFloat(vWave3, "scaleY", 1f, 1.4f, 1f).apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = DecelerateInterpolator()
            startDelay = 600
        }

        // 애니메이션 시작
        wave1Animator.start()
        wave1AnimatorY.start()
        wave2Animator.start()
        wave2AnimatorY.start()
        wave3Animator.start()
        wave3AnimatorY.start()
        
        Log.d(TAG, "블루투스 연결 애니메이션 시작")
    }

    override fun onDestroy() {
        super.onDestroy()
        connectionController.cleanup()
        Log.d(TAG, "ConnectionActivity 종료")
    }
}

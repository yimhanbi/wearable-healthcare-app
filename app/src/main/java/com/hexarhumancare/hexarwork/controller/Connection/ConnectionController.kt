package com.hexarhumancare.hexarwork.controller.Connection

import android.os.CountDownTimer
import android.util.Log

class ConnectionController(
    private val onCountdownUpdate: (String) -> Unit,
    private val onConnectionSuccess: () -> Unit,
    private val onConnectionFailed: (String) -> Unit
) {
    
    private val TAG = "ConnectionController"
    
    private var countDownTimer: CountDownTimer? = null
    private var isConnecting = false
    
    // 5분 카운트다운 (5 * 60 * 1000ms = 300,000ms)
    private val COUNTDOWN_DURATION = 5 * 60 * 1000L
    private val COUNTDOWN_INTERVAL = 1000L
    
    /**
     * 카운트다운 시작
     */
    fun startCountdown() {
        if (isConnecting) {
            Log.w(TAG, "이미 연결 중입니다")
            return
        }
        
        isConnecting = true
        
        countDownTimer = object : CountDownTimer(COUNTDOWN_DURATION, COUNTDOWN_INTERVAL) {
            override fun onTick(millisUntilFinished: Long) {
                val minutes = millisUntilFinished / 1000 / 60
                val seconds = (millisUntilFinished / 1000) % 60
                val timeLeft = String.format("%d:%02d", minutes, seconds)
                
                onCountdownUpdate(timeLeft)
                Log.d(TAG, "카운트다운: $timeLeft")
            }

            override fun onFinish() {
                Log.d(TAG, "카운트다운 완료")
                isConnecting = false
                
                // 시간 초과 → 실패 화면으로 전환
                onConnectionFailed("연결 시간이 초과되었습니다")
            }
        }
        
        countDownTimer?.start()
        Log.d(TAG, "카운트다운 시작")
        
        // 실제 블루투스 연결 프로세스 시작 (비동기)
        startBluetoothConnection()
    }
    
    /**
     * 블루투스 연결 시뮬레이션
     */
    private fun startBluetoothConnection() {
        // TODO: 실제 BLE 연결 로직 구현
        Log.d(TAG, "BLE 연결 시도 시작")
    }
    
    /** 외부에서 BLE 오류를 통지할 때 호출 */
    fun notifyBleError(message: String = "BLE 연결 오류가 발생했습니다") {
        Log.e(TAG, message)
        isConnecting = false
        countDownTimer?.cancel()
        onConnectionFailed(message)
    }
    
    /** 연결 성공 처리 */
    private fun handleSuccessfulConnection() {
        Log.d(TAG, "블루투스 연결 성공")
        isConnecting = false
        countDownTimer?.cancel()
        onConnectionSuccess()
    }
    
    /** 수동 연결 중단 */
    fun stopConnection() {
        Log.d(TAG, "연결 중단 요청")
        isConnecting = false
        countDownTimer?.cancel()
        onConnectionFailed("사용자에 의해 연결이 중단되었습니다")
    }
    
    /** 연결 상태 확인 */
    fun isConnecting(): Boolean = isConnecting
    
    /** 리소스 정리 */
    fun cleanup() {
        countDownTimer?.cancel()
        countDownTimer = null
        isConnecting = false
        Log.d(TAG, "ConnectionController 정리 완료")
    }
}

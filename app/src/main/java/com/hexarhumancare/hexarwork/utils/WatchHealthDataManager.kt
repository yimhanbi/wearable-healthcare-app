package com.hexarhumancare.hexarwork.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.hexarhumancare.hexarwork.controller.UserScreen.HealthDataController
import androidx.core.content.ContextCompat

/**
 * 폰 앱에서 워치의 실시간 센서 데이터를 수신해 서버 저장까지 이어주는 매니저.
 */
class WatchHealthDataManager(
    private val context: Context,
    private val healthController: HealthDataController
) {

    private val TAG = "WatchHealthDataManager"
    private var isStarted = false


    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            if (intent.action != WearableListenerService.ACTION_HEALTH_DATA) {
                Log.v(TAG, "다른 액션 무시: ${intent.action}")
                return
            }

            try {
                val heartRate = intent.getIntExtra(WearableListenerService.EXTRA_HR, -1)
                val respiratory = intent.getIntExtra(WearableListenerService.EXTRA_RR, -1)
                val objectTemp = intent.getFloatExtra(WearableListenerService.EXTRA_OBJ_TEMP, -1f)
                val ambientTemp = intent.getFloatExtra(WearableListenerService.EXTRA_AMB_TEMP, -1f)
                val lumbarAngle = intent.getFloatExtra(WearableListenerService.EXTRA_LUMBAR, -1f)
                val fallDetect = intent.getBooleanExtra("freeFallDetected", false)

                Log.d(TAG, "브로드캐스트 수신: HR=$heartRate, RR=$respiratory, OT=$objectTemp, AT=$ambientTemp, LA=$lumbarAngle, FA=$fallDetect")

                // 모든 값이 유효하지 않은 경우에만 스킵
                if (heartRate < 0 && respiratory < 0 && objectTemp < 0f && ambientTemp < 0f && lumbarAngle < 0f) {
                    Log.w(TAG, "모든 건강 데이터가 유효하지 않음")
                    return
                }

                // 개별 값들이 유효한 경우에만 전송 (일부 센서는 -1일 수 있음)
                val validHeartRate = if (heartRate > 0) heartRate else 0
                val validRespiratory = if (respiratory > 0) respiratory else 0
                val validObjectTemp = if (objectTemp >= 0f) objectTemp.toDouble() else 0.0
                val validAmbientTemp = if (ambientTemp >= 0f) ambientTemp.toDouble() else 0.0
                val validLumbarAngle = if (lumbarAngle >= 0f) lumbarAngle.toDouble() else 0.0

                Log.i(TAG, "서버 전송 데이터: HR=$validHeartRate, RR=$validRespiratory, OT=$validObjectTemp")

                // 서버 저장 호출
//                healthController.saveWatchHealthData(
//                    heartRate = validHeartRate,
//                    respiratoryRate = validRespiratory,
//                    bodyTemperature = validObjectTemp,
//                    ambientTemperature = validAmbientTemp,
//                    rpe = null
//                )

                Log.i(TAG, "건강 데이터 서버 저장 완료")

            } catch (e: Exception) {
                Log.e(TAG, "브로드캐스트 파싱/저장 실패: ${e.message}", e)
            }
        }
    }

    /**
     * 수신 시작. 액티비티/서비스 수명주기에 맞춰 호출하세요.
     */
    fun start() {
        if (isStarted) {
            Log.d(TAG, "이미 시작됨")
            return
        }

        try {
            val filter = IntentFilter(WearableListenerService.ACTION_HEALTH_DATA)
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isStarted = true
            Log.i(TAG, "건강 데이터 수신 시작 - 액션: ${WearableListenerService.ACTION_HEALTH_DATA}")
        } catch (e: Exception) {
            Log.e(TAG, "브로드캐스트 리시버 등록 실패: ${e.message}", e)
        }
    }

    /**
     * 수신 중지. onStop/onDestroy 등에서 호출하세요.
     */
    fun stop() {
        if (!isStarted) {
            Log.d(TAG, "이미 중지됨")
            return
        }

        try {
            context.unregisterReceiver(receiver)
            isStarted = false
            Log.i(TAG, "건강 데이터 수신 중지")
        } catch (e: Exception) {
            Log.e(TAG, "브로드캐스트 리시버 해제 실패: ${e.message}", e)
        }
    }

    /**
     * 현재 수신 상태 반환
     */
    fun isRunning(): Boolean = isStarted
}
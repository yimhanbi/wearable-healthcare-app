package com.example.hexarworkdemo.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.example.hexarworkdemo.controller.UserScreen.HealthDataController

/**
 * 폰 앱에서 워치의 실시간 센서 데이터를 수신해 서버 저장까지 이어주는 매니저.
 * - 워치 단에서는 Samsung Health Tracking SDK로 수집 → DataLayer(MessageClient)로 전송
 * - 폰 단에서는 {@link WearMessageService} 가 메시지를 수신/브로드캐스트 → 본 매니저가 수신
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
            if (intent.action != WearMessageService.ACTION_HEALTH_DATA) return

            try {
                val heartRate = intent.getIntExtra(WearMessageService.EXTRA_HR, -1)
                val respiratory = intent.getIntExtra(WearMessageService.EXTRA_RR, -1)
                val objectTemp = intent.getFloatExtra(WearMessageService.EXTRA_OBJ_TEMP, -1f)
                val ambientTemp = intent.getFloatExtra(WearMessageService.EXTRA_AMB_TEMP, -1f)
                val lumbarAngle = intent.getFloatExtra(WearMessageService.EXTRA_LUMBAR, -1f)

                if (heartRate < 0 && respiratory < 0 && objectTemp < 0f && ambientTemp < 0f && lumbarAngle < 0f) {
                    Log.w(TAG, "빈 건강 데이터 수신")
                    return
                }

                // 서버 저장 호출 (필요 시 스로틀링/배치 적용 가능)
                healthController.saveWatchHealthData(
                    heartRate = maxOf(heartRate, 0),
                    respiratoryRate = maxOf(respiratory, 0),
                    bodyTemperature = if (objectTemp >= 0f) objectTemp.toDouble() else 0.0,
                    ambientTemperature = if (ambientTemp >= 0f) ambientTemp.toDouble() else 0.0,
                    lumbarAngle = if (lumbarAngle >= 0f) lumbarAngle.toDouble() else 0.0
                )
            } catch (e: Exception) {
                Log.e(TAG, "브로드캐스트 파싱 실패: ${e.message}", e)
            }
        }
    }

    /**
     * 수신 시작. 액티비티/서비스 수명주기에 맞춰 호출하세요.
     */
    fun start() {
        if (isStarted) return
        val filter = IntentFilter(WearMessageService.ACTION_HEALTH_DATA)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(
                receiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        isStarted = true
        Log.d(TAG, "건강 데이터 수신 시작")
    }

    /**
     * 수신 중지. onStop/onDestroy 등에서 호출하세요.
     */
    fun stop() {
        if (!isStarted) return
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {}
        isStarted = false
        Log.d(TAG, "건강 데이터 수신 중지")
    }
}
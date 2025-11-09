package com.hexarhumancare.hexarwork.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.hexarhumancare.hexarwork.R

/**
 * 로컬 알림을 표시하는 헬퍼 클래스
 * HealthThresholds와 연계하여 위험 수준별 알림을 제공합니다.
 */
object NotificationHelper {
    private const val TAG = "NotificationHelper"
    private const val CHANNEL_ID_HEALTH = "health_alerts"
    private const val CHANNEL_ID_WARNING = "health_warnings"
    private const val NOTIFICATION_ID_HEALTH = 1001
    private const val NOTIFICATION_ID_WARNING = 1002
    private const val NOTIFICATION_ID_HEART_RATE = 2001
    private const val NOTIFICATION_ID_RESPIRATORY = 2002
    private const val NOTIFICATION_ID_TEMPERATURE = 2003
    private const val NOTIFICATION_ID_LUMBAR = 2004
    private const val NOTIFICATION_ID_FREE_FALL = 2005
    
    // 알림 표시 빈도 제한 (같은 알림은 60초당 1번만)
    private var lastNotificationTime = mutableMapOf<Int, Long>()
    private const val NOTIFICATION_COOLDOWN_MS = 60000L // 60초
    
    // CAUTION 레벨 알림은 더 길게 제한 (2분)
    private const val CAUTION_COOLDOWN_MS = 120000L // 2분
    
    /**
     * 알림 채널 생성 (Android 8.0 이상)
     */
    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            // HEALTH 알림 채널
            val channelHealth = NotificationChannel(
                CHANNEL_ID_HEALTH,
                "건강 알림",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "심박수, 호흡수, 체온 등의 건강 데이터 알림"
                enableVibration(true)
            }
            
            // WARNING 알림 채널
            val channelWarning = NotificationChannel(
                CHANNEL_ID_WARNING,
                "위험 알림",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "위급 상황 알림"
                enableVibration(true)
                enableLights(true)
            }
            
            notificationManager.createNotificationChannel(channelHealth)
            notificationManager.createNotificationChannel(channelWarning)
            Log.d(TAG, "알림 채널 생성 완료")
        }
    }
    
    /**
     * 심박수 기반 알림 표시
     */
    fun showHeartRateNotification(context: Context, heartRate: Int) {
        val severity = HealthThresholds.classifyHeartRate(heartRate)
        
        when (severity) {
            Severity.WARNING -> {
                showWarningNotification(
                    context = context,
                    title = "심박수 위험",
                    message = "심박수가 매우 위험한 수준입니다 ($heartRate bpm)",
                    notificationId = NOTIFICATION_ID_HEART_RATE
                )
            }
            Severity.CAUTION -> {
                /*showCautionNotification(
                    context = context,
                    title = "심박수 주의",
                    message = "심박수가 비정상입니다 ($heartRate bpm)",
                    notificationId = NOTIFICATION_ID_HEART_RATE
                )*/
            }
            Severity.NORMAL -> {
                // 정상 범위는 알림 표시 안 함
            }
        }
    }
    
    /**
     * 호흡수 기반 알림 표시
     */
    fun showRespiratoryRateNotification(context: Context, rr: Int) {
        val severity = HealthThresholds.classifyRespiratoryRate(rr)
        
        when (severity) {
            Severity.WARNING -> {
                showWarningNotification(
                    context = context,
                    title = "호흡수 위험",
                    message = "호흡수가 매우 위험한 수준입니다 ($rr brpm)",
                    notificationId = NOTIFICATION_ID_RESPIRATORY
                )
            }
            Severity.CAUTION -> {
                /*showCautionNotification(
                    context = context,
                    title = "호흡수 주의",
                    message = "호흡수가 비정상입니다 ($rr brpm)",
                    notificationId = NOTIFICATION_ID_RESPIRATORY
                )*/
            }
            Severity.NORMAL -> {
                // 정상 범위는 알림 표시 안 함
            }
        }
    }
    
    /**
     * 체온 기반 알림 표시
     */
    fun showTemperatureNotification(context: Context, temp: Double) {
        val severity = HealthThresholds.classifyTemperatureRelaxed(temp)
        
        when (severity) {
            Severity.WARNING -> {
                showWarningNotification(
                    context = context,
                    title = "체온 위험",
                    message = "체온이 매우 위험한 수준입니다 (%.1f°C)".format(temp),
                    notificationId = NOTIFICATION_ID_TEMPERATURE
                )
            }
            Severity.CAUTION -> {
                showCautionNotification(
                    context = context,
                    title = "체온 주의",
                    message = "체온이 비정상입니다 (%.1f°C)".format(temp),
                    notificationId = NOTIFICATION_ID_TEMPERATURE
                )
            }
            Severity.NORMAL -> {
                // 정상 범위는 알림 표시 안 함
            }
        }
    }
    
    /**
     * 요추 각도 기반 알림 표시
     */
    fun showLumbarAngleNotification(context: Context, angle: Int) {
        val absAngle = Math.abs(angle)
        
        when {
            absAngle > 100 -> {
                showWarningNotification(
                    context = context,
                    title = "허리 각도 위험",
                    message = "허리가 위험한 각도입니다 ($angle°)",
                    notificationId = NOTIFICATION_ID_LUMBAR
                )
            }
            absAngle > 60 -> {
                showCautionNotification(
                    context = context,
                    title = "허리 각도 주의",
                    message = "허리 각도에 주의하세요 ($angle°)",
                    notificationId = NOTIFICATION_ID_LUMBAR
                )
            }
            else -> {
                // 정상 범위는 알림 표시 안 함
            }
        }
    }
    
    /**
     * 낙하 감지 알림
     */
    fun showFreeFallNotification(context: Context) {
        showWarningNotification(
            context = context,
            title = "낙하 감지",
            message = "낙하가 감지되었습니다",
            notificationId = NOTIFICATION_ID_FREE_FALL
        )
    }
    
    /**
     * 통합 경고 알림 (여러 위험을 한 번에 표시)
     */
    fun showCombinedWarningNotification(context: Context, issues: String) {
        showWarningNotification(
            context = context,
            title = "⚠️ 건강 이상 감지",
            message = "위험: $issues",
            notificationId = NOTIFICATION_ID_HEALTH
        )
    }
    
    /**
     * 통합 주의 알림
     */
    fun showCombinedCautionNotification(context: Context, issues: String) {
        showCautionNotification(
            context = context,
            title = "⚠️ 건강 주의",
            message = "주의: $issues",
            notificationId = NOTIFICATION_ID_HEALTH
        )
    }
    
    /**
     * 주의 알림 표시 (CAUTION 레벨)
     */
    private fun showCautionNotification(
        context: Context,
        title: String,
        message: String,
        notificationId: Int
    ) {
        // CAUTION 레벨 알림은 더 긴 cooldown 적용
        val now = System.currentTimeMillis()
        val lastTime = lastNotificationTime[notificationId] ?: 0L
        if (now - lastTime < CAUTION_COOLDOWN_MS) {
            Log.d(TAG, "알림 cooldown: ${(now - lastTime) / 1000}초 전에 표시됨")
            return
        }
        lastNotificationTime[notificationId] = now
        
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_HEALTH)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(notificationId, notification)
        Log.d(TAG, "알림 표시: $title - $message")
    }
    
    /**
     * 경고 알림 표시 (WARNING 레벨)
     */
    private fun showWarningNotification(
        context: Context,
        title: String,
        message: String,
        notificationId: Int
    ) {
        // WARNING 레벨 알림은 일반 cooldown 적용
        val now = System.currentTimeMillis()
        val lastTime = lastNotificationTime[notificationId] ?: 0L
        if (now - lastTime < NOTIFICATION_COOLDOWN_MS) {
            Log.d(TAG, "경고 알림 cooldown: ${(now - lastTime) / 1000}초 전에 표시됨")
            return
        }
        lastNotificationTime[notificationId] = now
        
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_WARNING)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 500, 250, 500))
            .build()
        
        notificationManager.notify(notificationId, notification)
        Log.w(TAG, "경고 알림 표시: $title - $message")
    }
}


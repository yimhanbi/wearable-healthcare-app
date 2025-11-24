package com.hexarhumancare.hexarwork.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.view.AfterHome.AfterHomeActivity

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
                val titleRes = if (heartRate >= 180) R.string.banner_hr_high_title else R.string.banner_hr_low_title
                val messageRes = if (heartRate >= 180) R.string.banner_hr_high_sub else R.string.banner_hr_low_sub
                showWarningNotification(
                    context = context,
                    title = context.getString(titleRes),
                    message = context.getString(messageRes),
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
                val titleRes = if (rr >= 30) R.string.banner_rr_high_title else R.string.banner_rr_low_title
                val messageRes = if (rr >= 30) R.string.banner_rr_high_sub else R.string.banner_rr_low_sub
                showWarningNotification(
                    context = context,
                    title = context.getString(titleRes),
                    message = context.getString(messageRes),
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
                val titleRes = if (temp >= 39.5) R.string.banner_temp_high_title else R.string.banner_temp_low_title
                val messageRes = if (temp >= 39.5) R.string.banner_temp_high_sub else R.string.banner_temp_low_sub
                showWarningNotification(
                    context = context,
                    title = context.getString(titleRes),
                    message = context.getString(messageRes),
                    notificationId = NOTIFICATION_ID_TEMPERATURE
                )
            }
            Severity.CAUTION -> {
////                val titleRes = if (temp >= 39.0) R.string.banner_temp_high_title else R.string.banner_temp_low_title
////                val messageRes = if (temp >= 39.0) R.string.banner_temp_high_sub else R.string.banner_temp_low_sub
////                showCautionNotification(
////                    context = context,
////                    title = context.getString(titleRes),
////                    message = context.getString(messageRes),
////                    notificationId = NOTIFICATION_ID_TEMPERATURE
//                )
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
            title = context.getString(R.string.fall_banner_title),
            message = context.getString(R.string.fall_banner_subtitle),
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
     * AfterHomeActivity로 이동하는 PendingIntent 생성
     * singleTop 모드로 이미 실행 중이면 아무 동작도 하지 않음 (화면 이동 방지)
     * FLAG_ACTIVITY_SINGLE_TOP만 사용하여 스택을 건드리지 않음
     */
    private fun createEmptyPendingIntent(context: Context, notificationId: Int): PendingIntent {
        val intent = Intent(context, AfterHomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            // FLAG_ACTIVITY_CLEAR_TOP 제거 - 스택을 건드리지 않음
            // 이미 실행 중이면 onNewIntent()만 호출되고 새 인스턴스 생성 안 함
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(context, notificationId, intent, flags)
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
        
        // 빈 PendingIntent 설정 (화면 이동 방지)
        val emptyPendingIntent = createEmptyPendingIntent(context, notificationId)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_HEALTH)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(emptyPendingIntent)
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
        
        // 빈 PendingIntent 설정 (화면 이동 방지)
        val emptyPendingIntent = createEmptyPendingIntent(context, notificationId)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_WARNING)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 500, 250, 500))
            .setContentIntent(emptyPendingIntent)
            .build()
        
        notificationManager.notify(notificationId, notification)
        Log.w(TAG, "경고 알림 표시: $title - $message")
    }
}


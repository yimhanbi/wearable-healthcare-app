package com.hexarhumancare.hexarwork.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable

class WearMessageService : Service(), MessageClient.OnMessageReceivedListener {

    private val TAG = "WearMessageService"

    override fun onCreate() {
        super.onCreate()
        try {
            // Foreground Service로 시작
            startForeground(NOTIFICATION_ID, createNotification())
            
            Wearable.getMessageClient(this).addListener(this)
            Log.d(TAG, "WearMessageService listener registered as Foreground Service")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register listener: ${e.message}", e)
        }
    }

    override fun onDestroy() {
        try {
            Wearable.getMessageClient(this).removeListener(this)
        } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onMessageReceived(messageEvent: MessageEvent) {
        try {
            if (messageEvent.path == "/sensor_data") {
                val payload = messageEvent.data?.toString(Charsets.UTF_8) ?: return
                val data = parseSensorPayload(payload)
                Log.i(TAG, "[WM] received /sensor_data HR=${data.heartRate} RR=${data.respiratoryRate} OT=${data.objectTemperature} AT=${data.ambientTemperature} LUMBAR=${data.lumbarAngle}")
            } else {
                Log.d(TAG, "ignore path: ${messageEvent.path}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "onMessageReceived error: ${e.message}", e)
        }
    }

	// broadcastToUi 제거: 이 서비스에서는 더 이상 ACTION_HEALTH_DATA 브로드캐스트를 발생시키지 않음

	private fun parseSensorPayload(text: String): ParsedData {
		var hr: Int? = null
		var rr: Int? = null
		var obj: Double? = null
		var amb: Double? = null
		var lumbar: Double? = null

		text.lines().forEach { line ->
			val kv = line.trim()
			when {
				kv.startsWith("Heart Rate:", true) -> hr = kv.substringAfter(":").trim().toIntOrNull()
				kv.startsWith("Respiratory Rate:", true) -> rr = kv.substringAfter(":").trim().toIntOrNull()
				kv.startsWith("Object Temperature:", true) -> obj = kv.substringAfter(":").trim().toDoubleOrNull()
				kv.startsWith("Ambient Temperature:", true) -> amb = kv.substringAfter(":").trim().toDoubleOrNull()
				kv.startsWith("Lumbar Angle:", true) -> lumbar = kv.substringAfter(":").trim().toDoubleOrNull()
			}
		}
		return ParsedData(hr, rr, obj, amb, lumbar)
	}

	data class ParsedData(
		val heartRate: Int?,
		val respiratoryRate: Int?,
		val objectTemperature: Double?,
		val ambientTemperature: Double?,
		val lumbarAngle: Double?
	)

    private fun createNotification(): Notification {
        val channelId = "wear_message_service"
        val channelName = "Wear Message Service"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "워치에서 모바일로 건강 데이터를 전송하는 서비스"
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
        
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Hexar Work")
            .setContentText("워치 데이터 수신 중...")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

	companion object {
		private const val NOTIFICATION_ID = 1001
		const val ACTION_HEALTH_DATA = "com.hexarhumancare.hexarwork.ACTION_HEALTH_DATA"
		const val EXTRA_HR = "heartRate"
		const val EXTRA_RR = "respiratoryRate"
		const val EXTRA_OBJ_TEMP = "objectTemperature"
		const val EXTRA_AMB_TEMP = "ambientTemperature"
		const val EXTRA_LUMBAR = "lumbarAngle"
	}
}



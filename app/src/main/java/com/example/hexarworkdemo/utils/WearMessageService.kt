package com.example.hexarworkdemo.utils

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable

class WearMessageService : Service(), MessageClient.OnMessageReceivedListener {

    private val TAG = "WearMessageService"

    override fun onCreate() {
        super.onCreate()
        try {
            Wearable.getMessageClient(this).addListener(this)
            Log.d(TAG, "WearMessageService listener registered")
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
                broadcastToUi(
                    heartRate = data.heartRate,
                    respiratoryRate = data.respiratoryRate,
                    objectTemperature = data.objectTemperature,
                    ambientTemperature = data.ambientTemperature,
                    lumbarAngle = data.lumbarAngle
                )
            } else {
                Log.d(TAG, "ignore path: ${messageEvent.path}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "onMessageReceived error: ${e.message}", e)
        }
    }

	private fun broadcastToUi(
		heartRate: Int?,
		respiratoryRate: Int?,
		objectTemperature: Double?,
		ambientTemperature: Double?,
		lumbarAngle: Double?
	) {
		val intent = Intent(ACTION_HEALTH_DATA).apply {
			setPackage(packageName)
			heartRate?.let { putExtra(EXTRA_HR, it) }
			respiratoryRate?.let { putExtra(EXTRA_RR, it) }
			objectTemperature?.let { putExtra(EXTRA_OBJ_TEMP, it.toFloat()) }
			ambientTemperature?.let { putExtra(EXTRA_AMB_TEMP, it.toFloat()) }
			lumbarAngle?.let { putExtra(EXTRA_LUMBAR, it.toFloat()) }
		}
		sendBroadcast(intent)
	}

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

	companion object {
		const val ACTION_HEALTH_DATA = "com.example.hexarworkdemo.ACTION_HEALTH_DATA"
		const val EXTRA_HR = "heartRate"
		const val EXTRA_RR = "respiratoryRate"
		const val EXTRA_OBJ_TEMP = "objectTemperature"
		const val EXTRA_AMB_TEMP = "ambientTemperature"
		const val EXTRA_LUMBAR = "lumbarAngle"
	}
}



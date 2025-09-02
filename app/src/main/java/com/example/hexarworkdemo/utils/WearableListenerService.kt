package com.example.hexarworkdemo.utils

import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * 워치로부터 메시지를 수신하는 서비스
 */
class WearableListenerService : WearableListenerService() {

	private val TAG = "WearableListenerService"

	override fun onMessageReceived(messageEvent: MessageEvent) {
		try {
			Log.d(TAG, "onMessageReceived: path=${messageEvent.path}, sourceNodeId=${messageEvent.sourceNodeId}")

			when (messageEvent.path) {
				"/sensor_data" -> {
					val payload = messageEvent.data?.toString(Charsets.UTF_8)
					if (payload.isNullOrEmpty()) {
						Log.w(TAG, "빈 페이로드 수신")
						return
					}

					Log.i(TAG, "센서 데이터 수신: $payload")

					val data = parseSensorPayload(payload)
					broadcastToUi(
						heartRate = data.heartRate,
						respiratoryRate = data.respiratoryRate,
						objectTemperature = data.objectTemperature,
						ambientTemperature = data.ambientTemperature,
						lumbarAngle = data.lumbarAngle
					)

					Log.d(TAG, "브로드캐스트 전송 완료: HR=${data.heartRate}, RR=${data.respiratoryRate}")
				}
				else -> {
					Log.d(TAG, "알 수 없는 경로 무시: ${messageEvent.path}")
				}
			}
		} catch (e: Exception) {
			Log.e(TAG, "메시지 수신 처리 중 오류: ${e.message}", e)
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
		Log.d(TAG, "브로드캐스트 전송: ${intent.action}")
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
				kv.startsWith("Heart Rate:", ignoreCase = true) -> {
					hr = kv.substringAfter(":").trim().toIntOrNull()
					Log.v(TAG, "파싱된 심박수: $hr")
				}
				kv.startsWith("Respiratory Rate:", ignoreCase = true) -> {
					rr = kv.substringAfter(":").trim().toIntOrNull()
					Log.v(TAG, "파싱된 호흡수: $rr")
				}
				kv.startsWith("Object Temperature:", ignoreCase = true) -> {
					obj = kv.substringAfter(":").trim().toDoubleOrNull()
					Log.v(TAG, "파싱된 체온: $obj")
				}
				kv.startsWith("Ambient Temperature:", ignoreCase = true) -> {
					amb = kv.substringAfter(":").trim().toDoubleOrNull()
					Log.v(TAG, "파싱된 주변온도: $amb")
				}
				kv.startsWith("Lumbar Angle:", ignoreCase = true) -> {
					lumbar = kv.substringAfter(":").trim().toDoubleOrNull()
					Log.v(TAG, "파싱된 요추각도: $lumbar")
				}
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
		const val ACTION_HEALTH_DATA = "com.hexarhumancare.hexarwork.ACTION_HEALTH_DATA"
		const val EXTRA_HR = "heartRate"
		const val EXTRA_RR = "respiratoryRate"
		const val EXTRA_OBJ_TEMP = "objectTemperature"
		const val EXTRA_AMB_TEMP = "ambientTemperature"
		const val EXTRA_LUMBAR = "lumbarAngle"
	}
}
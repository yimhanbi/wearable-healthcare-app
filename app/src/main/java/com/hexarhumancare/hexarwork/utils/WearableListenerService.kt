package com.hexarhumancare.hexarwork.utils

import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.launch

/**
 * 워치로부터 메시지를 수신하는 서비스
 */
class WearableListenerService : WearableListenerService() {

	private val TAG = "WearableListenerService"
    private var lastLumbarSentAtMs: Long = 0L
    private val lumbarSendIntervalMs: Long = 1000L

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
		//워치 바이탈은 ACTION_HEALTH_DATA로만 전송
		val healthIntent = Intent(ACTION_HEALTH_DATA).apply {
			setPackage(packageName)
			heartRate?.let { putExtra(EXTRA_HR, it) }
			respiratoryRate?.let { putExtra(EXTRA_RR, it) }
			objectTemperature?.let { putExtra(EXTRA_OBJ_TEMP, it.toFloat()) }
			ambientTemperature?.let { putExtra(EXTRA_AMB_TEMP, it.toFloat()) }
		}
		sendBroadcast(healthIntent)
		Log.d(TAG, "브로드캐스트 전송: ${healthIntent.action}")

		// 허리각 값이 있으면 전용 액션으로 분리 전송
	lumbarAngle?.let {
			val lumbarIntent = Intent(ACTION_ARDUINO_LUMBAR).apply {
				setPackage(packageName)
				putExtra(EXTRA_LUMBAR, it.toFloat())
			}
			sendBroadcast(lumbarIntent)
			Log.d(TAG, "브로드캐스트 전송: ${lumbarIntent.action}")

			// 서버 저장: 1초에 1회로 제한하여 업로드
			trySendLumbarToServer(it.toFloat())
		}
	}

	private fun trySendLumbarToServer(feAngle: Float, lbAngle: Float = 0f, fall: Boolean = false) {
		val now: Long = System.currentTimeMillis()
		val elapsed: Long = now - lastLumbarSentAtMs
		if (elapsed < lumbarSendIntervalMs) {
			return
		}

		kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
			try {
				val tokenManager = SharedPreferencesTokenManager(this@WearableListenerService)
				val accessToken = tokenManager.getAccessToken()
				if (accessToken.isNullOrEmpty()) {
					Log.w(TAG, "AccessToken 없음 - 허리각 업로드 스킵")
					return@launch
				}

				val api = NetworkUtils.getHexarWorkApiService(this@WearableListenerService)
				val angleItem = com.hexarhumancare.hexarwork.utils.LumbarAngleItem(
					fe = feAngle.toDouble(),
					lb = lbAngle.toDouble(),
					fall = fall
				)
				val request = LumbarCreateRequest(
					angles = listOf(angleItem)
				)
				val res = api.createLumbarData("Bearer $accessToken", request)
				if (res.isSuccessful) {
					lastLumbarSentAtMs = now
					Log.d(TAG, "허리각 업로드 성공: fe=$feAngle, lb=$lbAngle, fall=$fall")
				} else {
					Log.w(TAG, "허리각 업로드 실패: code=${res.code()}")
				}
			} catch (e: Exception) {
				Log.e(TAG, "허리각 업로드 오류: ${e.message}", e)
			}
		}
	}

	private fun parseSensorPayload(text: String): ParsedData {
		var hr: Int? = null
		var rr: Int? = null
		var obj: Double? = null
		var amb: Double? = null
		var lumbar: Double? = null

		// 1) 파이프 구분 한 줄 포맷 지원 (워치 로그와 동일 형식)
		run {
			val hrMatch = Regex("Heart\\s*Rate\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(text)
			val rrMatch = Regex("Respiratory\\s*Rate\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(text)
			val objMatch = Regex("(Object\\s*Temperature|Obj(?:ect)?\\s*Temp|OT)\\s*:\\s*([+-]?\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE).find(text)
			val ambMatch = Regex("(Ambient\\s*Temperature|Amb(?:ient)?\\s*Temp|AT)\\s*:\\s*([+-]?\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE).find(text)
			val lumbarMatch = Regex("Lumbar\\s*Angle\\s*:\\s*([+-]?\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE).find(text)

			hr = hrMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: hr
			rr = rrMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: rr
			obj = objMatch?.groupValues?.getOrNull(2)?.toDoubleOrNull() ?: obj
			amb = ambMatch?.groupValues?.getOrNull(2)?.toDoubleOrNull() ?: amb
			lumbar = lumbarMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: lumbar
		}

		// 2) 라인 단위 포맷도 계속 지원
		if (hr == null || rr == null || obj == null || amb == null || lumbar == null) {
			text.lines().forEach { line ->
				val kv = line.trim()
				when {
					kv.startsWith("Heart Rate:", ignoreCase = true) -> {
						hr = hr ?: kv.substringAfter(":").trim().toIntOrNull()
						Log.v(TAG, "파싱된 심박수: $hr")
					}
					kv.startsWith("Respiratory Rate:", ignoreCase = true) -> {
						rr = rr ?: kv.substringAfter(":").trim().toIntOrNull()
						Log.v(TAG, "파싱된 호흡수: $rr")
					}
					kv.startsWith("Object Temperature:", ignoreCase = true) -> {
						obj = obj ?: kv.substringAfter(":").trim().toDoubleOrNull()
						Log.v(TAG, "파싱된 체온: $obj")
					}
					kv.startsWith("Ambient Temperature:", ignoreCase = true) -> {
						amb = amb ?: kv.substringAfter(":").trim().toDoubleOrNull()
						Log.v(TAG, "파싱된 주변온도: $amb")
					}
					kv.startsWith("Lumbar Angle:", ignoreCase = true) -> {
						lumbar = lumbar ?: kv.substringAfter(":").trim().toDoubleOrNull()
						Log.v(TAG, "파싱된 요추각도: $lumbar")
					}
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
		// Arduino(허리각) 전용 브로드캐스트 액션 - Wear 데이터와 분리
		const val ACTION_ARDUINO_LUMBAR = "com.hexarhumancare.hexarwork.ACTION_ARDUINO_LUMBAR"
		const val EXTRA_HR = "heartRate"
		const val EXTRA_RR = "respiratoryRate"
		const val EXTRA_OBJ_TEMP = "objectTemperature"
		const val EXTRA_AMB_TEMP = "ambientTemperature"
		const val EXTRA_LUMBAR = "lumbarAngle"
	}
}
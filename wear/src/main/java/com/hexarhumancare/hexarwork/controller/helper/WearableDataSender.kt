package com.hexarhumancare.hexarwork.controller.helper

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import com.hexarhumancare.hexarwork.model.SensorData
import java.util.concurrent.Executors

class WearableDataSender(private val context: Context) {

	private val TAG = "WearableDataSender"
	private var executor = Executors.newSingleThreadExecutor()

	private fun isExecutorActive(): Boolean {
		return !executor.isShutdown && !executor.isTerminated
	}

	fun sendToMobile(data: SensorData) {
		// 데이터 포맷 개선 - 모바일 앱 파싱에 맞춤
		val message = formatDataMessage(data)

		if (!isExecutorActive()) {
			Log.w(TAG, "ThreadPoolExecutor가 종료되었습니다. 새로 생성합니다.")
			executor = Executors.newSingleThreadExecutor()
		}

		executor.execute {
			try {
				val nodeClient = Wearable.getNodeClient(context)
				val nodes = Tasks.await(nodeClient.connectedNodes)

				if (nodes.isEmpty()) {
					Log.w(TAG, "연결된 모바일 기기가 없습니다")
					return@execute
				}

				val messageClient = Wearable.getMessageClient(context)

				// 모든 연결된 노드에 전송
				nodes.forEach { node ->
					Log.d(TAG, "전송 시도: ${node.displayName} (${node.id})")

					messageClient
						.sendMessage(node.id, "/sensor_data", message.toByteArray())
						.addOnSuccessListener {
							Log.i(TAG, "✅ 데이터 전송 성공: ${node.displayName}")
							Log.d(TAG, "전송된 데이터: HR=${data.heartRate}, Temp=${data.objectTemperature}, RR=${data.respiratoryRate}")
						}
						.addOnFailureListener { e ->
							Log.e(TAG, "❌ 데이터 전송 실패 [${node.displayName}]: ${e.message}")
						}
				}
			} catch (e: Exception) {
				Log.e(TAG, "전송 중 예외 발생: ${e.message}", e)
			}
		}
	}

	fun sendBroadcastIntent(context: Context, data: SensorData) {
		val intent = android.content.Intent(ACTION_HEALTH_DATA).apply {
			setPackage(context.packageName)
			putExtra(EXTRA_HR, data.heartRate)
			putExtra(EXTRA_OBJ_TEMP, data.objectTemperature)
			putExtra(EXTRA_AMB_TEMP, data.ambientTemperature)
			putExtra(EXTRA_RR, data.respiratoryRate)
			putExtra(EXTRA_PPG_AVG, data.ppgAvg)
			putExtra(EXTRA_TIMESTAMP, data.timestamp)
		}
		context.sendBroadcast(intent)
		Log.d(TAG, "로컬 브로드캐스트 전송 완료: HR=${data.heartRate}, Temp=${data.objectTemperature}, RR=${data.respiratoryRate}")
	}

	/**
	 * 모바일 앱 파싱 형식에 맞춘 메시지 포맷
	 */
	private fun formatDataMessage(data: SensorData): String {
		return buildString {
			// 모바일 앱이 기대하는 정확한 형식으로 포맷
			appendLine("Heart Rate: ${data.heartRate}")
			appendLine("Object Temperature: ${data.objectTemperature}")
			appendLine("Ambient Temperature: ${data.ambientTemperature}")
			appendLine("Respiratory Rate: ${data.respiratoryRate}")
			// PPG 평균값도 추가 (필요시)
			if (data.ppgAvg > 0) {
				appendLine("PPG Average: ${data.ppgAvg}")
			}
		}.also {
			Log.v(TAG, "포맷된 메시지: ${it.replace("\n", " | ")}")
		}
	}

	fun shutdown() {
		try {
			executor.shutdown()
			Log.d(TAG, "Executor 종료 완료")
		} catch (e: Exception) {
			Log.e(TAG, "Executor 종료 중 오류: ${e.message}")
		}
	}

	companion object {
		private const val PATH_SENSOR_DATA = "/sensor_data"
		const val ACTION_HEALTH_DATA = "com.hexarhumancare.hexarwork.ACTION_HEALTH_DATA"
		const val ACTION_SENSOR_DATA = "com.hexarhumancare.hexarwork.ACTION_SENSOR_DATA"
		const val EXTRA_HR = "heartRate"
		const val EXTRA_OBJ_TEMP = "objectTemperature"
		const val EXTRA_AMB_TEMP = "ambientTemperature"
		const val EXTRA_RR = "respiratoryRate"
		const val EXTRA_PPG_AVG = "ppgAvg"
		const val EXTRA_TIMESTAMP = "timestamp"
	}
}
package com.example.wear.controller.helper

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import com.example.wear.model.SensorData
import java.util.concurrent.Executors


class WearableDataSender(private val context: Context){

    private val TAG = "WearableDataSender"
    private val executor = Executors.newSingleThreadExecutor()

    fun sendToMobile(data: SensorData) {
        val message = formatDataMessage(data)

        executor.execute {
            try{
                val nodeClient = Wearable.getNodeClient(context)
                val nodes = Tasks.await(nodeClient.connectedNodes)

                if (nodes.isEmpty()) {
                    Log.w(TAG,"연결된 모바일 기기가 없습니다")
                    return@execute
                }

                val messageClient = Wearable.getMessageClient(context)

                nodes.forEach { node ->
                    messageClient
                        .sendMessage(node.id, "/sensor_data", message.toByteArray())
                        .addOnSuccessListener {
                            Log.d(TAG, "데이터 전송 성공: ${node.displayName}")
                        }
                        .addOnFailureListener { e ->
                            Log.e(TAG, "데이터 전송 실패 [${node.displayName}]: ${e.message}")
                        }
                }
            } catch (e: Exception){
                Log.e(TAG, "전송 중 예외 발생: ${e.message}", e)
            }
        }
    }

    fun sendBroadcastIntent(context: Context, data: SensorData) {
        val intent = android.content.Intent(ACTION_SENSOR_DATA).apply{
            setPackage(context.packageName)
            putExtra("heartRate", data.heartRate)
            putExtra("objectTemperature", data.objectTemperature)
            putExtra("ambientTemperature", data.ambientTemperature)
            putExtra("respiratoryRate", data.respiratoryRate)
        }
        context.sendBroadcast(intent)
        Log.d(TAG,"브로드캐스트 전송 완료")
    }

    private fun formatDataMessage(data: SensorData): String {
        return buildString {
            appendLine("Heart Rate: ${data.heartRate}")
            appendLine("Object Temperature: ${data.objectTemperature}")
            appendLine("Ambient Temperature: ${data.ambientTemperature}")
            appendLine("Respiratory Rate: ${data.respiratoryRate}")
        }
    }

    fun shutdown(){
        executor.shutdown()
    }

    companion object {
        private const val PATH_SENSOR_DATA = "/sensor_data"
        private const val ACTION_SENSOR_DATA = "com.example.wear.ACTION_SENSOR_DATA"
    }
}
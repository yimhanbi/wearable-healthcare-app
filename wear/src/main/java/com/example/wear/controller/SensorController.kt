package com.example.wear.controller

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import com.example.wear.controller.helper.PPGProcessor
import com.example.wear.controller.helper.SamsungHealthManager
import com.example.wear.model.SensorData
import com.example.wear.model.SensorModel

class SensorController(private val context: Context) {

    private val model = SensorModel()
    private val ppgProcessor = PPGProcessor()
    private lateinit var healthManager: SamsungHealthManager
    private val handler = Handler(Looper.getMainLooper())

    fun startTracking() {
        healthManager = SamsungHealthManager(
            context = context,
            onHeartRateReceived = { heartRate ->
                model.updateHeartRate(heartRate)
            },
            onAccelerometerReceived = { x, y, z ->

            },
            onTemperatureReceived = { objectTemp, ambientTemp ->
                model.updateTemperature(objectTemp, ambientTemp)
            },
            onPPGReceived = { ppgValues ->
                val (_, respiratoryRate) = ppgProcessor.processAndCalculateRespirationRate(ppgValues)
                model.updatePPG(respiratoryRate)
            },
            onConnectionFailed = {
                handler.postDelayed({
                    healthManager.connect()
                }, 5000L)
            }
        )

        healthManager.connect()
    }

    fun stopTracking() {
        handler.removeCallbacksAndMessages(null)
        if (::healthManager.isInitialized) {
            healthManager.disconnect()
        }
    }

    fun getSensorData(): LiveData<SensorData> = model.sensorData
}
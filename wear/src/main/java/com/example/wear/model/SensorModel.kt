package com.example.wear.model

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

class SensorModel{
    private val _sensorData = MutableLiveData<SensorData>()
    val sensorData: LiveData<SensorData> = _sensorData


    private var currentData = SensorData()

    fun updateHeartRate(heartRate: Int) {
        currentData = currentData.copy(heartRate = heartRate)
        _sensorData.postValue(currentData)
    }

    fun updateTemperature(objectTemp:Float, ambientTemp:Float) {
        currentData = currentData.copy(
            objectTemperature = objectTemp,
            ambientTemperature = ambientTemp
        )
        _sensorData.postValue(currentData)
    }

    fun updatePPG(respiratoryRate: Int) {
        currentData = currentData.copy(respiratoryRate = respiratoryRate)
        _sensorData.postValue(currentData)
    }

    fun getCurrnetData(): SensorData = currentData
}
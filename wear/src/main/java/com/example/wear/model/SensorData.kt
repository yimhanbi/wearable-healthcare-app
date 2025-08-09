package com.example.wear.model

    data class SensorData(
        val heartRate: Int = -1,
        val objectTemperature: Float = -1f,
        val ambientTemperature: Float = -1f,
        val respiratoryRate: Int = -1
    )

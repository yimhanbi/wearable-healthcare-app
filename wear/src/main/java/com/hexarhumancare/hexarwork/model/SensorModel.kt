package com.hexarhumancare.hexarwork.model

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
// import com.hexarhumancare.hexarwork.helper.TemperatureProcessor

class SensorModel {

	private val TAG = "SensorModel"

	private val _sensorData = MutableLiveData<SensorData>()
	val sensorData: LiveData<SensorData> = _sensorData

	private var currentData = SensorData()
	private val dataHistory = mutableListOf<SensorData>()

	// private val tempProcessor = TemperatureProcessor()

	fun updateHeartRate(heartRate: Int) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			heartRate = heartRate
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d(TAG, "심박수 업데이트: $heartRate")
	}

	fun updateTemperature(objectTemp: Float, ambientTemp: Float) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			objectTemperature = objectTemp,
			ambientTemperature = ambientTemp
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d(TAG, "체온 업데이트: Object=$objectTemp, Ambient=$ambientTemp")
	}

	fun updatePPG(respiratoryRate: Int) {

		Log.d(TAG, "업데이트 직전 RR = $respiratoryRate")
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			respiratoryRate = respiratoryRate
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d(TAG, "호흡수 업데이트: $respiratoryRate")
	}

	fun updatePPGAvg(ppgAvg: Float) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			ppgAvg = ppgAvg
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d(TAG, "PPG 평균 업데이트: $ppgAvg")
	}

	private fun addToHistory(data: SensorData) {
		if (data.isValid()) {
			dataHistory.add(data.copy())
		}
	}

	fun getCurrentData(): SensorData = currentData

	fun getDataHistory(): List<SensorData> = dataHistory.toList()

	fun clearHistory() {
		dataHistory.clear()
	}

	fun getDataCount(): Int = dataHistory.size
}

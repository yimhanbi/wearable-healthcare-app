package com.example.wear.model

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

class SensorModel {
    private val _sensorData = MutableLiveData<SensorData>()
    val sensorData: LiveData<SensorData> = _sensorData

    private var currentData = SensorData()
    
    // 수집된 데이터 히스토리 저장
    private val dataHistory = mutableListOf<SensorData>()

    	fun updateHeartRate(heartRate: Int) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			heartRate = heartRate
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d("SensorModel", "심박수 업데이트: $heartRate")
	}

    	fun updateTemperature(objectTemp: Float, ambientTemp: Float) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			objectTemperature = objectTemp,
			ambientTemperature = ambientTemp
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d("SensorModel", "체온 업데이트: Object=$objectTemp, Ambient=$ambientTemp")
	}

    	fun updatePPG(respiratoryRate: Int) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			respiratoryRate = respiratoryRate
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d("SensorModel", "호흡수 업데이트: $respiratoryRate")
	}
    
    	fun updatePPGAvg(ppgAvg: Float) {
		currentData = currentData.copy(
			timestamp = System.currentTimeMillis(),
			ppgAvg = ppgAvg
		)
		_sensorData.postValue(currentData)
		addToHistory(currentData)
		Log.d("SensorModel", "PPG 평균 업데이트: $ppgAvg")
	}
    
    /**
     * 데이터 히스토리에 추가
     */
    private fun addToHistory(data: SensorData) {
        if (data.isValid()) {
            dataHistory.add(data.copy()) // 복사본 추가
        }
    }
    
    /**
     * 현재 데이터 반환
     */
    fun getCurrentData(): SensorData = currentData
    
    /**
     * 수집된 데이터 히스토리 반환
     */
    fun getDataHistory(): List<SensorData> = dataHistory.toList()
    
    /**
     * 데이터 히스토리 초기화
     */
    fun clearHistory() {
        dataHistory.clear()
    }
    
    /**
     * 수집된 데이터 개수 반환
     */
    fun getDataCount(): Int = dataHistory.size
}
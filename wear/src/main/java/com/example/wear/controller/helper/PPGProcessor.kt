package com.example.wear.controller.helper

import android.util.Log
import kotlin.math.abs
import kotlin.math.cos

class PPGProcessor {
    private val TAG = "PPGProcessor"

    fun processAndCalculateRespirationRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0
    ): Pair<Float?, Int> {
        if (ppgValues.size < 32) {
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size}")
            return Pair(null, -1)
        }

        val avgPPG = ppgValues.average().toFloat()
        val respirationRate = estimateRespirationRateSimple(ppgValues, samplingRate)

        Log.d(TAG, "PPG 처리 완료 - Avg: $avgPPG, Resp: $respirationRate")
        return Pair(avgPPG, respirationRate)
    }

    // FFT 없이 피크 검출을 통한 호흡수 추정
    private fun estimateRespirationRateSimple(
        ppg: List<Double>,
        samplingRate: Double
    ): Int {
        if (ppg.size < 32) return -1
        Log.d(TAG, "PPG 데이터 크기: ${ppg.size}")

        // 이동 평균을 사용한 스무딩
        val smoothed = movingAverage(ppg, 5)

        // 피크 감지
        val peaks = findPeaks(smoothed)

        if (peaks.size < 2) return -1

        // 평균 피크 간격 계산
        var totalInterval = 0.0
        for (i in 1 until peaks.size) {
            totalInterval += peaks[i] - peaks[i - 1]
        }

        val avgInterval = totalInterval / (peaks.size - 1)
        val breathsPerSample = 1.0 / avgInterval
        val breathsPerSecond = breathsPerSample * samplingRate
        val breathsPerMinute = (breathsPerSecond * 60).toInt()

        return breathsPerMinute.coerceIn(6, 30)
    }

    private fun movingAverage(data: List<Double>, windowSize: Int): List<Double> {
        val result = mutableListOf<Double>()
        for (i in data.indices) {
            val start = maxOf(0, i - windowSize / 2)
            val end = minOf(data.size, i + windowSize / 2 + 1)
            val avg = data.subList(start, end).average()
            result.add(avg)
        }
        return result
    }

    private fun findPeaks(data: List<Double>): List<Int> {
        val peaks = mutableListOf<Int>()
        val threshold = data.average()

        for (i in 1 until data.size - 1) {
            if (data[i] > threshold &&
                data[i] > data[i - 1] &&
                data[i] > data[i + 1]) {
                peaks.add(i)
            }
        }

        return peaks
    }
}
package com.example.wear.controller.helper

// Android 로깅을 위한 Log 클래스 임포트
import android.util.Log
import kotlin.math.abs
import kotlin.math.sqrt
import org.jtransforms.fft.DoubleFFT_1D

// PPG(Photoplethysmography) 신호를 처리하여 심박수와 호흡수를 계산하는 클래스
class PPGProcessor {
    private val TAG = "PPGProcessor"

    // 이전 호흡수(EMA 스무딩용)
    private var lastRespirationBpm: Double? = null

    /**
     * PPG 데이터로부터 심박수를 계산 (PPG Avg는 RMS 진폭으로 반환)
     */
    fun processAndCalculateHeartRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0,
        onDemandStartTime: Long = System.currentTimeMillis()
    ): Pair<Float?, Int> {
        if (ppgValues.size < 250) {
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size} (최소 250개 필요)")
            return Pair(null, -1)
        }

        // 전처리: 베이스라인 제거 + 표준화 + 클리핑
        val preprocessed = preprocess(ppgValues, samplingRate)
        val rmsValue = computeRms(preprocessed)
        val rms = if (rmsValue.isFinite()) rmsValue.coerceIn(0.0, 5.0).toFloat() else 0f

        val heartRate = estimateHeartRateRobust(preprocessed, samplingRate, onDemandStartTime)
        Log.d(TAG, "PPG 처리 완료 - RMS: $rms, HR: $heartRate")
        return Pair(rms, heartRate)
    }

    /**
     * PPG 데이터로부터 호흡수를 계산 (FFT 기반 0.1~0.5Hz)
     */
    fun processAndCalculateRespirationRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0,
        onDemandStartTime: Long = System.currentTimeMillis()
    ): Pair<Float?, Int> {
        if (ppgValues.size < 200) { // 250 → 200으로 조정
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size} (최소 200개 필요)")
            return Pair(null, -1)
        }

        Log.d(TAG, "호흡수 계산 시작: ${ppgValues.size}개 데이터, 샘플링레이트: ${samplingRate}Hz")
        
        val preprocessed = preprocess(ppgValues, samplingRate)
        val rmsValue = computeRms(preprocessed)
        val rms = if (rmsValue.isFinite()) rmsValue.coerceIn(0.0, 5.0).toFloat() else 0f
        
        Log.d(TAG, "전처리 완료 - RMS: $rms")
        
        val respirationRate = estimateRespirationRateFFT(preprocessed, samplingRate)
        
        Log.d(TAG, "호흡수 계산 완료 - RMS: $rms, 호흡수: $respirationRate brpm")
        
        if (respirationRate !in 8..40) {
            Log.w(TAG, "⚠️ 호흡수가 비정상 범위: $respirationRate brpm (정상: 8-40)")
        }
        
        return Pair(rms, respirationRate)
    }

    fun processAndGetPeakTimes(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0,
        onDemandStartTime: Long = System.currentTimeMillis()
    ): List<Pair<Int, Long>> {
        if (ppgValues.size < 250) return emptyList()
        val preprocessed = preprocess(ppgValues, samplingRate)
        val peaks = findPeaksRobust(preprocessed, samplingRate)
        val peakTimes = calculatePeakTimes(peaks, samplingRate, onDemandStartTime)
        return peaks.zip(peakTimes)
    }

    private fun calculatePeakTimes(
        peaks: List<Int>,
        samplingRate: Double,
        onDemandStartTime: Long
    ): List<Long> {
        return peaks.map { idx ->
            val t = idx.toDouble() / samplingRate
            onDemandStartTime + (t * 1000).toLong()
        }
    }

    /** 전처리: 베이스라인 제거(이동평균), 표준화, 이상치 클리핑 */
    private fun preprocess(ppg: List<Double>, samplingRate: Double): List<Double> {
        val detrended = detrendWithMovingAverage(ppg, (samplingRate * 2).toInt().coerceAtLeast(5))
        val mean = detrended.average()
        val std = sqrt(detrended.map { (it - mean) * (it - mean) }.average().coerceAtLeast(1e-12))
        val z = detrended.map { (it - mean) / std }
        // 이상치 클리핑 (±3표준편차)
        return z.map { it.coerceIn(-3.0, 3.0) }
    }

    private fun detrendWithMovingAverage(data: List<Double>, window: Int): List<Double> {
        val half = window / 2
        val out = DoubleArray(data.size)
        var sum = 0.0
        // 초기 윈도우 준비
        for (i in 0 until data.size) {
            val start = (i - half).coerceAtLeast(0)
            val end = (i + half).coerceAtMost(data.size - 1)
            val len = end - start + 1
            var s = 0.0
            var j = start
            while (j <= end) { s += data[j]; j++ }
            val avg = s / len
            out[i] = data[i] - avg
        }
        return out.toList()
    }

    private fun computeRms(data: List<Double>): Double {
        val meanSq = data.map { it * it }.average()
        return sqrt(meanSq)
    }

    /** 심박수: 더 견고한 피크 검출(동적 임계값 + 불응기간) */
    private fun estimateHeartRateRobust(
        ppg: List<Double>,
        samplingRate: Double,
        onDemandStartTime: Long
    ): Int {
        if (ppg.size < 250) return -1
        val peaks = findPeaksRobust(ppg, samplingRate)
        if (peaks.size < 2) return -1
        val ibisSec = (1 until peaks.size).map { (peaks[it] - peaks[it - 1]) / samplingRate }
        val valid = ibisSec.filter { it in 0.3..2.0 }
        if (valid.isEmpty()) return -1
        val avgHr = (valid.map { 60.0 / it }.average()).toInt()
        return avgHr.coerceIn(40, 200)
    }

    private fun findPeaksRobust(data: List<Double>, samplingRate: Double): List<Int> {
        val mean = data.average()
        val std = sqrt(data.map { (it - mean) * (it - mean) }.average().coerceAtLeast(1e-12))
        val threshold = mean + 0.5 * std
        val minDistance = (samplingRate * 0.3).toInt().coerceAtLeast(1) // 300ms 불응기간

        val peaks = mutableListOf<Int>()
        var lastPeak = -minDistance
        for (i in 1 until data.size - 1) {
            if (data[i] > threshold && data[i] > data[i - 1] && data[i] > data[i + 1]) {
                if (i - lastPeak >= minDistance) {
                    peaks.add(i)
                    lastPeak = i
                }
            }
        }
        return peaks
    }

    /** 호흡수: FFT 기반(0.1~0.5 Hz) + EMA 스무딩 */
    private fun estimateRespirationRateFFT(ppg: List<Double>, samplingRate: Double): Int {
        val n = nextPow2(ppg.size)
        val windowed = hamming(ppg, n)
        val fft = DoubleArray(2 * n)
        for (i in windowed.indices) fft[2 * i] = windowed[i]
        val fftImpl = DoubleFFT_1D(n.toLong())
        fftImpl.complexForward(fft)

        // 파워 스펙트럼 계산
        val psd = DoubleArray(n / 2)
        for (k in 1 until n / 2) { // DC 제외
            val re = fft[2 * k]
            val im = fft[2 * k + 1]
            psd[k] = re * re + im * im
        }

        // 호흡 대역 0.1~0.5Hz (6~30 brpm)
        val fResMin = 0.1
        val fResMax = 0.5
        val binMin = ((fResMin / samplingRate) * n).toInt().coerceAtLeast(1)
        val binMax = ((fResMax / samplingRate) * n).toInt().coerceAtMost(n / 2 - 1)
        
        Log.d(TAG, "FFT 분석: n=$n, binMin=$binMin, binMax=$binMax, 주파수범위=${fResMin}~${fResMax}Hz")
        
        if (binMax <= binMin) {
            Log.w(TAG, "FFT 빈 범위 오류: binMin=$binMin, binMax=$binMax")
            return -1
        }

        var maxBin = -1
        var maxVal = 0.0
        for (k in binMin..binMax) {
            if (psd[k] > maxVal) {
                maxVal = psd[k]
                maxBin = k
            }
        }
        
        if (maxBin <= 0) {
            Log.w(TAG, "최대 파워 빈을 찾을 수 없음")
            return -1
        }

        val peakFreq = maxBin * samplingRate / n.toDouble() // Hz
        var bpm = (peakFreq * 60.0)
        
        Log.d(TAG, "FFT 결과: 최대빈=$maxBin, 주파수=${String.format("%.3f", peakFreq)}Hz, 원본호흡수=${String.format("%.1f", bpm)} brpm")

        // EMA 스무딩 (alpha=0.4)
        val beforeSmoothing = bpm
        lastRespirationBpm = if (lastRespirationBpm == null) bpm else 0.4 * bpm + 0.6 * lastRespirationBpm!!
        bpm = lastRespirationBpm!!
        
        Log.d(TAG, "EMA 스무딩: ${String.format("%.1f", beforeSmoothing)} → ${String.format("%.1f", bpm)} brpm")

        val finalBpm = bpm.toInt().coerceIn(8, 40)
        if (finalBpm != bpm.toInt()) {
            Log.w(TAG, "호흡수 범위 클리핑: ${String.format("%.1f", bpm)} → $finalBpm brpm")
        }
        
        return finalBpm
    }

    private fun nextPow2(x: Int): Int {
        var n = 1
        while (n < x) n = n shl 1
        return n
    }

    private fun hamming(data: List<Double>, nOut: Int): DoubleArray {
        val n = data.size
        val out = DoubleArray(nOut)
        val N = n - 1.0
        for (i in 0 until n) {
            val w = 0.54 - 0.46 * kotlin.math.cos(2.0 * Math.PI * i / N)
            out[i] = data[i] * w
        }
        // zero-pad 나머지
        for (i in n until nOut) out[i] = 0.0
        return out
    }
}
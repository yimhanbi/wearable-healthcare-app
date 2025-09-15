package com.hexarhumancare.hexarwork.controller.helper

import android.util.Log
import kotlin.math.abs
import kotlin.math.sqrt
import org.jtransforms.fft.DoubleFFT_1D

/**
 * PPG 처리기 — HR: 피크 기반 + EMA,
 * RR: Welch PSD + EMA + 급격 변화 안정화
 */
class PPGProcessor {

    private val TAG = "PPGProcessor"

    // 이전 HR/RR/PPG (EMA 스무딩용)
    private var lastHeartRate: Double? = null
    private var lastRespirationBpm: Double? = null
    private var lastPpgAvg: Float? = null

    /**
     * 심박수 계산 (피크 기반 + EMA)
     */
    fun processAndCalculateHeartRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0
    ): Pair<Float?, Int> {
        if (ppgValues.size < 200) {
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size} (최소 200개 필요)")
            return Pair(null, -1)
        }

        val preprocessed = preprocess(ppgValues, samplingRate)

        // PPG 평균값 계산 및 EMA
        val rawPpgAvg = preprocessed.map { abs(it) }.average().toFloat().coerceIn(0f, 5f)
        val ppgAvg = lastPpgAvg?.let { it + 0.4f * (rawPpgAvg - it) } ?: rawPpgAvg
        lastPpgAvg = ppgAvg

        // 심박수 계산
        var hr = estimateHeartRateRobust(preprocessed, samplingRate).toDouble()
        hr = if (lastHeartRate == null) hr else 0.5 * hr + 0.5 * lastHeartRate!!
        lastHeartRate = hr

        return Pair(ppgAvg, hr.toInt().coerceIn(40, 200))
    }

    /**
     * 호흡수 계산: Welch PSD + EMA + 급격 변화 안정화
     */
    fun processAndCalculateRespirationRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0
    ): Pair<Float?, Int> {
        val minSamples = (samplingRate * 15).toInt().coerceAtLeast(200)
        if (ppgValues.size < minSamples) {
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size} (권장 최소 ${minSamples}개)")
            return Pair(null, -1)
        }

        val preprocessed = preprocess(ppgValues, samplingRate)
        val rmsValue = computeRms(preprocessed).coerceIn(0.0, 5.0).toFloat()

        var rr = estimateRespirationRateWelch(preprocessed, samplingRate).toDouble()
        if (rr <= 0) return Pair(rmsValue, -1)

        // EMA 스무딩
        rr = if (lastRespirationBpm == null) rr else 0.4 * rr + 0.6 * lastRespirationBpm!!

        // 급격한 튀는 값 방지 (허용 오차 5 bpm)
        if (lastRespirationBpm != null && abs(rr - lastRespirationBpm!!) > 5) {
            rr = lastRespirationBpm!!
        }
        lastRespirationBpm = rr

        return Pair(rmsValue, rr.toInt().coerceIn(8, 40))
    }

    // ---------------------- 내부 처리 함수 ----------------------

    private fun preprocess(ppg: List<Double>, samplingRate: Double): List<Double> {
        // Detrend Moving Average 구간 비활성화
        // val detrended = detrendWithMovingAverage(ppg, (samplingRate * 2).toInt().coerceAtLeast(5))
        // val mean = detrended.average()
        // val std = sqrt(detrended.map { (it - mean) * (it - mean) }.average().coerceAtLeast(1e-12))
        // return detrended.map { ((it - mean) / std).coerceIn(-3.0, 3.0) }

        // 대신 원신호에 대해 표준화만 수행
        val mean = ppg.average()
        val std = sqrt(ppg.map { (it - mean) * (it - mean) }.average().coerceAtLeast(1e-12))
        return ppg.map { ((it - mean) / std).coerceIn(-3.0, 3.0) }
    }

    // private fun detrendWithMovingAverage(data: List<Double>, window: Int): List<Double> {
    //     val half = window / 2
    //     return List(data.size) { i ->
    //         val start = (i - half).coerceAtLeast(0)
    //         val end = (i + half).coerceAtMost(data.size - 1)
    //
    //         // TODO 이러면 data[i]에 data[start:end+1].average() 값이 들어가?
    //         data[i] - data.subList(start, end + 1).average()
    //     }
    // }

    private fun computeRms(data: List<Double>): Double =
        sqrt(data.map { it * it }.average())

    // ---------------------- HR ----------------------
    private fun estimateHeartRateRobust(ppg: List<Double>, samplingRate: Double): Int {
        val peaks = findPeaksRobust(ppg, samplingRate)
        if (peaks.size < 2) return -1
        val ibisSec = (1 until peaks.size).map { (peaks[it] - peaks[it - 1]) / samplingRate }
        val valid = ibisSec.filter { it in 0.3..2.0 }
        if (valid.isEmpty()) return -1
        return valid.map { 60.0 / it }.average().toInt()
    }

    private fun findPeaksRobust(data: List<Double>, samplingRate: Double): List<Int> {
        val mean = data.average()
        val std = sqrt(data.map { (it - mean) * (it - mean) }.average())
        val threshold = mean + 0.4 * std
        val minDistance = (samplingRate * 0.35).toInt().coerceAtLeast(1)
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

    // ---------------------- RR ----------------------
    private fun estimateRespirationRateWelch(ppg: List<Double>, samplingRate: Double): Int {
        val absSig = ppg.map { abs(it) }
        val envelope = movingAverage(absSig, (samplingRate * 1.5).toInt().coerceAtLeast(3))
        val segLen = (samplingRate * 8).toInt().coerceAtLeast(64)
        val overlap = segLen / 2
        val (freqs, psd) = welch(envelope, samplingRate, segLen, overlap)
        if (freqs.isEmpty()) return -1

        val fRange = 0.1..0.6 // 6–36 bpm
        val binMin = freqs.indexOfFirst { it >= fRange.start }.takeIf { it >= 1 } ?: 1
        val binMax = freqs.indexOfLast { it <= fRange.endInclusive }.takeIf { it > binMin } ?: (freqs.size - 1)
        if (binMax <= binMin) return -1

        var maxIdx = binMin
        for (i in binMin..binMax) if (psd[i] > psd[maxIdx]) maxIdx = i
        val fPeak = parabolicPeakFreq(freqs, psd, maxIdx)
        return (fPeak * 60).toInt()
    }

    private fun movingAverage(x: List<Double>, win: Int): List<Double> {
        val out = DoubleArray(x.size)
        var sum = 0.0
        for (i in x.indices) {
            sum += x[i]
            if (i >= win) sum -= x[i - win]
            out[i] = sum / minOf(i + 1, win)
        }
        return out.toList()
    }

    private fun welch(
        x: List<Double>, fs: Double, segLen: Int, overlap: Int
    ): Pair<DoubleArray, DoubleArray> {
        if (x.size < segLen) return Pair(DoubleArray(0), DoubleArray(0))
        val step = (segLen - overlap).coerceAtLeast(1)
        val nfft = nextPow2(segLen)
        val half = nfft / 2
        val psdAcc = DoubleArray(half + 1)
        var count = 0

        val win = DoubleArray(segLen) { i -> 0.5 * (1 - kotlin.math.cos(2.0 * Math.PI * i / (segLen - 1))) }
        val winNorm = win.map { it * it }.sum()

        var start = 0
        while (start + segLen <= x.size) {
            val segment = x.subList(start, start + segLen).mapIndexed { i, v -> v * win[i] }.toDoubleArray()
            val fft = DoubleFFT_1D(nfft.toLong())
            val fftData = DoubleArray(nfft * 2)
            for (i in segment.indices) fftData[2 * i] = segment[i]
            fft.realForwardFull(fftData)
            for (k in 0..half) {
                val re = fftData[2 * k]; val im = fftData[2 * k + 1]
                psdAcc[k] += (re * re + im * im) / (fs * winNorm)
            }
            count++; start += step
        }
        if (count == 0) return Pair(DoubleArray(0), DoubleArray(0))
        val freqs = DoubleArray(half + 1) { it * fs / nfft }
        return Pair(freqs, psdAcc.map { it / count }.toDoubleArray())
    }

    private fun parabolicPeakFreq(freqs: DoubleArray, psd: DoubleArray, idx: Int): Double {
        if (idx <= 0 || idx >= psd.size - 1) return freqs[idx]
        val alpha = psd[idx - 1]; val beta = psd[idx]; val gamma = psd[idx + 1]
        val p = 0.5 * (alpha - gamma) / (alpha - 2 * beta + gamma)
        return freqs[idx] + p * (freqs[1] - freqs[0])
    }

    private fun nextPow2(n: Int): Int {
        var v = 1; while (v < n) v = v shl 1
        return v
    }
}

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

        // HR 동적 필터 + 범위 통일
        if (lastHeartRate != null) {
            val deltaThreshold = when {
                lastHeartRate!! > 120 -> 50
                lastHeartRate!! > 80 -> 40
                else -> 30
            }
            if (abs(hr - lastHeartRate!!) > deltaThreshold) {
                Log.d(TAG, "심박수 튐 감지: ${lastHeartRate} → $hr (Δ=${abs(hr - lastHeartRate!!)} > $deltaThreshold)")
                hr = lastHeartRate!!  // 여전히 안전장치는 유지
            }
        }

//        hr = if (lastHeartRate == null) hr else 0.3 * hr + 0.7 * lastHeartRate!!

        lastHeartRate = hr.coerceIn(40.0, 200.0)

        return Pair(ppgAvg, lastHeartRate!!.toInt())
    }

    /**
     * 호흡수 계산: 다중 방법론 기반 고급 알고리즘
     * - Envelope extraction + FFT
     * - Autocorrelation method
     * - Zero-crossing detection
     * - 결과 융합 및 검증
     */
    fun processAndCalculateRespirationRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0
    ): Pair<Float?, Int> {
        val minSamples = (samplingRate * 60).toInt().coerceAtLeast(1500)
        if (ppgValues.size < minSamples) {
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size} (권장 최소 ${minSamples}개)")
            return Pair(null, -1)
        }

        val preprocessed = preprocess(ppgValues, samplingRate)
        val rmsValue = computeRms(preprocessed).coerceIn(0.0, 5.0).toFloat()

        // 다중 방법론으로 호흡수 추정
        val rrResults = mutableListOf<Double>()
        
        // 1. Envelope + FFT 방법
        val rr1 = estimateRespirationRateEnvelopeFFT(preprocessed, samplingRate)
        if (rr1 > 0) rrResults.add(rr1)
        
        // 2. Autocorrelation 방법
        val rr2 = estimateRespirationRateAutocorr(preprocessed, samplingRate)
        if (rr2 > 0) rrResults.add(rr2)
        
        // 3. Zero-crossing 방법
        val rr3 = estimateRespirationRateZeroCrossing(preprocessed, samplingRate)
        if (rr3 > 0) rrResults.add(rr3)
        
        // 4. 기존 Welch 방법 (백업)
        val rr4 = estimateRespirationRateWelch(preprocessed, samplingRate).toDouble()
        if (rr4 > 0) rrResults.add(rr4)

        if (rrResults.isEmpty()) {
            Log.d(TAG, "모든 호흡수 추정 방법 실패")
            return Pair(rmsValue, -1)
        }

        // 결과 융합: 중앙값 사용 (이상치에 강함)
//        val rr = rrResults.sorted().let { sorted ->
//            when {
//                sorted.size == 1 -> sorted[0]
//                sorted.size % 2 == 1 -> sorted[sorted.size / 2]
//                else -> (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
//            }
//        }

        val rr = rr3

        Log.d(TAG, "RR 추정 결과: $rrResults -> 최종: $rr")

        // EMA 스무딩 (더 강한 스무딩)
        val smoothedRR = if (lastRespirationBpm == null) rr else 0.3 * rr + 0.7 * lastRespirationBpm!!

        // 급격한 변화 방지 (허용 오차 8 bpm으로 완화)
        val finalRR = if (lastRespirationBpm != null && abs(smoothedRR - lastRespirationBpm!!) > 8) {
            lastRespirationBpm!!
        } else {
            smoothedRR
        }

        lastRespirationBpm = finalRR
        val result = finalRR.toInt().coerceIn(8, 40)
        Log.d(TAG, "최종 RR: $result bpm")

        return Pair(rmsValue, result)
    }

    // ---------------------- 내부 처리 함수 ----------------------

    private fun preprocess(ppg: List<Double>, samplingRate: Double): List<Double> {
        // Detrend Moving Average 구간 비활성화
        val detrended = detrendWithMovingAverage(ppg, (samplingRate * 2).toInt().coerceAtLeast(5))
        val mean = detrended.average()
        val std = sqrt(detrended.map { (it - mean) * (it - mean) }.average().coerceAtLeast(1e-12))
         return detrended.map { ((it - mean) / std).coerceIn(-3.0, 3.0) }

        // 대신 원신호에 대해 표준화만 수행
//        val mean = ppg.average()
//        val std = sqrt(ppg.map { (it - mean) * (it - mean) }.average().coerceAtLeast(1e-12))
//        return ppg.map { ((it - mean) / std).coerceIn(-3.0, 3.0) }
    }

    private fun detrendWithMovingAverage(data: List<Double>, window: Int): List<Double> {
        //val half = window / 2
         return List(data.size) { i ->
            val start = (i - window).coerceAtLeast(0)
            val end = (i ).coerceAtMost(data.size - 1)

            data[i] - data.subList(start, end + 1).average() }
    }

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
        val threshold = mean + 0.3 * std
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

    // ---------------------- RR (고급 방법들) ----------------------
    
    /**
     * 1. Envelope extraction + FFT 방법
     * PPG 신호의 envelope을 추출하고 주파수 분석으로 호흡수 추정
     */
    private fun estimateRespirationRateEnvelopeFFT(ppg: List<Double>, samplingRate: Double): Double {
        try {
            // 1. Band-pass filter (0.1-0.5 Hz, 6-30 bpm)
            val filtered = bandPassFilter(ppg, 0.1, 0.5, samplingRate)
            
            // 2. Envelope extraction using Hilbert transform approximation
            val envelope = extractEnvelope(filtered)
            
            // 3. FFT on envelope
            val (freqs, psd) = computeFFTPSD(envelope, samplingRate)
            
            // 4. Find peak in respiratory range
            val rrRange = 0.1..0.5 // 6-30 bpm
            val binMin = freqs.indexOfFirst { it >= rrRange.start }.takeIf { it >= 0 } ?: 0
            val binMax = freqs.indexOfLast { it <= rrRange.endInclusive }.takeIf { it > binMin } ?: (freqs.size - 1)
            
            if (binMax <= binMin) return -1.0
            
            var maxIdx = binMin
            for (i in binMin..binMax) {
                if (psd[i] > psd[maxIdx]) maxIdx = i
            }
            
            val peakFreq = freqs[maxIdx]
            val rr = peakFreq * 60.0 // Convert to bpm
            
            return if (rr in 6.0..30.0) rr else -1.0
        } catch (e: Exception) {
            Log.e(TAG, "Envelope FFT method failed: ${e.message}")
            return -1.0
        }
    }
    
    /**
     * 2. Autocorrelation 방법
     * 신호의 자기상관을 이용하여 주기성 추출
     */
    private fun estimateRespirationRateAutocorr(ppg: List<Double>, samplingRate: Double): Double {
        try {
            // 1. Band-pass filter
            val filtered = bandPassFilter(ppg, 0.1, 0.5, samplingRate)
            
            // 2. Compute autocorrelation
            val autocorr = computeAutocorrelation(filtered)
            
            // 3. Find peaks in respiratory range
            val minPeriod = (samplingRate / 0.5).toInt() // 0.5 Hz = 30 bpm
            val maxPeriod = (samplingRate / 0.1).toInt() // 0.1 Hz = 6 bpm
            
            var bestPeriod = -1
            var maxCorr = 0.0
            
            for (i in minPeriod..minOf(maxPeriod, autocorr.size - 1)) {
                if (autocorr[i] > maxCorr) {
                    maxCorr = autocorr[i]
                    bestPeriod = i
                }
            }
            
            if (bestPeriod <= 0) return -1.0
            
            val rr = 60.0 * samplingRate / bestPeriod
            return if (rr in 6.0..30.0) rr else -1.0
        } catch (e: Exception) {
            Log.e(TAG, "Autocorrelation method failed: ${e.message}")
            return -1.0
        }
    }
    
    /**
     * 3. Zero-crossing 방법
     * 신호의 zero-crossing을 이용하여 주기성 추출
     */
    private fun estimateRespirationRateZeroCrossing(ppg: List<Double>, samplingRate: Double): Double {
        try {
            // 1. Band-pass filter
            val filtered = bandPassFilter(ppg, 0.1, 0.5, samplingRate)
            
            // 2. Find zero crossings
            val crossings = findZeroCrossings(filtered)
            
            if (crossings.size < 2) return -1.0
            
            // 3. Calculate intervals between crossings
            val intervals = (1 until crossings.size).map { 
                (crossings[it] - crossings[it - 1]) / samplingRate 
            }.filter { it in 1.0..10.0 } // 6-60 bpm range
            
            if (intervals.isEmpty()) return -1.0
            
            // 4. Use median interval for stability
            val medianInterval = intervals.sorted().let { sorted ->
                if (sorted.size % 2 == 1) sorted[sorted.size / 2]
                else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
            }
            
            val rr = 60.0 / medianInterval
            return if (rr in 6.0..30.0) rr else -1.0
        } catch (e: Exception) {
            Log.e(TAG, "Zero-crossing method failed: ${e.message}")
            return -1.0
        }
    }
    
    // ---------------------- RR (기존 Welch 방법) ----------------------
    private fun estimateRespirationRateWelch(ppg: List<Double>, samplingRate: Double): Int {
        val absSig = ppg.map { abs(it) }
        val amplified = absSig.map {it * 3.0}
        val envelope = movingAverage(amplified, (samplingRate * 1.0).toInt().coerceAtLeast(3))
        val segLen = (samplingRate * 15).toInt().coerceAtLeast(128)
        val overlap = segLen / 2
        val (freqs, psdRaw) = welch(envelope, samplingRate, segLen, overlap)
        if (freqs.isEmpty()) return -1

        val psdMin = psdRaw.minOrNull() ?: 0.0
        val psd = psdRaw.map { it - psdMin}

        val fRange = 0.1..0.6 // 6–36 bpm
        val binMin = freqs.indexOfFirst { it >= fRange.start }.takeIf { it >= 1 } ?: 1
        val binMax = freqs.indexOfLast { it <= fRange.endInclusive }.takeIf { it > binMin } ?: (freqs.size - 1)
        if (binMax <= binMin) return -1

        var maxIdx = binMin
        for (i in binMin..binMax) if (psd[i] > psd[maxIdx]) maxIdx = i
        val fPeak = parabolicPeakFreq(freqs, psd.toDoubleArray(), maxIdx)
        Log.d(TAG, "fPeak=$fPeak")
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
    
    // ---------------------- 고급 RR 방법을 위한 헬퍼 함수들 ----------------------
    
    /**
     * Band-pass filter 구현 (간단한 Butterworth 필터 근사)
     */
    private fun bandPassFilter(signal: List<Double>, lowCut: Double, highCut: Double, samplingRate: Double): List<Double> {
        val nyquist = samplingRate / 2.0
        val lowNorm = lowCut / nyquist
        val highNorm = highCut / nyquist
        
        // 간단한 moving average 기반 필터 (실제로는 더 정교한 필터가 필요)
        val windowSize = (samplingRate / (highCut - lowCut)).toInt().coerceAtLeast(3)
        return movingAverage(signal, windowSize)
    }
    
    /**
     * Envelope extraction using Hilbert transform approximation
     */
    private fun extractEnvelope(signal: List<Double>): List<Double> {
        // Hilbert transform 근사: 신호의 절댓값 + 이동평균
        val absSignal = signal.map { abs(it) }
        val windowSize = maxOf(3, signal.size / 20)
        return movingAverage(absSignal, windowSize)
    }
    
    /**
     * FFT PSD 계산
     */
    private fun computeFFTPSD(signal: List<Double>, samplingRate: Double): Pair<DoubleArray, DoubleArray> {
        val n = signal.size
        val nfft = nextPow2(n)
        val fft = DoubleFFT_1D(nfft.toLong())
        val fftData = DoubleArray(nfft * 2)
        
        // Zero-padding
        for (i in signal.indices) {
            fftData[2 * i] = signal[i]
        }
        
        fft.realForwardFull(fftData)
        
        val freqs = DoubleArray(nfft / 2 + 1) { it * samplingRate / nfft }
        val psd = DoubleArray(nfft / 2 + 1)
        
        for (k in 0..nfft / 2) {
            val re = fftData[2 * k]
            val im = fftData[2 * k + 1]
            psd[k] = re * re + im * im
        }
        
        return Pair(freqs, psd)
    }
    
    /**
     * Autocorrelation 계산
     */
    private fun computeAutocorrelation(signal: List<Double>): DoubleArray {
        val n = signal.size
        val autocorr = DoubleArray(n)
        
        for (lag in 0 until n) {
            var sum = 0.0
            var count = 0
            for (i in 0 until n - lag) {
                sum += signal[i] * signal[i + lag]
                count++
            }
            autocorr[lag] = if (count > 0) sum / count else 0.0
        }
        
        return autocorr
    }
    
    /**
     * Zero-crossing detection
     */
    private fun findZeroCrossings(signal: List<Double>): List<Int> {
        val crossings = mutableListOf<Int>()
        val mean = signal.average()
        
        for (i in 1 until signal.size) {
            if ((signal[i - 1] - mean) * (signal[i] - mean) < 0) {
                crossings.add(i)
            }
        }
        
        return crossings
    }
}

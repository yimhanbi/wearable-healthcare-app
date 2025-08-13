package com.example.wear.controller.helper

// Android 로깅을 위한 Log 클래스 임포트
import android.util.Log
// 절댓값 계산을 위한 abs 함수 임포트 (현재 미사용)
import kotlin.math.abs
// 코사인 함수 임포트 (현재 미사용)
import kotlin.math.cos

// PPG(Photoplethysmography) 신호를 처리하여 심박수와 호흡수를 계산하는 클래스
class PPGProcessor {
    // 로그 태그 정의 - 디버깅 시 이 클래스의 로그를 식별하기 위함
    private val TAG = "PPGProcessor"

    /**
     * PPG 데이터로부터 심박수를 계산하는 메인 함수
     * @param ppgValues PPG 원시 데이터 리스트
     * @param samplingRate 샘플링 주파수 (기본값: 25Hz - 갤럭시 워치 표준)
     * @param onDemandStartTime 측정 시작 시간 (밀리초, 기본값: 현재 시간)
     * @return 평균 PPG 값과 심박수의 쌍 (실패 시 null, -1)
     */
    fun processAndCalculateHeartRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0,
        onDemandStartTime: Long = System.currentTimeMillis()
    ): Pair<Float?, Int> {
        // 최소 필요 데이터 검증: 750개 (30초 분량) 미만이면 측정 불가
        if (ppgValues.size < 750) {
            // 데이터 부족 상황을 로그에 기록
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size}")
            // 실패를 나타내는 null, -1 반환
            return Pair(null, -1)
        }

        // PPG 신호의 전체 평균값 계산 (DC 성분, 기준선 역할)
        val avgPPG = ppgValues.average().toFloat()
        // 실제 심박수 추정 알고리즘 호출
        val heartRate = estimateHeartRate(ppgValues, samplingRate, onDemandStartTime)

        // 처리 완료 로그 출력 (디버깅용)
        Log.d(TAG, "PPG 처리 완료 - Avg: $avgPPG, HR: $heartRate")
        // 평균 PPG 값과 계산된 심박수 반환
        return Pair(avgPPG, heartRate)
    }

    /**
     * PPG 데이터로부터 호흡수를 계산하는 함수
     * @param ppgValues PPG 원시 데이터 리스트
     * @param samplingRate 샘플링 주파수
     * @param onDemandStartTime 측정 시작 시간
     * @return 평균 PPG 값과 호흡수의 쌍
     */
    fun processAndCalculateRespirationRate(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0,
        onDemandStartTime: Long = System.currentTimeMillis()
    ): Pair<Float?, Int> {
        // 호흡수 계산도 최소 30초 데이터 필요 (호흡은 심박보다 느림)
        if (ppgValues.size < 750) {
            Log.d(TAG, "PPG 데이터 부족: ${ppgValues.size}")
            return Pair(null, -1)
        }

        // PPG 평균값 계산
        val avgPPG = ppgValues.average().toFloat()
        // 호흡수 추정 알고리즘 호출
        val respirationRate = estimateRespirationRateSimple(ppgValues, samplingRate, onDemandStartTime)

        Log.d(TAG, "PPG 처리 완료 - Avg: $avgPPG, Resp: $respirationRate")
        return Pair(avgPPG, respirationRate)
    }

    /**
     * 피크 인덱스와 해당 실제 시간을 함께 반환하는 함수
     * @param ppgValues PPG 데이터
     * @param samplingRate 샘플링 주파수
     * @param onDemandStartTime 측정 시작 시간
     * @return 피크 인덱스와 실제 발생 시간의 쌍들의 리스트
     */
    fun processAndGetPeakTimes(
        ppgValues: List<Double>,
        samplingRate: Double = 25.0,
        onDemandStartTime: Long = System.currentTimeMillis()
    ): List<Pair<Int, Long>> {
        // 데이터 부족 시 빈 리스트 반환
        if (ppgValues.size < 750) return emptyList()

        // 노이즈 제거를 위한 이동평균 적용
        val smoothed = movingAverage(ppgValues, 5)
        // 스무딩된 신호에서 피크 검출
        val peaks = findPeaks(smoothed)
        // 각 피크의 실제 발생 시간 계산
        val peakTimes = calculatePeakTimes(peaks, samplingRate, onDemandStartTime)

        // 피크 인덱스와 시간을 쌍으로 묶어서 반환
        return peaks.zip(peakTimes)
    }

    /**
     * 피크 인덱스들을 실제 발생 시간으로 변환하는 함수
     * @param peaks 피크 인덱스들의 리스트
     * @param samplingRate 샘플링 주파수
     * @param onDemandStartTime 측정 시작 시간
     * @return 각 피크의 실제 발생 시간 리스트 (밀리초)
     */
    private fun calculatePeakTimes(
        peaks: List<Int>,
        samplingRate: Double,
        onDemandStartTime: Long
    ): List<Long> {
        // 각 피크 인덱스를 실제 시간으로 변환
        return peaks.map { peakIndex ->
            // 인덱스를 시간(초)으로 변환: 인덱스 0 = 측정 시작 시점, 인덱스 749 = 30초 후
            val peakTimeFromStart = peakIndex.toDouble() / samplingRate
            
            // 실제 피크 시간 = 측정시작시간 + 피크상대시간
            // 예: 15초째 피크 -> 측정시작시간 + 15초
            val peakActualTime = onDemandStartTime + (peakTimeFromStart * 1000).toLong()
            
            peakActualTime
        }
    }

    /**
     * 실제 심박수를 계산하는 핵심 알고리즘
     * @param ppg PPG 데이터
     * @param samplingRate 샘플링 주파수
     * @param onDemandStartTime 측정 시작 시간
     * @return 계산된 심박수 (bpm, 실패 시 -1)
     */
    private fun estimateHeartRate(
        ppg: List<Double>,
        samplingRate: Double,
        onDemandStartTime: Long
    ): Int {
        // 내부 함수에서도 데이터 크기 재검증 (이중 안전장치)
        if (ppg.size < 750) return -1
        // 처리할 데이터 크기 로그 출력
        Log.d(TAG, "PPG 데이터 크기: ${ppg.size}")

        // 1단계: 노이즈 제거를 위한 이동평균 필터 적용
        val smoothed = movingAverage(ppg, 5)

        // 2단계: 스무딩된 신호에서 피크 검출
        val peaks = findPeaks(smoothed)
        // 검출된 피크 개수 로그 출력
        Log.d(TAG, "감지된 피크 개수: ${peaks.size}")

        // 3단계: 각 피크의 실제 발생 시간 계산
        val peakTimes = calculatePeakTimes(peaks, samplingRate, onDemandStartTime)
        // 피크 시간들을 읽기 쉬운 형태로 로그 출력
        Log.d(TAG, "피크 시간들: ${peakTimes.map { java.text.SimpleDateFormat("HH:mm:ss.SSS").format(java.util.Date(it)) }}")

        // 최소 2개 피크가 있어야 IBI 계산 가능
        if (peaks.size < 2) return -1

        // 4단계: IBI(Inter-Beat Interval) 계산
        val ibis = mutableListOf<Double>()
        // 연속된 피크들 사이의 간격을 초 단위로 계산
        for (j in 1 until peaks.size) {
            // (다음피크인덱스 - 이전피크인덱스) / 샘플링주파수 = 시간간격(초)
            val ibi = (peaks[j] - peaks[j - 1]) / samplingRate
            ibis.add(ibi)
        }

        Log.d(TAG, "전체 IBI 개수: ${ibis.size}")

        // 5단계: 생리학적으로 유효한 IBI만 필터링
        // 0.3초~2초 범위 = 30bpm~200bpm 심박수에 해당
        val validIBIs = ibis.filter { ibi -> ibi >= 0.3 && ibi <= 2.0 }
        Log.d(TAG, "유효한 IBI 개수: ${validIBIs.size}")

        // 유효한 IBI가 없으면 측정 실패
        if (validIBIs.isEmpty()) return -1

        // 6단계: 심박수 계산 - 60초를 IBI로 나누면 분당 박동수
        val heartRates = validIBIs.map { ibi -> 60.0 / ibi }
        // 모든 심박수들의 평균을 구해서 정수로 변환
        val avgHeartRate = heartRates.average().toInt()

        Log.d(TAG, "계산된 심박수: $avgHeartRate")
        
        // 7단계: 생리학적 범위로 제한 (40~200 bpm)
        return avgHeartRate.coerceIn(40, 200)
    }

    /**
     * FFT 없이 간단한 피크 검출로 호흡수를 추정하는 함수
     * @param ppg PPG 데이터
     * @param samplingRate 샘플링 주파수
     * @param onDemandStartTime 측정 시작 시간
     * @return 분당 호흡수 (실패 시 -1)
     */
    private fun estimateRespirationRateSimple(
        ppg: List<Double>,
        samplingRate: Double,
        onDemandStartTime: Long
    ): Int {
        // 데이터 크기 검증
        if (ppg.size < 750) return -1
        Log.d(TAG, "PPG 데이터 크기: ${ppg.size}")

        // 노이즈 제거
        val smoothed = movingAverage(ppg, 5)

        // 피크 검출 (호흡에 의한 PPG 변화 검출)
        val peaks = findPeaks(smoothed)

        // 디버깅용: 호흡 피크 시간들 출력
        val peakTimes = calculatePeakTimes(peaks, samplingRate, onDemandStartTime)
        Log.d(TAG, "호흡 피크 시간들: ${peakTimes.map { java.text.SimpleDateFormat("HH:mm:ss.SSS").format(java.util.Date(it)) }}")

        // 최소 2개 피크 필요
        if (peaks.size < 2) return -1

        // 평균 피크 간격 계산 (샘플 단위)
        var totalInterval = 0.0
        for (i in 1 until peaks.size) {
            totalInterval += peaks[i] - peaks[i - 1]
        }

        // 평균 간격 계산
        val avgInterval = totalInterval / (peaks.size - 1)
        // 샘플당 호흡수
        val breathsPerSample = 1.0 / avgInterval
        // 초당 호흡수
        val breathsPerSecond = breathsPerSample * samplingRate
        // 분당 호흡수로 변환
        val breathsPerMinute = (breathsPerSecond * 60).toInt()

        // 정상 호흡수 범위로 제한 (6~30회/분)
        return breathsPerMinute.coerceIn(6, 30)
    }

    /**
     * 이동평균 필터 - 노이즈 제거용
     * @param data 원본 데이터
     * @param windowSize 평균을 구할 윈도우 크기
     * @return 스무딩된 데이터
     */
    private fun movingAverage(data: List<Double>, windowSize: Int): List<Double> {
        val result = mutableListOf<Double>()
        // 각 데이터 포인트에 대해
        for (i in data.indices) {
            // 윈도우 시작점 계산 (배열 범위 벗어나지 않도록)
            val start = maxOf(0, i - windowSize / 2)
            // 윈도우 끝점 계산
            val end = minOf(data.size, i + windowSize / 2 + 1)
            // 윈도우 범위의 평균 계산
            val avg = data.subList(start, end).average()
            result.add(avg)
        }
        return result
    }

    /**
     * 간단한 피크 검출 알고리즘
     * @param data 스무딩된 PPG 데이터
     * @return 피크 인덱스들의 리스트
     */
    private fun findPeaks(data: List<Double>): List<Int> {
        val peaks = mutableListOf<Int>()
        // 전체 데이터의 평균을 임계값으로 사용
        val threshold = data.average()

        // 첫 번째와 마지막 인덱스는 제외 (이웃 비교를 위해)
        for (i in 1 until data.size - 1) {
            // 피크 조건: 1) 평균보다 큼, 2) 이전값보다 큼, 3) 다음값보다 큼
            if (data[i] > threshold &&
                data[i] > data[i - 1] &&
                data[i] > data[i + 1]) {
                // 조건을 만족하면 피크 인덱스로 저장
                peaks.add(i)
            }
        }

        return peaks
    }
}
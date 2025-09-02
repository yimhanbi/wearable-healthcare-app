package com.hexarhumancare.hexarwork.controller.service

import android.util.Log
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * 3D 벡터 데이터를 위한 데이터 클래스
 */
data class Vector3D(val x: Float, val y: Float, val z: Float) {
    val magnitude: Float get() = sqrt(x * x + y * y + z * z)
}

/**
 * 적응형 BLE 광고 전략 구현체
 * 센서 데이터 품질과 상황에 따라 동적으로 광고 주기를 조정
 */
class AdaptiveAdvertisingStrategy : AdvertisingStrategy {

    private val TAG = "AdaptiveAdvertising"

    // 데이터 히스토리 관리
    private val heartRateHistory = mutableListOf<Pair<Long, Int>>()
    private val temperatureHistory = mutableListOf<Pair<Long, Float>>()
    private val ppgHistory = mutableListOf<Pair<Long, Int>>()
    private val accelerometerHistory = mutableListOf<Pair<Long, Vector3D>>()

    // 전략 상태
    private var currentDataQuality = AdvertisingStrategy.DataQuality.UNKNOWN
    private var lastQualityCheck = 0L
    private var initialized = false

    // 통계 정보
    private var totalDataPoints = 0
    private var qualityCounters = mutableMapOf<AdvertisingStrategy.DataQuality, Int>()
    private var modeCounters = mutableMapOf<AdvertisingStrategy.AdvertisingMode, Int>()
    private val responseTimeHistory = mutableListOf<Long>()

    override fun initialize() {
        reset()
        initialized = true
        Log.i(TAG, "적응형 광고 전략 초기화 완료")
    }

    override fun reset() {
        heartRateHistory.clear()
        temperatureHistory.clear()
        ppgHistory.clear()
        accelerometerHistory.clear()

        currentDataQuality = AdvertisingStrategy.DataQuality.UNKNOWN
        lastQualityCheck = 0L

        totalDataPoints = 0
        qualityCounters.clear()
        modeCounters.clear()
        responseTimeHistory.clear()

        Log.d(TAG, "전략 상태 리셋 완료")
    }

    override fun getOptimalAdvertisingMode(
        sensorType: String,
        value: Any,
        timestamp: Long
    ): AdvertisingStrategy.AdvertisingMode {

        if (!initialized) {
            initialize()
        }

        val startTime = System.currentTimeMillis()

        val mode = when (sensorType) {
            "HeartRate" -> {
                val heartRate = value as Int
                addHeartRateData(heartRate, timestamp)
                determineHeartRateMode(heartRate)
            }
            "Temperature" -> {
                val temperature = value as Float
                addTemperatureData(temperature, timestamp)
                determineTemperatureMode(temperature)
            }
            "PPG" -> {
                val respiratoryRate = value as Int
                addPPGData(respiratoryRate, timestamp)
                determinePPGMode(respiratoryRate)
            }
            "Accelerometer" -> {
                val (x, y, z) = value as Vector3D
                addAccelerometerData(x, y, z, timestamp)
                determineAccelerometerMode(x, y, z)
            }
            else -> {
                Log.w(TAG, "알 수 없는 센서 타입: $sensorType")
                AdvertisingStrategy.AdvertisingMode.NORMAL
            }
        }

        // 통계 업데이트
        updateStatistics(mode, System.currentTimeMillis() - startTime)

        Log.d(TAG, "$sensorType 데이터($value) → $mode 모드 선택")
        return mode
    }

    /**
     * 심박수 데이터 기반 광고 모드 결정
     */
    private fun determineHeartRateMode(heartRate: Int): AdvertisingStrategy.AdvertisingMode {
        // 테스트를 위해 모든 심박수 데이터를 FAST 모드로 설정
        Log.i(TAG, "테스트 모드: 심박수 $heartRate bpm → FAST 모드 (100ms)")
        return AdvertisingStrategy.AdvertisingMode.FAST

        // 원래 품질 기반 로직 (주석 처리)
        /*
        val quality = analyzeHeartRateQuality()

        return when {
            // 응급 상황 감지 (서맥/빈맥)
            isEmergencyHeartRate(heartRate) -> {
                Log.w(TAG, "응급 심박수 감지: $heartRate bpm")
                AdvertisingStrategy.AdvertisingMode.FAST
            }

            // 급격한 변화 감지
            isRapidHeartRateChange() -> {
                Log.i(TAG, "급격한 심박수 변화 감지")
                AdvertisingStrategy.AdvertisingMode.FAST
            }

            // 고품질 안정적 데이터
            quality == AdvertisingStrategy.DataQuality.HIGH -> {
                Log.d(TAG, "안정적 심박수 데이터")
                AdvertisingStrategy.AdvertisingMode.NORMAL
            }

            // 저품질 불안정 데이터
            quality == AdvertisingStrategy.DataQuality.LOW -> {
                Log.d(TAG, "불안정한 심박수 데이터 - 필터링 효과 적용")
                AdvertisingStrategy.AdvertisingMode.SLOW
            }

            else -> AdvertisingStrategy.AdvertisingMode.NORMAL
        }
        */
    }

    /**
     * 체온 데이터 기반 광고 모드 결정
     */
    private fun determineTemperatureMode(temperature: Float): AdvertisingStrategy.AdvertisingMode {
        // 테스트를 위해 모든 체온 데이터를 FAST 모드로 설정
        Log.i(TAG, "테스트 모드: 체온 ${temperature}°C → FAST 모드 (100ms)")
        return AdvertisingStrategy.AdvertisingMode.FAST

        // 원래 응급 상황 기반 로직 (주석 처리)
        /*
        return when {
            // 발열 감지
            temperature >= 37.5f -> {
                Log.w(TAG, "발열 감지: ${temperature}°C")
                AdvertisingStrategy.AdvertisingMode.FAST
            }

            // 저체온 감지
            temperature <= 35.0f -> {
                Log.w(TAG, "저체온 감지: ${temperature}°C")
                AdvertisingStrategy.AdvertisingMode.FAST
            }

            // 정상 체온 (체온은 천천히 변하므로 느린 전송)
            temperature in 36.0f..37.5f -> {
                Log.d(TAG, "정상 체온: ${temperature}°C")
                AdvertisingStrategy.AdvertisingMode.SLOW
            }

            else -> AdvertisingStrategy.AdvertisingMode.NORMAL
        }
        */
    }

    /**
     * PPG 데이터 기반 광고 모드 결정
     */
    private fun determinePPGMode(respiratoryRate: Int): AdvertisingStrategy.AdvertisingMode {
        // 테스트를 위해 모든 PPG 데이터를 FAST 모드로 설정
        Log.i(TAG, "테스트 모드: 호흡수 $respiratoryRate brpm → FAST 모드 (100ms)")
        return AdvertisingStrategy.AdvertisingMode.FAST

        // 원래 품질 기반 로직 (주석 처리)
        /*
        val quality = analyzePPGQuality()

        return when {
            // PPG 계산 실패
            respiratoryRate == -1 -> {
                Log.w(TAG, "PPG 호흡수 계산 실패")
                AdvertisingStrategy.AdvertisingMode.SLOW
            }

            // 비정상 호흡수
            respiratoryRate < 8 || respiratoryRate > 30 -> {
                Log.w(TAG, "비정상 호흡수: $respiratoryRate brpm")
                AdvertisingStrategy.AdvertisingMode.FAST // 응급상황 가능성
            }

            // 고품질 PPG 데이터 (30초 분석 결과이므로 신뢰도 높음)
            quality == AdvertisingStrategy.DataQuality.HIGH -> {
                Log.i(TAG, "고품질 PPG 데이터 - 즉시 전송")
                AdvertisingStrategy.AdvertisingMode.FAST
            }

            // 정상 범위 호흡수
            respiratoryRate in 12..20 -> {
                Log.d(TAG, "정상 호흡수: $respiratoryRate brpm")
                AdvertisingStrategy.AdvertisingMode.NORMAL
            }

            else -> AdvertisingStrategy.AdvertisingMode.NORMAL
        }
        */
    }

    /**
     * 가속도계 데이터 기반 광고 모드 결정
     */
    private fun determineAccelerometerMode(x: Float, y: Float, z: Float): AdvertisingStrategy.AdvertisingMode {
        // 테스트를 위해 모든 가속도계 데이터를 FAST 모드로 설정
        val magnitude = sqrt(x * x + y * y + z * z)
        Log.i(TAG, "테스트 모드: 가속도 ${magnitude}g → FAST 모드 (100ms)")
        return AdvertisingStrategy.AdvertisingMode.FAST

        // 원래 움직임 기반 로직 (주석 처리)
        /*
        val magnitude = sqrt(x * x + y * y + z * z)
        val motionLevel = analyzeMotionLevel()

        return when {
            // 급격한 움직임 (낙상 등)
            magnitude > 15.0f -> {
                Log.w(TAG, "급격한 움직임 감지: ${magnitude}g")
                AdvertisingStrategy.AdvertisingMode.FAST
            }

            // 활발한 움직임 (운동 등)
            motionLevel > 2.0f -> {
                Log.d(TAG, "활발한 움직임 감지")
                AdvertisingStrategy.AdvertisingMode.NORMAL
            }

            // 정적 상태
            motionLevel < 0.5f -> {
                Log.d(TAG, "정적 상태")
                AdvertisingStrategy.AdvertisingMode.SLOW
            }

            else -> AdvertisingStrategy.AdvertisingMode.NORMAL
        }
        */
    }

    /**
     * 심박수 데이터 품질 분석
     */
    private fun analyzeHeartRateQuality(): AdvertisingStrategy.DataQuality {
        if (heartRateHistory.size < 3) return AdvertisingStrategy.DataQuality.UNKNOWN

        val recentData = heartRateHistory.takeLast(5).map { it.second }
        val variance = calculateVariance(recentData.map { it.toDouble() })
        val trend = calculateTrend(recentData)

        return when {
            variance < 25.0 && abs(trend) < 2.0 -> AdvertisingStrategy.DataQuality.HIGH
            variance > 100.0 || abs(trend) > 10.0 -> AdvertisingStrategy.DataQuality.LOW
            else -> AdvertisingStrategy.DataQuality.MEDIUM
        }
    }

    /**
     * PPG 데이터 품질 분석
     */
    private fun analyzePPGQuality(): AdvertisingStrategy.DataQuality {
        // PPG는 30초 분석 결과이므로 기본적으로 신뢰도가 높음
        if (ppgHistory.size < 2) return AdvertisingStrategy.DataQuality.HIGH

        val recentValues = ppgHistory.takeLast(3).map { it.second }
        val consistency = recentValues.zipWithNext { a, b -> abs(a - b) }.average()

        return when {
            consistency < 3.0 -> AdvertisingStrategy.DataQuality.HIGH
            consistency > 8.0 -> AdvertisingStrategy.DataQuality.LOW
            else -> AdvertisingStrategy.DataQuality.HIGH // PPG는 기본적으로 신뢰
        }
    }

    /**
     * 움직임 수준 분석
     */
    private fun analyzeMotionLevel(): Float {
        if (accelerometerHistory.size < 3) return 0.0f

        val recentData = accelerometerHistory.takeLast(5)
        val magnitudes = recentData.map { it.second.magnitude }

        return magnitudes.maxOrNull() ?: 0.0f
    }

    /**
     * 응급 심박수 감지
     */
    private fun isEmergencyHeartRate(heartRate: Int): Boolean {
        return heartRate < 50 || heartRate > 150
    }

    /**
     * 급격한 심박수 변화 감지
     */
    private fun isRapidHeartRateChange(): Boolean {
        if (heartRateHistory.size < 3) return false

        val recent = heartRateHistory.takeLast(3).map { it.second }
        val maxChange = recent.zipWithNext { a, b -> abs(a - b) }.maxOrNull() ?: 0

        return maxChange > 20 // 20bpm 이상 급변
    }

    /**
     * 데이터 히스토리 관리
     */
    private fun addHeartRateData(heartRate: Int, timestamp: Long) {
        heartRateHistory.add(Pair(timestamp, heartRate))
        cleanupHistory(heartRateHistory, 300000) // 5분 유지
    }

    private fun addTemperatureData(temperature: Float, timestamp: Long) {
        temperatureHistory.add(Pair(timestamp, temperature))
        cleanupHistory(temperatureHistory, 300000) // 5분 유지
    }

    private fun addPPGData(respiratoryRate: Int, timestamp: Long) {
        ppgHistory.add(Pair(timestamp, respiratoryRate))
        cleanupHistory(ppgHistory, 120000) // 2분 유지
    }

    private fun addAccelerometerData(x: Float, y: Float, z: Float, timestamp: Long) {
        accelerometerHistory.add(Pair(timestamp, Vector3D(x, y, z)))
        cleanupHistory(accelerometerHistory, 10000) // 10초 유지
    }

    /**
     * 히스토리 정리 (오래된 데이터 제거)
     */
    private fun <T> cleanupHistory(history: MutableList<Pair<Long, T>>, maxAge: Long) {
        val currentTime = System.currentTimeMillis()
        history.removeAll { currentTime - it.first > maxAge }
    }

    /**
     * 통계 계산 유틸리티
     */
    private fun calculateVariance(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val mean = values.average()
        return values.map { (it - mean) * (it - mean) }.average()
    }

    private fun calculateTrend(values: List<Int>): Double {
        if (values.size < 2) return 0.0
        return (values.last() - values.first()).toDouble() / (values.size - 1)
    }

    /**
     * 통계 업데이트
     */
    private fun updateStatistics(mode: AdvertisingStrategy.AdvertisingMode, responseTime: Long) {
        totalDataPoints++

        // 품질 카운터 업데이트
        val quality = getCurrentDataQuality()
        qualityCounters[quality] = qualityCounters.getOrDefault(quality, 0) + 1

        // 모드 카운터 업데이트
        modeCounters[mode] = modeCounters.getOrDefault(mode, 0) + 1

        // 응답시간 히스토리 업데이트
        responseTimeHistory.add(responseTime)
        if (responseTimeHistory.size > 100) {
            responseTimeHistory.removeAt(0)
        }
    }

    override fun getCurrentDataQuality(): AdvertisingStrategy.DataQuality {
        val currentTime = System.currentTimeMillis()

        // 5초마다 품질 재평가
        if (currentTime - lastQualityCheck > 5000) {
            currentDataQuality = evaluateOverallQuality()
            lastQualityCheck = currentTime
        }

        return currentDataQuality
    }

    private fun evaluateOverallQuality(): AdvertisingStrategy.DataQuality {
        val hrQuality = analyzeHeartRateQuality()
        val ppgQuality = analyzePPGQuality()

        // PPG 품질이 높으면 전체 품질도 높게 평가
        return when {
            ppgQuality == AdvertisingStrategy.DataQuality.HIGH -> AdvertisingStrategy.DataQuality.HIGH
            hrQuality == AdvertisingStrategy.DataQuality.HIGH && ppgQuality != AdvertisingStrategy.DataQuality.LOW -> AdvertisingStrategy.DataQuality.HIGH
            hrQuality == AdvertisingStrategy.DataQuality.LOW || ppgQuality == AdvertisingStrategy.DataQuality.LOW -> AdvertisingStrategy.DataQuality.LOW
            else -> AdvertisingStrategy.DataQuality.MEDIUM
        }
    }

    override fun getStrategyName(): String = "AdaptiveAdvertisingStrategy"

    override fun getStatistics(): AdvertisingStrategy.StrategyStatistics {
        val avgResponseTime = if (responseTimeHistory.isNotEmpty()) {
            responseTimeHistory.average()
        } else 0.0

        return AdvertisingStrategy.StrategyStatistics(
            totalDataPoints = totalDataPoints,
            highQualityCount = qualityCounters.getOrDefault(AdvertisingStrategy.DataQuality.HIGH, 0),
            mediumQualityCount = qualityCounters.getOrDefault(AdvertisingStrategy.DataQuality.MEDIUM, 0),
            lowQualityCount = qualityCounters.getOrDefault(AdvertisingStrategy.DataQuality.LOW, 0),
            fastModeCount = modeCounters.getOrDefault(AdvertisingStrategy.AdvertisingMode.FAST, 0),
            normalModeCount = modeCounters.getOrDefault(AdvertisingStrategy.AdvertisingMode.NORMAL, 0),
            slowModeCount = modeCounters.getOrDefault(AdvertisingStrategy.AdvertisingMode.SLOW, 0),
            averageResponseTime = avgResponseTime,
            lastUpdateTime = System.currentTimeMillis()
        )
    }
}
package com.hexarhumancare.hexarwork.controller.service


/**
 * BLE 광고 전략 인터페이스
 * 다양한 광고 최적화 전략을 구현할 수 있도록 하는 기본 인터페이스
 */
interface AdvertisingStrategy {

    /**
     * 센서 데이터를 받아 최적의 광고 모드를 결정
     * @param sensorType 센서 타입 ("HeartRate", "Temperature", "PPG", "Accelerometer")
     * @param value 센서 값
     * @param timestamp 데이터 수신 시간
     * @return 최적 광고 모드
     */
    fun getOptimalAdvertisingMode(
        sensorType: String,
        value: Any,
        timestamp: Long = System.currentTimeMillis()
    ): AdvertisingMode

    /**
     * 전략 초기화
     */
    fun initialize()

    /**
     * 전략 상태 리셋
     */
    fun reset()

    /**
     * 현재 데이터 품질 상태 반환
     */
    fun getCurrentDataQuality(): DataQuality

    /**
     * 전략 이름 반환
     */
    fun getStrategyName(): String

    /**
     * 현재 전략 통계 정보 반환
     */
    fun getStatistics(): StrategyStatistics

    /**
     * BLE 광고 모드 열거형 (배터리 최적화)
     */
    enum class AdvertisingMode {
        FAST,    // 200ms - 긴급하거나 고품질 데이터 (100ms → 200ms)
        NORMAL,  // 500ms - 일반적인 상황 (250ms → 500ms)
        SLOW     // 2000ms - 저품질이거나 배터리 절약 (1000ms → 2000ms)
    }

    /**
     * 데이터 품질 열거형
     */
    enum class DataQuality {
        HIGH,    // 신뢰도 높음 - 즉시 전송 권장
        MEDIUM,  // 보통 - 정상 전송
        LOW,     // 신뢰도 낮음 - 필터링 또는 지연 전송
        UNKNOWN  // 데이터 부족으로 판단 불가
    }

    /**
     * 전략 통계 정보
     */
    data class StrategyStatistics(
        val totalDataPoints: Int,
        val highQualityCount: Int,
        val mediumQualityCount: Int,
        val lowQualityCount: Int,
        val fastModeCount: Int,
        val normalModeCount: Int,
        val slowModeCount: Int,
        val averageResponseTime: Double,
        val lastUpdateTime: Long
    )

    /**
     * 센서 데이터 정보
     */
    data class SensorDataInfo(
        val sensorType: String,
        val value: Any,
        val timestamp: Long,
        val quality: DataQuality,
        val confidence: Double // 0.0 ~ 1.0
    )
}
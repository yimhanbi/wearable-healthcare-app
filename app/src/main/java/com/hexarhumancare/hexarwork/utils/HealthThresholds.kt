package com.hexarhumancare.hexarwork.utils

enum class Severity { NORMAL, CAUTION, WARNING }

object HealthThresholds {
	// Heart rate (bpm)
	// - NORMAL: 60..100
	// - CAUTION: <=50 or >=120
	// - WARNING: <=40 or >=180
	fun classifyHeartRate(heartRate: Int): Severity = when {
		heartRate <= 40 || heartRate >= 180 -> Severity.WARNING
		heartRate <= 50 || heartRate >= 120 -> Severity.CAUTION
		heartRate in 60..100 -> Severity.NORMAL
		else -> Severity.CAUTION
	}

	// Respiratory rate (breaths/min)
	// - NORMAL: 12..20
	// - CAUTION: <=10 or >=25
	// - WARNING: <=8 or >=30
	fun classifyRespiratoryRate(rr: Int): Severity = when {
		rr <= 8 || rr >= 30 -> Severity.WARNING
		rr <= 10 || rr >= 25 -> Severity.CAUTION
		rr in 12..20 -> Severity.NORMAL
		else -> Severity.CAUTION
	}


	// 완화된 체온 분류 함수
	fun classifyTemperatureRelaxed(tempC: Double): Severity = when {
		// 위급: 저체온증 심각 or 고열
		tempC <= 32.0 || tempC >= 39.5 -> Severity.WARNING

		// 주의: 낮은 체온(35 이하) 또는 고열(39 이상)
		tempC <= 35.0 || tempC >= 39.0 -> Severity.CAUTION

		// 정상: 36.4 ~ 38.0 (±0.2 여유)
		tempC in 36.4..38.0 -> Severity.NORMAL

		// 나머지 애매한 경우 → CAUTION
		else -> Severity.CAUTION
	}
}






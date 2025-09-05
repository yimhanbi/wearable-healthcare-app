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

	// Temperature (Celsius)
	// - NORMAL: 36.6..37.8
	// - CAUTION: <=35.0 or >=40.0
	// - WARNING: <=32.0 or >=39.5
	fun classifyTemperature(tempC: Double): Severity = when {
		tempC <= 32.0 || tempC >= 39.5 -> Severity.WARNING
		tempC <= 35.0 || tempC >= 40.0 -> Severity.CAUTION
		tempC in 36.6..37.8 -> Severity.NORMAL
		else -> Severity.CAUTION
	}
}






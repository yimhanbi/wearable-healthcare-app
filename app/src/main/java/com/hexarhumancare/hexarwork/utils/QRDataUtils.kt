package com.hexarhumancare.hexarwork.utils

import android.util.Patterns

object QRDataUtils {

    // Prefix for Hexar device QR data
    const val HEXAR_PREFIX = "Hexar_HC_"

    // Convert MAC (AA:BB:CC:DD:EE:FF) to deterministic seed
    fun macToSeed(mac: String): Long {
        val cleanMac = mac.replace(":", "").replace("-", "").uppercase()
        var seed = 0L
        for (i in cleanMac.indices) {
            seed += cleanMac[i].code.toLong() * (i + 1)
        }
        return seed
    }

    class SeededRandom(seedInput: Long) {
        private var seed: Long = (seedInput % 2147483647L).let { if (it <= 0) it + 2147483646L else it }
        fun next(): Double {
            seed = (seed * 16807L) % 2147483647L
            return (seed - 1).toDouble() / 2147483646.0
        }
        fun nextInt(min: Int, max: Int): Int {
            return kotlin.math.floor(next() * (max - min + 1) + min).toInt()
        }
        fun nextString(length: Int, charset: String = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"): String {
            val sb = StringBuilder()
            for (i in 0 until length) {
                val idx = nextInt(0, charset.length - 1)
                sb.append(charset[idx])
            }
            return sb.toString()
        }
    }

    data class QRResult(val data: String, val seed: Long, val macAddress: String)

    enum class DataType { HEXAR_HC, DEVICE_ID, SESSION_KEY, PAIRING_CODE, WIFI_PASSWORD, URL, CUSTOM }

    fun generateQRData(macAddress: String, dataType: DataType = DataType.HEXAR_HC, customPrefix: String = ""): QRResult {
        require(isValidMac(macAddress)) { "올바른 MAC 주소 형식을 입력해주세요 (예: AA:BB:CC:DD:EE:FF)" }
        val seed = macToSeed(macAddress)
        val rng = SeededRandom(seed)
        val qrData = when (dataType) {
            DataType.HEXAR_HC -> {
                val hexarId = rng.nextString(8, "0123456789ABCDEF")
                "${HEXAR_PREFIX}${macAddress.replace(":", "")}_${hexarId}"
            }
            DataType.DEVICE_ID -> "DEVICE_${macAddress.replace(":", "")}_${rng.nextString(8)}"
            DataType.SESSION_KEY -> rng.nextString(32, "0123456789ABCDEF")
            DataType.PAIRING_CODE -> rng.nextInt(100000, 999999).toString()
            DataType.WIFI_PASSWORD -> rng.nextString(12, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#\$%^&*")
            DataType.URL -> "https://device.example.com/${rng.nextString(16)}"
            DataType.CUSTOM -> (if (customPrefix.isNotBlank()) customPrefix else "CUSTOM") + rng.nextString(16)
        }
        return QRResult(qrData, seed, macAddress)
    }

    fun isValidMac(mac: String): Boolean {
        return mac.matches(Regex("^[A-Fa-f0-9]{2}(:[A-Fa-f0-9]{2}){5}$"))
    }

    data class ParsedHexar(val macAddress: String, val hexarId: String)

    /**
     * Parse qr like: Hexar_HC_AABBCCDDEEFF_XXXXXXXX
     */
    fun parseHexarHC(qr: String): ParsedHexar? {
        if (!qr.startsWith(HEXAR_PREFIX)) return null
        val body = qr.removePrefix(HEXAR_PREFIX)
        val parts = body.split("_")
        if (parts.size != 2) return null
        val macNoColon = parts[0]
        val hexarId = parts[1]
        if (!macNoColon.matches(Regex("^[A-Fa-f0-9]{12}$"))) return null
        val mac = macNoColon.chunked(2).joinToString(":") { it.uppercase() }
        return ParsedHexar(mac, hexarId)
    }
}



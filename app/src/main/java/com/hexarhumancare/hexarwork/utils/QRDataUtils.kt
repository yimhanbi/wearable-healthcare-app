package com.hexarhumancare.hexarwork.utils

import android.util.Patterns

object QRDataUtils {

    const val LEGACY_PREFIX = "Hexar_HC_"
    // Backward-compatible alias used by generateQRData(HEXAR_HC)
    const val HEXAR_PREFIX = LEGACY_PREFIX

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
        private var seed: Long =
            (seedInput % 2147483647L).let { if (it <= 0) it + 2147483646L else it }

        fun next(): Double {
            seed = (seed * 16807L) % 2147483647L
            return (seed - 1).toDouble() / 2147483646.0
        }

        fun nextInt(min: Int, max: Int): Int {
            return kotlin.math.floor(next() * (max - min + 1) + min).toInt()
        }

        fun nextString(
            length: Int,
            charset: String = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        ): String {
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

    fun generateQRData(
        macAddress: String,
        dataType: DataType = DataType.HEXAR_HC,
        customPrefix: String = ""
    ): QRResult {
        val isUuidFormat = macAddress.matches(Regex("^[A-Fa-f0-9]{8}-([A-Fa-f0-9]{4}-){3}[A-Fa-f0-9]{12}$"))

        val cleanMac = when {
        isUuidFormat -> macAddress.replace("-","").uppercase()
            else -> {
                require(isValidMac(macAddress)) {
                    "올바른 MAC 주소 형식을 입력해주세요 (예: AA:BB:CC:DD:EE:FF)"
                }
                macAddress.replace(":","").uppercase()
            }
        }

        val seed = macToSeed(cleanMac)
        val rng = SeededRandom(seed)
        val qrData = when (dataType){
            DataType.HEXAR_HC -> {
                val hexarId = rng.nextString(8,"0123456789ABCDEF")
                "{HEXAR_PREFIX}${cleanMac}_${hexarId}"
            }

            DataType.DEVICE_ID -> "DEVICE_${cleanMac}_${rng.nextString(8)}"
            DataType.SESSION_KEY -> rng.nextString(32,"0123456789ABCDEF")
            DataType.PAIRING_CODE -> rng.nextInt(100000,999999).toString()
            DataType.WIFI_PASSWORD -> rng.nextString(
                12,
                "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*()_+{}:<>"
            )
            //서버 등록 URL
            DataType.URL -> "http://211.188.57.171:5000/device/create?uuid=${macAddress.replace(":", "")}"
            DataType.CUSTOM -> (if (customPrefix.isNotBlank()) "${customPrefix}_" else "CUSTOM_") + rng.nextString(16)
        }
        //return 누락 보완
        return QRResult(qrData, seed, cleanMac)
    }

    fun isValidMac(mac: String): Boolean {
        return mac.matches(Regex("^[A-Fa-f0-9]{2}(:[A-Fa-f0-9]{2}){5}$"))
    }

    data class ParsedHexar(val macAddress: String, val hexarId: String)



    fun parseHexarHC(qr: String): ParsedHexar? {
        val raw = qr.trim()

        // 1) Legacy protocol: Hexar_HC_AABBCCDDEEFF_XXXXXXXX
        if (raw.startsWith(LEGACY_PREFIX)) {
            val body = raw.removePrefix(LEGACY_PREFIX)
            val parts = body.split("_")
            if (parts.size != 2) return null
            val macNoColon = parts[0]
            val hexarId = parts[1]
            if (!macNoColon.matches(Regex("^[A-Fa-f0-9]{12}$"))) return null
            val mac = macNoColon.chunked(2).joinToString(":") { it.uppercase() }
            return ParsedHexar(macAddress = mac, hexarId = hexarId)
        }

        // 2) Simplified protocol: hexarhc_{BLE_ADDRESS}
        val lower = raw.lowercase()
        if (lower.startsWith("hexarhc_")) {
            val addr = raw.substringAfter("_").trim()
            val mac = when {
                // AA:BB:CC:DD:EE:FF
                addr.matches(Regex("^[A-Fa-f0-9]{2}(:[A-Fa-f0-9]{2}){5}$")) -> addr.uppercase()
                // AABBCCDDEEFF
                addr.matches(Regex("^[A-Fa-f0-9]{12}$")) -> addr.chunked(2).joinToString(":") { it.uppercase() }
                else -> return null
            }
            return ParsedHexar(macAddress = mac, hexarId = "")
        }

        val uuidPatterns = Regex("^[0-9A-Fa-f]{8}-([0-9A-Fa-f]{4}-){3}[0-9A-Fa-f]{12}$")
        if (uuidPatterns.matches(raw)) {

            val cleanUuid = raw.replace("-","").uppercase()
            val seed = macToSeed(cleanUuid)
            val rng = SeededRandom(seed)
            val generatedId = rng.nextString(8,"0123456789ABCDEF")

            android.util.Log.d("QRDataUtils", "UUID QR 감지됨 -> Hexar ID 자동 생성: $generatedId")

            return ParsedHexar(macAddress = raw, hexarId = generatedId)
        }

        return null
    }
}

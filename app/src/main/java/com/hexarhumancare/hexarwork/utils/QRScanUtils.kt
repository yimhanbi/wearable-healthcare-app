package com.hexarhumancare.hexarwork.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

object QRScanUtils {
    
    // 권한 관련 상수
    const val REQUEST_CODE_PERMISSIONS = 10
    val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
    
    // QR 스캔 관련 상수
    const val QR_CODE_FORMAT = "QR_CODE"
    const val SCAN_SUCCESS_MESSAGE = "QR 코드 스캔됨: "
    const val PERMISSION_DENIED_MESSAGE = "카메라 권한이 필요합니다"
    const val FLASHLIGHT_NOT_SUPPORTED_MESSAGE = "플래시를 지원하지 않는 기기입니다"
    
    // 라이트 관련 텍스트
    const val LIGHT_ON_TEXT = "라이트 끄기"
    const val LIGHT_OFF_TEXT = "라이트 켜기"
    
    /**
     * 모든 권한이 허용되었는지 확인
     */
    fun allPermissionsGranted(context: Context): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * QR 코드 유효성 검사
     */
    fun isValidQRCode(qrCode: String): Boolean {
        return qrCode.isNotBlank() && qrCode.length > 0
    }
    
    /**
     * QR 코드 결과 처리
     */
    fun processQRCodeResult(qrCode: String): String {
        return if (isValidQRCode(qrCode)) {
            "유효한 QR 코드: $qrCode"
        } else {
            "잘못된 QR 코드"
        }
    }
} 
package com.hexarhumancare.hexarwork.view.QRScan

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.QRScan.QRScanController
import com.hexarhumancare.hexarwork.utils.QRDataUtils
import com.hexarhumancare.hexarwork.utils.QRScanUtils
import com.hexarhumancare.hexarwork.view.Connection.ConnectionActivity

class QRScanActivity : ComponentActivity() {

    private val TAG = "QRScanActivity"
    
    private lateinit var viewFinder: PreviewView
    private lateinit var btnClose: LinearLayout
    private lateinit var btnFlashlight: LinearLayout
    private lateinit var tvFlashlight: TextView
    
    private lateinit var qrScanController: QRScanController
    
    // Flag to prevent multiple navigation calls
    private var isNavigating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_qr_scan)

        Log.d(TAG, "QRScanActivity 시작")
        
        initializeViews()
        setupClickListeners()
        initializeController()
        
        if (QRScanUtils.allPermissionsGranted(this)) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this, 
                QRScanUtils.REQUIRED_PERMISSIONS, 
                QRScanUtils.REQUEST_CODE_PERMISSIONS
            )
        }
    }

    private fun initializeViews() {
        viewFinder = findViewById(R.id.viewFinder)
        btnClose = findViewById(R.id.btn_close)
        btnFlashlight = findViewById(R.id.btn_flashlight)
        tvFlashlight = findViewById(R.id.tv_flashlight_text)
        
        Log.d(TAG, "뷰 초기화 완료")
    }

    private fun setupClickListeners() {
        btnClose.setOnClickListener {
            Log.d(TAG, "QR창 닫기 버튼 클릭")
            finish()
        }
        
        btnFlashlight.setOnClickListener {
            Log.d(TAG, "라이트 버튼 클릭")
            toggleFlashlight()
        }
    }
    
    private fun initializeController() {
        qrScanController = QRScanController(
            context = this,
            lifecycleOwner = this,
            onQRCodeDetected = { qrCode ->
                handleQRCodeResult(qrCode)
            },
            onError = { errorMessage ->
                showError(errorMessage)
            }
        )
    }

    private fun startCamera() {
        qrScanController.startCamera(viewFinder)
    }

    private fun toggleFlashlight() {
        val success = qrScanController.toggleFlashlight()
        if (success) {
            val text = if (qrScanController.isFlashlightOn()) {
                "라이트 끄기"
            } else {
                "라이트 켜기"
            }
            tvFlashlight.text = text
            Log.d(TAG, "플래시라이트 상태 변경: $text")
        } else {
            Toast.makeText(this, "플래시라이트를 지원하지 않는 기기입니다", Toast.LENGTH_SHORT).show()
            Log.w(TAG, "플래시라이트 지원하지 않음")
        }
    }

    private fun handleQRCodeResult(qrCode: String) {
        Log.d(TAG, "Scanned QR = $qrCode")
        val qrPayload = if (qrCode.contains("|")) qrCode.substringAfter('|').trim() else qrCode.trim()
        val parsed = QRDataUtils.parseHexarHC(qrPayload)
        if (parsed == null) {
            showError("유효하지 않은 QR 코드");return
        }

        val intent = Intent(this, ConnectionActivity::class.java).apply {
            putExtra("QR_CODE",qrCode)
            putExtra("BLE_ADDRESS",parsed.macAddress)
            putExtra("DEVICE_INFO","QR 스캔으로 연결 시도")
        }
        startActivity(intent)
        finish()

    }

    private fun navigateToConnection(qrCode: String,bleAddress: String) {
        Log.d(TAG, "Connection 화면으로 이동: $qrCode, ble = $bleAddress")
        try {
            val intent = Intent(
                this,
                com.hexarhumancare.hexarwork.view.Connection.ConnectionActivity::class.java
            ).apply {
                putExtra("QR_CODE", qrCode)
                putExtra("BLE_ADDRESS", bleAddress)
                putExtra("DEVICE_INFO", "QR 스캔으로 연결 시도")
            }
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            Log.e(TAG, "ConnectionActivity 시작 실패", e)
            Toast.makeText(this, "Connection 화면을 시작할 수 없습니다: ${e.message}", Toast.LENGTH_LONG).show()
            isNavigating = false
        }
    }
    
    private fun showError(errorMessage: String) {
        Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
        Log.e(TAG, "에러: $errorMessage")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == QRScanUtils.REQUEST_CODE_PERMISSIONS) {
            if (QRScanUtils.allPermissionsGranted(this)) {
                startCamera()
            } else {
                Toast.makeText(this, QRScanUtils.PERMISSION_DENIED_MESSAGE, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        qrScanController.cleanup()
        Log.d(TAG, "QRScanActivity 종료")
    }
} 
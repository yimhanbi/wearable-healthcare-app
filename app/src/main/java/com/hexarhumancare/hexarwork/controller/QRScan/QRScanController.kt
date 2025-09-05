package com.hexarhumancare.hexarwork.controller.QRScan

import android.content.Context
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.hexarhumancare.hexarwork.utils.QRScanUtils
import com.hexarhumancare.hexarwork.utils.QRDataUtils
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class QRScanController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val onQRCodeDetected: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    
    private val TAG = "QRScanController"
    
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private lateinit var cameraExecutor: ExecutorService
    
    private var isFlashlightOn = false
    
    init {
        cameraExecutor = Executors.newSingleThreadExecutor()
    }
    
    /**
     * 카메라 시작
     */
    fun startCamera(viewFinder: PreviewView) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                
                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(viewFinder.surfaceProvider)
                    }
                
                imageCapture = ImageCapture.Builder()
                    .build()
                
                val imageAnalyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(cameraExecutor, QRCodeAnalyzer { qrCode ->
                            // Validate Hexar HC pattern; if valid, verify with server then emit
                            val parsed = QRDataUtils.parseHexarHC(qrCode)
                            if (parsed == null) {
                                onError("유효하지 않은 QR 코드 형식입니다")
                            } else {
                                // 포맷 통과: 스캐너에서 연결 화면으로 먼저 이동
                                onQRCodeDetected(qrCode)
                            }
                        })
                    }
                
                cameraProvider?.unbindAll()
                camera = cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    imageAnalyzer
                )
                
                Log.d(TAG, "카메라 시작 완료")
            } catch (exc: Exception) {
                Log.e(TAG, "카메라 바인딩 실패", exc)
                onError("카메라를 시작할 수 없습니다")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun verifyWithServer(macAddress: String, callback: (Boolean) -> Unit) {
        // 아직 서버 API가 없으므로, 로컬 포맷 검증만 통과하면 승인
        callback(true)
    }
    
    /**
     * 라이트 토글
     */
    fun toggleFlashlight(): Boolean {
        return camera?.let { camera ->
            if (camera.cameraInfo.hasFlashUnit()) {
                isFlashlightOn = !isFlashlightOn
                camera.cameraControl.enableTorch(isFlashlightOn)
                
                Log.d(TAG, "라이트 ${if (isFlashlightOn) "켜짐" else "꺼짐"}")
                true
            } else {
                Log.w(TAG, "플래시를 지원하지 않는 기기")
                false
            }
        } ?: false
    }
    
    /**
     * 라이트 상태 확인
     */
    fun isFlashlightOn(): Boolean {
        return isFlashlightOn
    }
    
    /**
     * 카메라 정리
     */
    fun cleanup() {
        try {
            cameraExecutor.shutdown()
            Log.d(TAG, "카메라 정리 완료")
        } catch (exc: Exception) {
            Log.e(TAG, "카메라 정리 실패", exc)
        }
    }
    
    /**
     * QR 코드 분석기
     */
    private class QRCodeAnalyzer(private val onQRCodeDetected: (String) -> Unit) : ImageAnalysis.Analyzer {
        private val scanner = BarcodeScanning.getClient()
        private var hasDetected = false
        
        @androidx.camera.core.ExperimentalGetImage
        override fun analyze(imageProxy: ImageProxy) {
            val mediaImage = imageProxy.image
            if (mediaImage != null) {
                val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                
                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        if (!hasDetected) {
                            for (barcode in barcodes) {
                                if (barcode.format == Barcode.FORMAT_QR_CODE) {
                                    barcode.rawValue?.let { qrCode ->
                                        if (QRScanUtils.isValidQRCode(qrCode)) {
                                            hasDetected = true  // Prevent multiple detections
                                            onQRCodeDetected(qrCode)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            } else {
                imageProxy.close()
            }
        }
    }
} 
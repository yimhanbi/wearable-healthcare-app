package com.hexarhumancare.hexarwork.controller.Connection

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.CountDownTimer
import android.os.ParcelUuid
import android.util.Log
import java.util.UUID

class ConnectionController(
    private val context: Context,
    private val targetMacAddress: String? = null,
    private val onCountdownUpdate: (String) -> Unit,
    private val onConnectionSuccess: () -> Unit,
    private val onConnectionFailed: (String) -> Unit
) {
    private val TAG = "ConnectionController"

    private val normalizedQrMac: String? = targetMacAddress?.trim()?.uppercase()

    private var countDownTimer: CountDownTimer? = null
    private var isConnecting = false

    // BLE
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private var bleScanner: BluetoothLeScanner? = bluetoothAdapter?.bluetoothLeScanner
    private var bluetoothGatt: BluetoothGatt? = null

    // 선택: 서비스 UUID가 있다면 설정 (없으면 null 유지)
    private val UART_SERVICE_UUID: UUID? = null

    /**
     * 카운트다운 시작
     */
    fun startCountdown() {
        if (isConnecting) {
            Log.w(TAG, "이미 연결 중입니다")
            return
        }

        isConnecting = true

        countDownTimer = object : CountDownTimer(5 * 60 * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val minutes = millisUntilFinished / 1000 / 60
                val seconds = (millisUntilFinished / 1000) % 60
                val timeLeft = String.format("%d:%02d", minutes, seconds)
                onCountdownUpdate(timeLeft)
            }

            override fun onFinish() {
                isConnecting = false
                stopScan()
                closeGatt()
                onConnectionFailed("연결 시간이 초과되었습니다")
            }
        }

        countDownTimer?.start()
        Log.d(TAG, "카운트다운 시작 및 BLE 연결 시도")
        startBluetoothConnection()
    }

    /**
     * 실제 BLE 스캔 및 연결 시도
     */
    private fun startBluetoothConnection() {
        try {
            if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
                onConnectionFailed("Bluetooth가 비활성화되었습니다")
                return
            }

            val scanner = bleScanner
            if (scanner == null) {
                onConnectionFailed("BLE 스캐너를 초기화하지 못했습니다")
                return
            }

            val filters = mutableListOf<ScanFilter>()
            if (!normalizedQrMac.isNullOrEmpty()) {
                // MAC 타겟이 있으면 그 주소만 필터링
                filters.add(
                    ScanFilter.Builder()
                        .setDeviceAddress(normalizedQrMac)
                        .build()
                )
            } else if (UART_SERVICE_UUID != null) {
                filters.add(
                    ScanFilter.Builder()
                        .setServiceUuid(ParcelUuid(UART_SERVICE_UUID))
                        .build()
                )
            }

            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()

            scanner.startScan(filters, settings, scanCallback)
            Log.d(TAG, "BLE 스캔 시작 (targetMac=$normalizedQrMac)")
        } catch (e: Exception) {
            Log.e(TAG, "BLE 스캔 시작 실패: ${e.message}", e)
            onConnectionFailed("BLE 스캔 시작 실패: ${e.message}")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val deviceMac = device.address?.trim()?.uppercase()

            val matched = if (!normalizedQrMac.isNullOrEmpty()) {
                deviceMac == normalizedQrMac
            } else {
                true // 필터가 없으면 첫 결과에 대해 시도 (필요시 추가 로직 구성)
            }

            if (matched) {
                Log.d(TAG, "대상 기기 발견: $deviceMac - 스캔 중지 및 연결 시도")
                stopScan()
                try {
                    bluetoothGatt = device.connectGatt(context, false, gattCallback)
                } catch (e: Exception) {
                    Log.e(TAG, "GATT 연결 실패: ${e.message}", e)
                    onConnectionFailed("GATT 연결 실패: ${e.message}")
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE 스캔 실패: $errorCode")
            onConnectionFailed("BLE 스캔 실패: $errorCode")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e(TAG, "GATT 상태 오류: $status")
                closeGatt()
                onConnectionFailed("GATT 상태 오류: $status")
                return
            }

            when (newState) {
                android.bluetooth.BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "GATT 연결됨 - 서비스 탐색 시도")
                    gatt.discoverServices()
                }
                android.bluetooth.BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.w(TAG, "GATT 연결 해제")
                    closeGatt()
                    onConnectionFailed("기기와 연결이 해제되었습니다")
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "서비스 탐색 성공")
                // 필요 시 특정 서비스/특성 확인 후 진행
                handleSuccessfulConnection()
            } else {
                Log.e(TAG, "서비스 탐색 실패: $status")
                closeGatt()
                onConnectionFailed("서비스 탐색 실패: $status")
            }
        }
    }

    private fun stopScan() {
        try { bleScanner?.stopScan(scanCallback) } catch (_: Exception) {}
    }

    private fun closeGatt() {
        try {
            bluetoothGatt?.close()
            bluetoothGatt = null
        } catch (_: Exception) {}
    }

    /** 외부에서 BLE 오류를 통지할 때 호출 */
    fun notifyBleError(message: String = "BLE 연결 오류가 발생했습니다") {
        Log.e(TAG, message)
        isConnecting = false
        countDownTimer?.cancel()
        stopScan()
        closeGatt()
        onConnectionFailed(message)
    }

    /** 연결 성공 처리 */
    private fun handleSuccessfulConnection() {
        Log.d(TAG, "블루투스 연결 성공")
        isConnecting = false
        countDownTimer?.cancel()
        stopScan()
        onConnectionSuccess()
    }

    /** 수동 연결 중단 */
    fun stopConnection() {
        Log.d(TAG, "연결 중단 요청")
        isConnecting = false
        countDownTimer?.cancel()
        stopScan()
        closeGatt()
        onConnectionFailed("사용자에 의해 연결이 중단되었습니다")
    }

    /** 연결 상태 확인 */
    fun isConnecting(): Boolean = isConnecting

    /** 리소스 정리 */
    fun cleanup() {
        countDownTimer?.cancel()
        countDownTimer = null
        stopScan()
        closeGatt()
        isConnecting = false
        Log.d(TAG, "ConnectionController 정리 완료")
    }
}

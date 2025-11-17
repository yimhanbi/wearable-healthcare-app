package com.hexarhumancare.hexarwork.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority

import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.location.LocationCreateRequest

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import java.lang.ref.WeakReference

object LocationHelper {

    private const val TAG = "LocationHelper"
    private const val LOCATION_REQ_CODE = 1001

    private val locationPermissions = arrayOf(
        android.Manifest.permission.ACCESS_FINE_LOCATION,
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    )

    private val backgroundLocationPermissions = arrayOf(
        android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
    )

    // Activity → Callback 약 참조 저장
    private val callbackMap = mutableMapOf<Activity, WeakReference<LocationCallback>>()

    // ----------------------------------
    // 권한 체크
    // ----------------------------------
    fun hasLocationPermission(context: Context): Boolean {
        return locationPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun requestPermissions(activity: Activity) {
        ActivityCompat.requestPermissions(activity, locationPermissions, LOCATION_REQ_CODE)
    }

    fun requestBackgroundLocationPermission(activity: Activity) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            showBackgroundLocationDialog(activity)
        }
    }

    private fun showBackgroundLocationDialog(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("백그라운드 위치 권한 필요")
            .setMessage("앱이 백그라운드에서도 위치를 추적하려면 추가 권한이 필요합니다.")
            .setPositiveButton("권한 허용") { d, _ ->
                d.dismiss()
                ActivityCompat.requestPermissions(activity, backgroundLocationPermissions, LOCATION_REQ_CODE + 1)
            }
            .setNegativeButton("취소") { d, _ -> d.dismiss() }
            .show()
    }

    private fun showPermissionRationale(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("권한 필요")
            .setMessage("정확한 위치 확인을 위해 위치 권한이 필요합니다.")
            .setPositiveButton("권한 요청") { d, _ ->
                d.dismiss()
                requestPermissions(activity)
            }
            .setNegativeButton("취소") { d, _ -> d.dismiss() }
            .show()
    }

    private fun showGoToSettingsDialog(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("권한 필요")
            .setMessage("설정 > 앱 > 권한에서 위치 권한을 허용해주세요.")
            .setPositiveButton("설정 열기") { d, _ ->
                d.dismiss()
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", activity.packageName, null)
                }
                activity.startActivity(intent)
            }
            .setNegativeButton("취소") { d, _ -> d.dismiss() }
            .show()
    }

    fun onRequestPermissionsResult(
        activity: Activity,
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
        onGranted: (() -> Unit)? = null,
        onDenied: (() -> Unit)? = null
    ) {
        if (requestCode != LOCATION_REQ_CODE) return

        val allGranted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        if (allGranted) {
            onGranted?.invoke()
            return
        }

        // "다시 묻지 않기" 여부 확인
        val shouldShowRationale = permissions.any { perm ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
        }

        if (shouldShowRationale) showPermissionRationale(activity)
        else {
            showGoToSettingsDialog(activity)
            onDenied?.invoke()
        }
    }

    // ----------------------------------
    // 현재 위치 1회 조회
    // ----------------------------------
    private fun fused(activity: Activity): FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(activity)

    fun fetchCurrentLocation(activity: Activity, onSuccess: ((Double, Double) -> Unit)? = null) {
        if (!hasLocationPermission(activity)) return

        fused(activity)
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onSuccess?.invoke(loc.latitude, loc.longitude)
                    Log.i(TAG, "현재 위치: ${loc.latitude}, ${loc.longitude}")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "현재 위치 조회 실패: ${e.message}")
            }
    }

    // ----------------------------------
    // 위치 업데이트 시작
    // ----------------------------------
    fun startLocationUpdates(
        activity: Activity,
        intervalMs: Long = 5000L,
        minIntervalMs: Long = 2000L,
        onUpdate: (Double, Double) -> Unit
    ) {
        if (!hasLocationPermission(activity)) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(minIntervalMs)
            .setMinUpdateDistanceMeters(0f)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    onUpdate(loc.latitude, loc.longitude)
                }
            }
        }

        callbackMap[activity] = WeakReference(cb)
        fused(activity).requestLocationUpdates(request, cb, activity.mainLooper)
    }

    // ----------------------------------
    // 위치 업데이트 + 서버 저장
    // ----------------------------------
    fun startLocationUpdatesWithServerSave(
        activity: Activity,
        apiService: HexarWorkApiService,
        accessToken: String,
        intervalMs: Long = 5000L,
        minIntervalMs: Long = 2000L,
        getCount: (() -> Int)? = null,
        onUpdate: (Double, Double) -> Unit,
        onServerSaveSuccess: (Double, Double) -> Unit,
        onServerSaveError: (String) -> Unit
    ) {
        if (!hasLocationPermission(activity)) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(minIntervalMs)
            .setMinUpdateDistanceMeters(0f)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val lat = loc.latitude
                val lng = loc.longitude

                onUpdate(lat, lng)

                // count 가져오기
                val count = getCount?.invoke() ?: 0

                saveLocationToServer(
                    activity,
                    apiService,
                    accessToken,
                    lat,
                    lng,
                    count,
                    onServerSaveSuccess,
                    onServerSaveError
                )
            }
        }

        callbackMap[activity] = WeakReference(cb)
        fused(activity).requestLocationUpdates(request, cb, activity.mainLooper)
    }

    // ----------------------------------
    // 위치 업데이트 중지
    // ----------------------------------
    fun stopLocationUpdates(activity: Activity) {
        callbackMap[activity]?.get()?.let { cb ->
            fused(activity).removeLocationUpdates(cb)
        }
        callbackMap.remove(activity)
    }

    // ----------------------------------
    // 서버 저장 요청
    // ----------------------------------
    private fun saveLocationToServer(
        activity: Activity,
        apiService: HexarWorkApiService,
        accessToken: String,
        latitude: Double,
        longitude: Double,
        count: Int,
        onSuccess: (Double, Double) -> Unit,
        onError: (String) -> Unit
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(TAG, "위치 저장 요청: lat=$latitude, lng=$longitude, count=$count")

                val request = LocationCreateRequest(latitude, longitude, count)

                val response = apiService.createLocation(
                    authorization = "Bearer $accessToken",
                    request = request
                )

                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.code == 200) {
                        CoroutineScope(Dispatchers.Main).launch {
                            onSuccess(latitude, longitude)
                        }
                    } else {
                        CoroutineScope(Dispatchers.Main).launch {
                            onError(body?.message ?: "서버 응답 오류")
                        }
                    }
                } else {
                    CoroutineScope(Dispatchers.Main).launch {
                        onError("HTTP 오류: ${response.code()} ${response.message()}")
                    }
                }

            } catch (e: Exception) {
                CoroutineScope(Dispatchers.Main).launch {
                    onError("예외 발생: ${e.message}")
                }
            }
        }
    }
}

package com.hexarhumancare.hexarwork.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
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
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference


object LocationHelper {

    private const val TAG: String = "LocationHelper"
    private const val LOCATION_REQ_CODE: Int = 1001

    private val locationPermissions: Array<String> = arrayOf(
        android.Manifest.permission.ACCESS_FINE_LOCATION,
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    )
    
    private val backgroundLocationPermissions: Array<String> = arrayOf(
        android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
    )

    // 콜백 보관: Activity 별로 최신 콜백을 약참조로 보관
    private val callbackMap: MutableMap<Activity, WeakReference<LocationCallback>> = mutableMapOf()

    fun hasLocationPermission(context: Context): Boolean {
        return locationPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    fun hasBackgroundLocationPermission(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else {
            true 
        }
    }

    fun requestPermissions(activity: Activity) {
        ActivityCompat.requestPermissions(activity, locationPermissions, LOCATION_REQ_CODE)
    }
    
    fun requestBackgroundLocationPermission(activity: Activity) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            showBackgroundLocationRationaleDialog(activity)
        }
    }
    
    private fun showBackgroundLocationRationaleDialog(activity: Activity) {
        androidx.appcompat.app.AlertDialog.Builder(activity)
            .setTitle("백그라운드 위치 권한 필요")
            .setMessage("앱이 백그라운드에서도 위치를 추적하려면 추가 권한이 필요합니다.\n\n이 권한을 허용하면 앱이 백그라운드에 있을 때도 위치 정보를 수집할 수 있습니다.")
            .setPositiveButton("권한 허용") { dialog, _ ->
                dialog.dismiss()
                ActivityCompat.requestPermissions(activity, backgroundLocationPermissions, LOCATION_REQ_CODE + 1)
            }
            .setNegativeButton("나중에") { dialog, _ -> 
                dialog.dismiss()
                Log.i(TAG, "백그라운드 위치 권한 요청 취소됨")
            }
            .show()
    }


    fun requestLocationAndFetch(activity: Activity, onSuccess: ((Double, Double) -> Unit)? = null) {
        if (!hasLocationPermission(activity)) {
            requestPermissions(activity)
            return
        }
        fetchCurrentLocation(activity, onSuccess)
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

        val allGranted: Boolean = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        if (allGranted) {
            onGranted?.invoke() ?: fetchCurrentLocation(activity)
            return
        }

        val shouldShowRationale: Boolean = permissions.any { perm ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
        }
        if (shouldShowRationale) {
            showRationaleDialog(activity)
        } else {
            showGoToSettingsDialog(activity)
            onDenied?.invoke()
        }
    }

    private fun showRationaleDialog(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("권한 필요")
            .setMessage("정확한 위치 확인을 위해 위치 권한이 필요합니다.")
            .setPositiveButton("권한 요청") { dialog, _ ->
                dialog.dismiss()
                requestPermissions(activity)
            }
            .setNegativeButton("취소") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showGoToSettingsDialog(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("권한 필요")
            .setMessage("설정 > 앱 > 권한에서 위치 권한을 허용해주세요.")
            .setPositiveButton("설정 열기") { dialog, _ ->
                dialog.dismiss()
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", activity.packageName, null)
                }
                activity.startActivity(intent)
            }
            .setNegativeButton("취소") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun fused(activity: Activity): FusedLocationProviderClient {
        return LocationServices.getFusedLocationProviderClient(activity)
    }

    //현재 위치 조회 후 콜백
    fun fetchCurrentLocation(activity: Activity, onSuccess: ((Double, Double) -> Unit)? = null) {
        if (!hasLocationPermission(activity)) {
            Log.w(TAG, "권한 없음 - fetchCurrentLocation 스킵")
            return
        }
        fused(activity).getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    val lat: Double = location.latitude
                    val lng: Double = location.longitude
                    Log.i(TAG, "현재 위치: $lat, $lng")
                    onSuccess?.invoke(lat, lng)
                } else {
                    Log.w(TAG, "현재 위치 null")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "현재 위치 조회 실패: ${e.message}", e)
            }
    }

   //지속 위치 업데이트 시작
    fun startLocationUpdates(
        activity: Activity,
        intervalMs: Long = 5_000L,
        minIntervalMs: Long = 2_000L,
        onUpdate: (Double, Double) -> Unit
    ) {
        if (!hasLocationPermission(activity)) {
            Log.w(TAG, "위치 권한 없음 - startLocationUpdates 스킵")
            requestPermissions(activity)
            return
        }

        Log.i(TAG, "위치 업데이트 시작: interval=${intervalMs}ms, minInterval=${minIntervalMs}ms")
        
        val request: LocationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(minIntervalMs)
            .setMinUpdateDistanceMeters(0.0f)
            .setMaxUpdateDelayMillis(intervalMs)
            .setWaitForAccurateLocation(false)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation
                if (loc != null) {
                    Log.i(TAG, "위치 업데이트 수신: ${loc.latitude}, ${loc.longitude} (정확도: ${loc.accuracy}m, 시간: ${loc.time})")
                    onUpdate(loc.latitude, loc.longitude)
                } else {
                    Log.w(TAG, "위치 업데이트 수신했지만 location이 null")
                }
            }
        }

        callbackMap[activity] = WeakReference(cb)
        fused(activity).requestLocationUpdates(request, cb, activity.mainLooper)
        Log.i(TAG, "위치 업데이트 요청 완료")
    }

    /**
     * 지속 위치 업데이트 시작 (서버 저장 포함)
     */
    fun startLocationUpdatesWithServerSave(
        activity: Activity,
        apiService: HexarWorkApiService,
        accessToken: String,
        intervalMs: Long = 5_000L,
        minIntervalMs: Long = 2_000L,
        getCount: (() -> Int)? = null,
        onUpdate: (Double, Double) -> Unit,
        onServerSaveSuccess: (Double, Double) -> Unit,
        onServerSaveError: (String) -> Unit
    ) {
        if (!hasLocationPermission(activity)) {
            Log.w(TAG, "위치 권한 없음 - startLocationUpdatesWithServerSave 스킵")
            requestPermissions(activity)
            return
        }

        Log.i(TAG, "위치 업데이트 시작 (서버 저장 포함): interval=${intervalMs}ms, minInterval=${minIntervalMs}ms")
        
        val request: LocationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(minIntervalMs)
            .setMinUpdateDistanceMeters(0.0f)
            .setMaxUpdateDelayMillis(intervalMs)
            .setWaitForAccurateLocation(false)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation
                if (loc != null) {
                    Log.i(TAG, "위치 업데이트 수신: ${loc.latitude}, ${loc.longitude} (정확도: ${loc.accuracy}m, 시간: ${loc.time})")
                    onUpdate(loc.latitude, loc.longitude)
                    
                    // 서버에 위치 정보 저장
                    val count: Int = getCount?.invoke() ?: 0
                    saveLocationToServer(activity, apiService, accessToken, loc.latitude, loc.longitude, count, onServerSaveSuccess, onServerSaveError)
                } else {
                    Log.w(TAG, "위치 업데이트 수신했지만 location이 null")
                }
            }
        }

        callbackMap[activity] = WeakReference(cb)
        fused(activity).requestLocationUpdates(request, cb, activity.mainLooper)
        Log.i(TAG, "위치 업데이트 요청 완료 (서버 저장 포함)")
    }

    fun stopLocationUpdates(activity: Activity) {
        val ref = callbackMap[activity]
        val cb = ref?.get()
        if (cb != null) {
            fused(activity).removeLocationUpdates(cb)
            Log.i(TAG, "위치 업데이트 중지 완료")
        }
        callbackMap.remove(activity)
    }

    /**
     * 현재 위치를 조회하고 서버에 저장
     */
    fun fetchLocationAndSaveToServer(
        activity: Activity,
        apiService: HexarWorkApiService,
        accessToken: String,
        getCount: (() -> Int)? = null,
        onSuccess: ((Double, Double) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        if (!hasLocationPermission(activity)) {
            val errorMsg = "위치 권한이 필요합니다"
            Log.w(TAG, errorMsg)
            onError?.invoke(errorMsg)
            return
        }

        fetchCurrentLocation(activity) { lat, lng ->
            Log.i(TAG, "위치 조회 성공: $lat, $lng")
            
            // 서버에 위치 정보 저장
            val count: Int = getCount?.invoke() ?: 0
            saveLocationToServer(activity, apiService, accessToken, lat, lng, count, onSuccess, onError)
        }
    }

    /**
     * 위치 정보를 서버에 저장
     */
    private fun saveLocationToServer(
        activity: Activity,
        apiService: HexarWorkApiService,
        accessToken: String,
        latitude: Double,
        longitude: Double,
        count: Int = 0,
        onSuccess: ((Double, Double) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val requestId: Long = System.currentTimeMillis()
                Log.d(
                    TAG,
                    "위치 저장 요청 준비: requestId=" + requestId + ", lat=" + latitude + ", lng=" + longitude + ", count=" + count
                )
                val request = LocationCreateRequest(
                    latitude = latitude,
                    longitude = longitude,
                    count = count
                )

                val response = apiService.createLocation(
                    authorization = "Bearer $accessToken",
                    request = request
                )

                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody?.code == 200) {
                        Log.i(TAG, "서버 응답: ${responseBody.message}")
                        Log.i(TAG, "위치 정보 서버 저장 성공: $latitude, $longitude")
                        
                        // UI 스레드에서 성공 콜백 실행
                        CoroutineScope(Dispatchers.Main).launch {
//                            Toast.makeText(activity, "위치 정보가 저장되었습니다", Toast.LENGTH_SHORT).show()
                            onSuccess?.invoke(latitude, longitude)
                        }
                    } else {
                        val errorMsg = "서버 응답 오류: ${responseBody?.message}"
                        Log.e(TAG, errorMsg)
                        CoroutineScope(Dispatchers.Main).launch {
                            onError?.invoke(errorMsg)
                        }
                    }
                } else {
                    val rawRequestUrl: String = response.raw().request.url.toString()
                    val method: String = response.raw().request.method
                    val errorBody: String? = try { response.errorBody()?.string() } catch (e: Exception) { null }
                    val errorMsg = "네트워크 오류: ${response.code()} ${response.message()} | method=" + method + ", url=" + rawRequestUrl + (if (errorBody != null) ", errorBody=" + errorBody else "")
                    Log.e(TAG, errorMsg)
                    CoroutineScope(Dispatchers.Main).launch {
                        onError?.invoke(errorMsg)
                    }
                }
            } catch (e: Exception) {
                val errorMsg = "위치 저장 중 오류 발생: ${e.message}"
                Log.e(TAG, errorMsg, e)
                CoroutineScope(Dispatchers.Main).launch {
                    onError?.invoke(errorMsg)
                }
            }
        }
    }

   
 
    }
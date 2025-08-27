package com.example.hexarworkdemo.view.AfterHome

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.hexarworkdemo.R
import com.example.hexarworkdemo.controller.AfterHome.AfterHomeController
import com.example.hexarworkdemo.controller.UserScreen.UserProfileController
import com.example.hexarworkdemo.controller.UserScreen.UserProfileControllerImpl
import com.example.hexarworkdemo.model.user.User
import com.example.hexarworkdemo.model.user.UserModelImpl
import com.example.hexarworkdemo.utils.NetworkUtils
import com.example.hexarworkdemo.utils.SharedPreferencesTokenManager
import com.example.hexarworkdemo.view.Login.LoginActivity
import com.example.hexarworkdemo.view.UserScreen.UserProfileView
import com.example.hexarworkdemo.utils.WearMessageService
import com.example.hexarworkdemo.utils.HealthThresholds
import com.example.hexarworkdemo.utils.Severity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.hexarworkdemo.utils.CsvExporter
import com.example.hexarworkdemo.model.health.SensorData

class AfterHomeActivity : ComponentActivity(), UserProfileView {

	companion object {
		private const val TAG = "AfterHomeActivity"
		private const val BLUETOOTH_PERMISSION_REQUEST = 100
	}

	// 기존 사용자 프로필 관련
	private lateinit var userProfileController: UserProfileController
	private lateinit var tvUserNickname: TextView
	private lateinit var tvUserId: TextView

	// 새로 추가: 아두이노 관련
	private lateinit var arduinoController: AfterHomeController

	// 헬스 데이터 관련
	private var healthReceiver: BroadcastReceiver? = null

	// 마지막 수신 데이터 (변화량 계산용)
	private var lastHeartRate: Int? = null
	private var lastRespiratory: Int? = null
	private var lastBodyTemp: Double? = null
	private var lastAmbientTemp: Double? = null
	private var lastLumbarAngle: Int? = null

	// UI 컴포넌트들
	private lateinit var tvHeartrateNumber: TextView
	private lateinit var tvRespiratoryNumber: TextView
	private lateinit var tvTemperatureValue: TextView
	private lateinit var tvTemperatureAmbient: TextView
	private lateinit var tvLumbarAngle: TextView
	private lateinit var tvLumbarLabelKr: TextView
	private lateinit var cardLumbar: CardView
	private lateinit var containerLumbar: View
	private lateinit var containerTemperature: View
    private lateinit var containerHeartrate: View
    private lateinit var containerRespiratory: View
	private lateinit var rootContainer: ConstraintLayout
	private lateinit var tvHexarHumancare: TextView
	private var bannerView: View? = null
	private var btnBannerConfirm: TextView? = null
	private var isFallBannerVisible: Boolean = false

	// CSV 수집/저장
	private var isDataCollecting: Boolean = false
	private val collectedSensorData = mutableListOf<SensorData>()
	private lateinit var csvExporter: CsvExporter

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		setContentView(R.layout.activity_after_home)

		initializeViews()
		setupUserProfileController()
		setupArduinoController()

		// 사용자 프로필 로드
		userProfileController.loadUserProfile()

		// 헬스 데이터 수신 시작
		registerHealthReceiver()

		// CSV Exporter
		csvExporter = CsvExporter(this, "Samsung Sensor Data")

		// Bluetooth 권한 요청
		requestBluetoothPermissions()
	}

	private fun initializeViews() {
		// 기존 사용자 정보 UI
		tvUserNickname = findViewById(R.id.tv_user_nickname)
		tvUserId = findViewById(R.id.tv_user_id)

		// 헬스 데이터 UI
		tvHeartrateNumber = findViewById(R.id.tv_heartrate_number)
		tvRespiratoryNumber = findViewById(R.id.tv_respiratory_number)
		tvTemperatureValue = findViewById(R.id.tv_temperature_value)
		tvTemperatureAmbient = findViewById(R.id.tv_temperature_ambient)
		containerTemperature = findViewById(R.id.container_temperature)
        containerHeartrate = findViewById(R.id.container_heartrate)
        containerRespiratory = findViewById(R.id.container_respiratory)

		// 허리각 UI (레이아웃의 실제 ID 사용)
		tvLumbarAngle = findViewById(R.id.tv_lumbar_value)
		tvLumbarLabelKr = findViewById(R.id.tv_lumbar_label_kr)
		// tvLumbarStatus는 레이아웃에 없으므로 주석
		// ivFreeFallIcon은 레이아웃에 없으므로 주석
		cardLumbar = findViewById(R.id.card_lumbar)
		containerLumbar = findViewById(R.id.container_lumbar)

		// 루트 컨테이너 (동적 배너 추가용)
		rootContainer = findViewById(R.id.root_container)

		// 하단 Hexar Humancare - 데이터 수집 토글
		tvHexarHumancare = findViewById(R.id.tv_hexar_humancare)
		tvHexarHumancare.setOnClickListener {
			if (isDataCollecting) stopDataCollection() else startDataCollection()
		}
	}

	private fun setupUserProfileController() {
		val tokenManager = SharedPreferencesTokenManager(this)
		val apiService = NetworkUtils.getHexarWorkApiService()
		val userModel = UserModelImpl(apiService)
		userProfileController = UserProfileControllerImpl(this, userModel, tokenManager)
	}

	private fun setupArduinoController() {
		arduinoController = AfterHomeController(this)

		// Arduino Controller 콜백 설정
		arduinoController.onHealthDataUpdated = { healthData ->
			runOnUiThread {
				updateLumbarData(healthData.lumbarAngle, healthData.isFreeFallDetected)
			}
		}

		arduinoController.onFreeFallDetected = {
			runOnUiThread {
				showFallBanner(
					titleRes = R.string.fall_banner_title,
					subRes = R.string.fall_banner_subtitle
				)
			}
		}

		arduinoController.onLumbarRawUpdated = { angle, freeFall ->
			runOnUiThread {
				updateLumbarDataRaw(angle, freeFall)
			}
		}

		arduinoController.onApiError = { errorMessage ->
			runOnUiThread {
				showErrorToast(errorMessage)
			}
		}

		arduinoController.onArduinoConnectionChanged = { isConnected ->
			runOnUiThread {
				updateArduinoConnectionStatus(isConnected)
			}
		}
	}

	/**
	 * Bluetooth 권한 요청
	 */
	private fun requestBluetoothPermissions() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			val permissions = arrayOf(
				Manifest.permission.BLUETOOTH_CONNECT,
				Manifest.permission.BLUETOOTH_SCAN,
				Manifest.permission.ACCESS_FINE_LOCATION
			)

			val missingPermissions = permissions.filter {
				ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
			}

			if (missingPermissions.isNotEmpty()) {
				ActivityCompat.requestPermissions(
					this,
					missingPermissions.toTypedArray(),
					BLUETOOTH_PERMISSION_REQUEST
				)
			} else {
				// 권한이 이미 있으면 Arduino Controller 초기화
				arduinoController.initialize()
			}
		} else {
			// Android 12 미만: 위치 권한이 있어야 BLE 스캔 가능
			val permissions = arrayOf(
				Manifest.permission.ACCESS_FINE_LOCATION
			)
			val missing = permissions.filter {
				ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
			}
			if (missing.isNotEmpty()) {
				ActivityCompat.requestPermissions(
					this,
					missing.toTypedArray(),
					BLUETOOTH_PERMISSION_REQUEST
				)
			} else {
				arduinoController.initialize()
			}
		}
	}

	override fun onRequestPermissionsResult(
		requestCode: Int,
		permissions: Array<out String>,
		grantResults: IntArray
	) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults)

		when (requestCode) {
			BLUETOOTH_PERMISSION_REQUEST -> {
				if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
					Log.d(TAG, "Bluetooth 권한 승인됨")
					arduinoController.initialize()
				} else {
					Log.w(TAG, "Bluetooth 권한 거부됨")
					showErrorToast("Bluetooth 권한이 필요합니다.")
				}
			}
		}
	}

	/**
	 * Wear OS 헬스 데이터 수신 등록
	 */
	private fun registerHealthReceiver() {
		val filter = IntentFilter(WearMessageService.ACTION_HEALTH_DATA)
		val receiver = object : BroadcastReceiver() {
			override fun onReceive(context: android.content.Context?, intent: Intent?) {
				if (intent == null) return
				val hr = intent.getIntExtra(WearMessageService.EXTRA_HR, -1)
				val rr = intent.getIntExtra(WearMessageService.EXTRA_RR, -1)
				val obj = intent.getFloatExtra(WearMessageService.EXTRA_OBJ_TEMP, -1f)
				val amb = intent.getFloatExtra(WearMessageService.EXTRA_AMB_TEMP, -1f)
				// 테스트용: 허리각/낙상도 브로드캐스트로 처리
				val lumbar = intent.getFloatExtra(WearMessageService.EXTRA_LUMBAR, -1f)
				val freeFall = intent.getBooleanExtra("freeFallDetected", false)

				updateHeartrate(hr)
				updateRespiratory(rr)
				updateTemperature(obj, amb)
				// 허리각/낙상 처리 (테스트 브로드캐스트 지원) - 아두이노 값 그대로 반영
				if (lumbar >= 0f || freeFall) {
					if (lumbar >= 0f) {
						updateLumbarDataRaw(lumbar, freeFall)
					} else {
						updateLumbarData(lastLumbarAngle ?: 0, freeFall)
					}
				}

				// CSV 수집 중이면 샘플 저장
				if (isDataCollecting) {
					val sample = SensorData(
						timestamp = System.currentTimeMillis(),
						heartRate = if (hr >= 0) hr else null,
						temperature = if (obj >= 0f) obj else null,
						ambientTemperature = if (amb >= 0f) amb else null,
						respiratory = if (rr >= 0) rr.toFloat() else null,
						ppgAvg = null
					)
					collectedSensorData.add(sample)
				}
			}
		}

		ContextCompat.registerReceiver(
			this,
			receiver,
			filter,
			ContextCompat.RECEIVER_EXPORTED
		)

		healthReceiver = receiver
	}

	private fun startDataCollection() {
		isDataCollecting = true
		collectedSensorData.clear()
		Toast.makeText(this, "센서 데이터 수집이 시작되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "📱 [AfterHome] 센서 데이터 수집 시작")
	}

	private fun stopDataCollection() {
		isDataCollecting = false
		Toast.makeText(this, "센서 데이터 수집이 중단되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "📱 [AfterHome] 센서 데이터 수집 중단, CSV 저장 시도")
		if (collectedSensorData.isEmpty()) {
			Toast.makeText(this, "수집된 센서 데이터가 없습니다", Toast.LENGTH_SHORT).show()
			return
		}
		try {
			val filePath = csvExporter.exportToCsv(collectedSensorData)
			if (filePath != null) {
				Toast.makeText(this, "CSV 파일 저장 완료\n$filePath", Toast.LENGTH_LONG).show()
				Log.i(TAG, "📱 [AfterHome] CSV 저장 성공: $filePath")
			} else {
				Toast.makeText(this, "CSV 파일 저장 실패", Toast.LENGTH_SHORT).show()
				Log.e(TAG, "📱 [AfterHome] CSV 저장 실패")
			}
		} catch (e: Exception) {
			Toast.makeText(this, "CSV 저장 중 오류가 발생했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
			Log.e(TAG, "📱 [AfterHome] CSV 저장 오류", e)
		}
	}

	/**
	 * 심박수 업데이트
	 */
	private fun updateHeartrate(value: Int) {
		if (value < 0) return
		tvHeartrateNumber.text = value.toString()
		val severity = HealthThresholds.classifyHeartRate(value)
		Log.d(TAG, "HR severity: $severity")

		// 배너 매핑 (WARNING 단계에서만 표시, 고/저 구분)
		if (severity == Severity.WARNING) {
			when {
				value >= 180 -> showMetricBanner(R.string.banner_hr_high_title, R.string.banner_hr_high_sub)
				value <= 40 -> showMetricBanner(R.string.banner_hr_low_title, R.string.banner_hr_low_sub)
			}
			// 경고 스타일: 배경은 유지, 텍스트만 빨간색
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
		} else {
			// 정상 스타일 복원 (카드 배경은 원색 유지)
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, android.R.color.white))
			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, android.R.color.white))
		}

		updateDelta(
			old = lastHeartRate?.toDouble(),
			new = value.toDouble(),
			arrowId = R.id.tv_heartrate_trend_arrow,
			valueId = R.id.tv_heartrate_trend_value
		)
		lastHeartRate = value
	}

	/**
	 * 호흡수 업데이트
	 */
	private fun updateRespiratory(value: Int) {
		if (value < 0) return
		tvRespiratoryNumber.text = value.toString()
		val severity = HealthThresholds.classifyRespiratoryRate(value)
		Log.d(TAG, "RR severity: $severity")

		if (severity == Severity.WARNING) {
			when {
				value >= 30 -> showMetricBanner(R.string.banner_rr_high_title, R.string.banner_rr_high_sub)
				value <= 8 -> showMetricBanner(R.string.banner_rr_low_title, R.string.banner_rr_low_sub)
			}
			// 경고 스타일: 배경은 유지, 텍스트만 빨간색
			tvRespiratoryNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_respiratory_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_respiratory_count_label).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
		} else {
			// 정상 스타일 복원
			tvRespiratoryNumber.setTextColor(ContextCompat.getColor(this, android.R.color.white))
			findViewById<TextView>(R.id.tv_respiratory_unit).setTextColor(ContextCompat.getColor(this, android.R.color.white))
			findViewById<TextView>(R.id.tv_respiratory_count_label).setTextColor(ContextCompat.getColor(this, android.R.color.white))
		}

		updateDelta(
			old = lastRespiratory?.toDouble(),
			new = value.toDouble(),
			arrowId = R.id.tv_respiratory_trend_arrow,
			valueId = R.id.tv_respiratory_trend_value
		)
		lastRespiratory = value
	}

	/**
	 * 체온 업데이트
	 */
	private fun updateTemperature(obj: Float, amb: Float) {
		if (obj >= 0f) {
			tvTemperatureValue.text = String.format("%.1f°C", obj)
			val severity = HealthThresholds.classifyTemperature(obj.toDouble())
			Log.d(TAG, "Temp severity: $severity")
			if (severity == Severity.WARNING) {
				when {
					obj.toDouble() >= 39.5 -> showMetricBanner(R.string.banner_temp_high_title, R.string.banner_temp_high_sub)
					obj.toDouble() <= 32.0 -> showMetricBanner(R.string.banner_temp_low_title, R.string.banner_temp_low_sub)
				}
				// 경고 시: 배경색 유지 + 보더를 foreground로 덮어씌움 (고/저체온 공통)
				containerTemperature.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
				containerTemperature.foreground = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
				tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			} else {
				// 정상 시: 기본 카드 스타일로 복원
				containerTemperature.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
				containerTemperature.foreground = null
				tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.text_black))
				when {
					obj.toDouble() >= 39.5 -> {}
					obj.toDouble() <= 32.0 -> {}
				}
			}
			lastBodyTemp = obj.toDouble()
		}
		if (amb >= 0f) {
			tvTemperatureAmbient.text = String.format("/%.1f°C", amb)
			lastAmbientTemp = amb.toDouble()
		}
	}

	/**
	 * 허리각 데이터 업데이트 (아두이노에서 수신)
	 */
	private fun updateLumbarData(angle: Int, freeFallDetected: Boolean) {
		tvLumbarAngle.text = "${angle}°"

		// 낙상 또는 위험 각도
		if (freeFallDetected || arduinoController.isDangerousLumbarAngle(angle)) {
			containerLumbar.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
			containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
			tvLumbarAngle.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			// 빨간색 동그라미: 6x6 drawable을 '허리각' 텍스트 끝에 배치
			tvLumbarAngle.text = "${angle}°"
			val dot = ContextCompat.getDrawable(this, R.drawable.red_dot_small)
			val sizePx = (6 * resources.displayMetrics.density).toInt()
			dot?.setBounds(0, 0, sizePx, sizePx)
			tvLumbarLabelKr.setCompoundDrawables(null, null, dot, null)
			tvLumbarLabelKr.compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.text_margin_top_medium)
			Log.w(TAG, if (freeFallDetected) "낙상 감지: ${angle}°" else "위험한 허리각도 감지: ${angle}°")
			showFallBanner(R.string.fall_banner_title, R.string.fall_banner_subtitle)
		} else {
			// 정상: 기본 흰색, 기본 텍스트 색
			containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
			containerLumbar.setBackgroundResource(0)
			containerLumbar.setBackground(ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray))
			tvLumbarAngle.setTextColor(ContextCompat.getColor(this, android.R.color.black))
			tvLumbarLabelKr.setCompoundDrawables(null, null, null, null)
		}

		lastLumbarAngle = angle

		Log.d(TAG, "허리각 업데이트: ${angle}°, 낙상: $freeFallDetected")
	}

	private fun updateLumbarDataRaw(angle: Float, freeFallDetected: Boolean) {
		tvLumbarAngle.text = "${angle.toInt()}°"  // 정수만 표시
		val isDanger = freeFallDetected || kotlin.math.abs(angle) > 100f
		if (isDanger) {
			// 배경색을 먼저 적용하고 경고 보더를 덮어씌움
			containerLumbar.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
			containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
			tvLumbarAngle.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			val dot = ContextCompat.getDrawable(this, R.drawable.red_dot_small)
			val sizePx = (6 * resources.displayMetrics.density).toInt()
			dot?.setBounds(0, 0, sizePx, sizePx)
			tvLumbarLabelKr.setCompoundDrawables(null, null, dot, null)
			tvLumbarLabelKr.compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.text_margin_top_medium)
			// 경고 배너 보장
			showFallBanner(R.string.fall_banner_title, R.string.fall_banner_subtitle)
		} else {
			containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
			tvLumbarAngle.setTextColor(ContextCompat.getColor(this, android.R.color.black))
			tvLumbarLabelKr.setCompoundDrawables(null, null, null, null)
		}
		lastLumbarAngle = angle.toInt()
		Log.d(TAG, "허리각 업데이트(raw): ${angle}°, 낙상: $freeFallDetected")
	}

	private fun showMetricBanner(titleRes: Int, subRes: Int) {
		showFallBanner(titleRes, subRes)
	}

	/**
	 * 경고 배너 표시/숨김/로그
	 */
	private fun showFallBanner(titleRes: Int, subRes: Int) {
		if (isFallBannerVisible) {
			// 텍스트만 교체
			bannerView?.findViewById<TextView>(R.id.tv_banner_title)?.setText(titleRes)
			bannerView?.findViewById<TextView>(R.id.tv_banner_subtitle)?.setText(subRes)
			bannerView?.bringToFront()
			return
		}
		val inflater = LayoutInflater.from(this)
		val bannerHost = findViewById<ViewGroup>(R.id.banner_container)
		val view = inflater.inflate(R.layout.view_warning_banner, bannerHost, false)
		view.findViewById<TextView>(R.id.tv_banner_title).setText(titleRes)
		view.findViewById<TextView>(R.id.tv_banner_subtitle).setText(subRes)
		// 레이아웃 제약 조건: 로고 아래, 좌우 부모에 맞춤
		view.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
		view.elevation = 16f
		bannerView = view
		btnBannerConfirm = view.findViewById(R.id.btn_banner_confirm)
		btnBannerConfirm?.setOnClickListener {
			logFallConfirmation()
			hideFreeFallBanner()
		}
		bannerHost.addView(view)
		view.bringToFront()
		view.alpha = 0f
		view.animate().alpha(1f).setDuration(200).start()
		isFallBannerVisible = true
		Log.w(TAG, "경고 배너 표시: ${getString(titleRes)}")
	}

	private fun hideFreeFallBanner() {
		if (!isFallBannerVisible) return
		bannerView?.animate()?.alpha(0f)?.setDuration(150)?.withEndAction {
			rootContainer.removeView(bannerView)
			bannerView = null
			isFallBannerVisible = false
		}?.start()
		Log.d(TAG, "경고 배너 숨김")
	}

	private fun logFallConfirmation() {
		try {
			val sdf = SimpleDateFormat("yyyy-MM-dd (E) HH:mm:ss", Locale.KOREA)
			val timestamp = sdf.format(Date())
			val prefs = getSharedPreferences("fall_logs", MODE_PRIVATE)
			val existing = prefs.getString("confirm_logs", "") ?: ""
			val updated = if (existing.isBlank()) timestamp else "$existing\n$timestamp"
			prefs.edit().putString("confirm_logs", updated).apply()
			Log.i(TAG, "낙상/경고 확인 로그 저장: $timestamp")
		} catch (e: Exception) {
			Log.e(TAG, "확인 로그 저장 실패", e)
		}
	}

	/**
	 * 에러 토스트 표시
	 */
	private fun showErrorToast(message: String) {
		Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
		Log.w(TAG, "에러: $message")
	}

	/**
	 * 일반 토스트 표시
	 */
	private fun showToast(message: String) {
		Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
	}

	override fun onResume() {
		super.onResume()
		// 센서 추적 시작
		arduinoController.startTracking()
		Log.d(TAG, "Activity Resume - 센서 추적 시작")
	}

	override fun onPause() {
		super.onPause()
		// 센서 추적 중지
		arduinoController.stopTracking()
		Log.d(TAG, "Activity Pause - 센서 추적 중지")
	}

	// ===== UserProfileView 인터페이스 구현 =====

	override fun showLoading() {
		tvUserNickname.text = "사용자 정보 로딩 중..."
		tvUserId.text = " ID: 로딩 중 ..."
		Log.d(TAG, "사용자 정보 로딩 시작")
	}

	override fun hideLoading() {
		Log.d(TAG, "사용자 정보 로딩 완료")
	}

	override fun showUserProfile(user: User) {
		try {
			tvUserNickname.text = "${user.nickname}님"
			tvUserId.text = "ID: ${user.id}"
			Log.d(TAG, "사용자 정보 표시 완료: ${user.nickname}")
		} catch (e: Exception) {
			Log.e(TAG, "사용자 정보 바인딩 실패", e)
		}
	}

	override fun showError(message: String) {
		tvUserNickname.text = "사용자 정보 로딩 실패"
		tvUserId.text = "오류 발생"
		Toast.makeText(this, "사용자 정보 로딩 실패", Toast.LENGTH_SHORT).show()
		Log.e(TAG, "사용자 정보 로딩 실패: $message")
	}

	override fun redirectToLogin() {
		Log.w(TAG, "AccessToken 없음. 로그인 화면으로 이동")
		val intent = Intent(this, LoginActivity::class.java)
		intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
		startActivity(intent)
		finish()
	}

	override fun clearErrors() {
		// 에러 클리어 로직 (필요시 구현)
	}

	override fun onDestroy() {
		super.onDestroy()

		// Controller 정리
		userProfileController.onDestroy()
		arduinoController.cleanup()

		// BroadcastReceiver 해제
		healthReceiver?.let {
			try {
				unregisterReceiver(it)
			} catch (_: Exception) {}
			healthReceiver = null
		}

		Log.d(TAG, "Activity 리소스 정리 완료")
	}

	// ===== Helper methods =====
	private fun updateArduinoConnectionStatus(isConnected: Boolean) {
		val statusText = if (isConnected) "연결됨" else "연결 안됨"
		Log.d(TAG, "아두이노 연결 상태: $statusText")
		if (!isConnected) {
			showErrorToast("아두이노 연결이 끊어졌습니다.")
		}
	}

	private fun updateDelta(old: Double?, new: Double, arrowId: Int, valueId: Int) {
		val arrowView = findViewById<TextView>(arrowId)
		val valueView = findViewById<TextView>(valueId)
		if (old == null) {
			valueView.text = " --"
			arrowView.text = ""
			return
		}
		val diff = (new - old)
		val sign = when {
			diff > 0 -> "▲"
			diff < 0 -> "▼"
			else -> "="
		}
		arrowView.text = sign
		valueView.text = String.format(" %s", kotlin.math.abs(diff).toInt())
	}
}
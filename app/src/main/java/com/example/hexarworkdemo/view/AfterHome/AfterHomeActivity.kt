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
import android.widget.Button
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
import com.example.hexarworkdemo.controller.UserScreen.HealthDataController
import com.example.hexarworkdemo.controller.UserScreen.HealthDataControllerImpl
import com.example.hexarworkdemo.model.health.HealthData
import com.example.hexarworkdemo.model.user.User
import com.example.hexarworkdemo.model.user.UserModelImpl
import com.example.hexarworkdemo.model.health.HealthModelImpl
import com.example.hexarworkdemo.utils.NetworkUtils
import com.example.hexarworkdemo.utils.SharedPreferencesTokenManager
import com.example.hexarworkdemo.view.Login.LoginActivity
import com.hexarhumancare.hexarwork.BuildConfig
import com.example.hexarworkdemo.view.UserScreen.UserProfileView
import com.example.hexarworkdemo.utils.WearableListenerService
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.example.hexarworkdemo.utils.HealthThresholds
import com.example.hexarworkdemo.utils.Severity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.hexarworkdemo.utils.CsvExporter
import com.example.hexarworkdemo.model.health.SensorData
import com.example.hexarworkdemo.view.UserScreen.HealthDataView

class AfterHomeActivity : ComponentActivity(),
	UserProfileView,
	HealthDataView {
	companion object {
		private const val TAG = "AfterHomeActivity"
		private const val BLUETOOTH_PERMISSION_REQUEST = 100
	}

	// 기존 사용자 프로필 관련
	private lateinit var userProfileController: UserProfileController
	private lateinit var tvUserNickname: TextView
	private lateinit var tvUserId: TextView

	// 아두이노 관련
	private lateinit var arduinoController: AfterHomeController

	// 건강 데이터 컨트롤러 추가
	private lateinit var healthController: HealthDataController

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

	// 웨어러블 연결 관련
	private lateinit var tvWearableStatusValue: TextView
	private lateinit var btnConnectWearable: Button
	private var isWearableConnected = false
	private var bannerView: View? = null
	private var btnBannerConfirm: TextView? = null
	private var isFallBannerVisible: Boolean = false

	// CSV 수집/저장
	private var isDataCollecting: Boolean = false
	private val collectedSensorData = mutableListOf<SensorData>()
	private lateinit var csvExporter: CsvExporter
	// HealthDataView: 최근 건강 데이터 보관
	private var currentHealthData: com.example.hexarworkdemo.model.health.HealthData? = null

	// Data Layer 수신 백업용 런타임 리스너 (서비스가 바인딩 안 될 때 대비)
	private val wearableMessageListener = MessageClient.OnMessageReceivedListener { event: MessageEvent ->
		try {
			Log.i(TAG, "[DL] onMessageReceived (Activity): path=${event.path}, bytes=${event.data?.size ?: 0}")
			if (event.path == "/sensor_data") {
				val payload = event.data?.toString(Charsets.UTF_8) ?: return@OnMessageReceivedListener
				Log.i(TAG, "[DL] payload: ${payload.replace("\n", " | ")}")
				// 서비스와 동일 포맷으로 브로드캐스트 전달
				val data = payload.lines().associate {
					val kv = it.trim()
					val idx = kv.indexOf(':')
					if (idx <= 0) "" to "" else kv.substring(0, idx).trim() to kv.substring(idx + 1).trim()
				}
				val intent = Intent(WearableListenerService.ACTION_HEALTH_DATA).apply {
					setPackage(packageName)
					data["Heart Rate"]?.toIntOrNull()?.let { putExtra(WearableListenerService.EXTRA_HR, it) }
					data["Respiratory Rate"]?.toIntOrNull()?.let { putExtra(WearableListenerService.EXTRA_RR, it) }
					data["Object Temperature"]?.toDoubleOrNull()?.toFloat()?.let { putExtra(WearableListenerService.EXTRA_OBJ_TEMP, it) }
					data["Ambient Temperature"]?.toDoubleOrNull()?.toFloat()?.let { putExtra(WearableListenerService.EXTRA_AMB_TEMP, it) }
				}
				sendBroadcast(intent)
				Log.i(TAG, "[DL] broadcast relayed to ACTION_HEALTH_DATA")
			}
		} catch (e: Exception) {
			Log.e(TAG, "[DL] onMessageReceived error: ${e.message}", e)
		}
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		setContentView(R.layout.activity_after_home)

		initializeViews()
		setupUserProfileController()
		setupArduinoController()
		setupHealthController()  // 새로 추가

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
		cardLumbar = findViewById(R.id.card_lumbar)
		containerLumbar = findViewById(R.id.container_lumbar)

		// 루트 컨테이너 (동적 배너 추가용)
		rootContainer = findViewById(R.id.root_container)

		// 웨어러블 연결 상태 UI
		tvWearableStatusValue = findViewById(R.id.tv_wearable_status_value)
		btnConnectWearable = findViewById(R.id.btn_connect_wearable)
		btnConnectWearable.setOnClickListener {
			if (isWearableConnected) {
				disconnectWearable()
			} else {
				connectWearable()
			}
		}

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

	// 새로 추가: HealthDataController 설정
	private fun setupHealthController() {
		try {
			val tokenManager = SharedPreferencesTokenManager(this)
			val apiService = NetworkUtils.getHexarWorkApiService()
			val healthModel = HealthModelImpl(apiService)

			healthController = HealthDataControllerImpl(this, healthModel, tokenManager)
			Log.d(TAG, "HealthDataController 초기화 완료")
		} catch (e: Exception) {
			Log.e(TAG, "HealthDataController 초기화 실패: ${e.message}", e)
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
				arduinoController.initialize()
			}
		} else {
			val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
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
		Log.d(TAG, "=== registerHealthReceiver 시작 ===")

		// 워치 데이터 수신을 위한 필터 (WearableListenerService에서 오는 데이터)
		val wearFilter = IntentFilter(WearableListenerService.ACTION_HEALTH_DATA)
		Log.d(TAG, "WearableListenerService 필터 생성: ${WearableListenerService.ACTION_HEALTH_DATA}")

		// 워치에서 직접 보내는 브로드캐스트도 수신 (백업용)
		val directWearFilter = IntentFilter("com.example.wear.ACTION_SENSOR_DATA")
		Log.d(TAG, "Direct Wear 필터 생성: com.example.wear.ACTION_SENSOR_DATA")

		val wearReceiver = object : BroadcastReceiver() {
			override fun onReceive(context: android.content.Context?, intent: Intent?) {
				Log.d(TAG, "=== onReceive 호출됨 ===")

				if (intent == null) {
					Log.w(TAG, "Intent가 null입니다")
					return
				}

				Log.i(TAG, "수신된 브로드캐스트 액션: ${intent.action}")
				Log.d(TAG, "Intent extras: ${intent.extras?.keySet()?.joinToString(", ")}")

				// WearableListenerService를 통한 데이터
				if (intent.action == WearableListenerService.ACTION_HEALTH_DATA) {
					Log.i(TAG, "WearableListenerService 데이터 수신됨!")

					val hr = intent.getIntExtra(WearableListenerService.EXTRA_HR, -1)
					val rr = intent.getIntExtra(WearableListenerService.EXTRA_RR, -1)
					val obj = intent.getFloatExtra(WearableListenerService.EXTRA_OBJ_TEMP, -1f)
					val amb = intent.getFloatExtra(WearableListenerService.EXTRA_AMB_TEMP, -1f)
					val lumbar = intent.getFloatExtra(WearableListenerService.EXTRA_LUMBAR, -1f)
					val freeFall = intent.getBooleanExtra("freeFallDetected", false)

					Log.i(TAG, "파싱된 데이터: HR=$hr, RR=$rr, OT=$obj, AT=$amb, LA=$lumbar, FF=$freeFall")
					updateWearHealthData(hr, rr, obj, amb, lumbar, freeFall)
				}
				// 워치에서 직접 보내는 데이터
				else if (intent.action == "com.example.wear.ACTION_SENSOR_DATA") {
					Log.i(TAG, "Direct Wear 데이터 수신됨!")

					val hr = intent.getIntExtra("heartRate", -1)
					val rr = intent.getIntExtra("respiratoryRate", -1)
					val obj = intent.getFloatExtra("objectTemperature", -1f)
					val amb = intent.getFloatExtra("ambientTemperature", -1f)

					Log.i(TAG, "파싱된 직접 데이터: HR=$hr, RR=$rr, OT=$obj, AT=$amb")
					updateWearHealthData(hr, rr, obj, amb, -1f, false)
				}
				else {
					Log.w(TAG, "알 수 없는 액션: ${intent.action}")
				}
			}
		}

		try {
			// 두 필터 모두 등록
			ContextCompat.registerReceiver(
				this,
				wearReceiver,
				wearFilter,
				ContextCompat.RECEIVER_EXPORTED
			)
			Log.i(TAG, "WearableListenerService 브로드캐스트 리시버 등록 완료")

			ContextCompat.registerReceiver(
				this,
				wearReceiver,
				directWearFilter,
				ContextCompat.RECEIVER_EXPORTED
			)
			Log.i(TAG, "Direct Wear 브로드캐스트 리시버 등록 완료")

			healthReceiver = wearReceiver

		} catch (e: Exception) {
			Log.e(TAG, "브로드캐스트 리시버 등록 실패: ${e.message}", e)
		}

		Log.d(TAG, "=== registerHealthReceiver 완료 ===")
	}

	/**
	 * 워치에서 받은 건강 데이터를 UI에 업데이트
	 */
	private fun updateWearHealthData(
		heartRate: Int,
		respiratoryRate: Int,
		objectTemp: Float,
		ambientTemp: Float,
		lumbarAngle: Float,
		freeFallDetected: Boolean
	) {
		Log.d(TAG, "워치 데이터 업데이트: HR=$heartRate, RR=$respiratoryRate, Temp=$objectTemp, Ambient=$ambientTemp")

		// 유효한 데이터만 UI 업데이트
		if (heartRate >= 0) {
			updateHeartrate(heartRate)
			lastHeartRate = heartRate
		}

		if (respiratoryRate >= 0) {
			updateRespiratory(respiratoryRate)
			lastRespiratory = respiratoryRate
		}

		if (objectTemp >= 0f) {
			updateTemperature(objectTemp, ambientTemp)
			lastBodyTemp = objectTemp.toDouble()
			lastAmbientTemp = ambientTemp.toDouble()
		}

		// 허리각 데이터가 있으면 업데이트
		if (lumbarAngle >= 0f) {
			updateLumbarDataRaw(lumbarAngle, freeFallDetected)
		}

		// 서버 저장 기능 추가
		saveToServer(heartRate, respiratoryRate, objectTemp, ambientTemp, lumbarAngle)

		// CSV 수집 중이면 샘플 저장
		if (isDataCollecting) {
			val sample = SensorData(
				timestamp = System.currentTimeMillis(),
				heartRate = if (heartRate >= 0) heartRate else null,
				temperature = if (objectTemp >= 0f) objectTemp else null,
				ambientTemperature = if (ambientTemp >= 0f) ambientTemp else null,
				respiratory = if (respiratoryRate >= 0) respiratoryRate.toFloat() else null,
				ppgAvg = null
			)
			collectedSensorData.add(sample)
		}
	}

	// 새로 추가: 서버 저장 함수
	private fun saveToServer(
		heartRate: Int,
		respiratoryRate: Int,
		objectTemp: Float,
		ambientTemp: Float,
		lumbarAngle: Float
	) {
		try {
			// 유효한 데이터가 하나라도 있는지 확인
			if (heartRate < 0 && respiratoryRate < 0 && objectTemp < 0f && ambientTemp < 0f && lumbarAngle < 0f) {
				Log.v(TAG, "서버 저장 스킵: 유효한 데이터 없음")
				return
			}

			// HealthDataRequest 모델에 맞는 타입으로 변환
			val validHeartRate = if (heartRate > 0) heartRate else 0  // Int
			val validRespiratory = if (respiratoryRate > 0) respiratoryRate else 0  // Int
			val validObjectTemp = if (objectTemp >= 0f) objectTemp.toDouble() else 0.0  // Double
			val validAmbientTemp = if (ambientTemp >= 0f) ambientTemp.toDouble() else 0.0  // Double
			val validLumbarAngle = if (lumbarAngle >= 0f) lumbarAngle.toDouble() else 0.0  // Double

			Log.d(TAG, "서버 저장 시도: HR=$validHeartRate, RR=$validRespiratory, OT=$validObjectTemp")

			// HealthDataController를 통해 서버 저장
			if (::healthController.isInitialized) {
				healthController.saveWatchHealthData(
					heartRate = validHeartRate,
					respiratoryRate = validRespiratory,
					bodyTemperature = validObjectTemp,
					ambientTemperature = validAmbientTemp,
					lumbarAngle = validLumbarAngle
				)
				Log.i(TAG, "워치 건강 데이터 서버 저장 완료")
			} else {
				Log.w(TAG, "HealthController가 초기화되지 않음 - 서버 저장 스킵")
			}

		} catch (e: Exception) {
			Log.e(TAG, "서버 저장 중 오류: ${e.message}", e)
		}
	}

	private fun startDataCollection() {
		isDataCollecting = true
		collectedSensorData.clear()
		Toast.makeText(this, "센서 데이터 수집이 시작되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "센서 데이터 수집 시작")
	}

	private fun stopDataCollection() {
		isDataCollecting = false
		Toast.makeText(this, "센서 데이터 수집이 중단되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "센서 데이터 수집 중단, CSV 저장 시도")
		if (collectedSensorData.isEmpty()) {
			Toast.makeText(this, "수집된 센서 데이터가 없습니다", Toast.LENGTH_SHORT).show()
			return
		}
		try {
			val filePath = csvExporter.exportToCsv(collectedSensorData)
			if (filePath != null) {
				Toast.makeText(this, "CSV 파일 저장 완료\n$filePath", Toast.LENGTH_LONG).show()
				Log.i(TAG, "CSV 저장 성공: $filePath")
			} else {
				Toast.makeText(this, "CSV 파일 저장 실패", Toast.LENGTH_SHORT).show()
				Log.e(TAG, "CSV 저장 실패")
			}
		} catch (e: Exception) {
			Toast.makeText(this, "CSV 저장 중 오류가 발생했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
			Log.e(TAG, "CSV 저장 오류", e)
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

		if (severity == Severity.WARNING) {
			when {
				value >= 180 -> showMetricBanner(R.string.banner_hr_high_title, R.string.banner_hr_high_sub)
				value <= 40 -> showMetricBanner(R.string.banner_hr_low_title, R.string.banner_hr_low_sub)
			}
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
		} else if (severity == Severity.CAUTION) {
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_org_text))
			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_org_text))
		} else {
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
			tvRespiratoryNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_respiratory_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_respiratory_count_label).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
		} else if (severity == Severity.CAUTION) {
			tvRespiratoryNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_org_text))
			findViewById<TextView>(R.id.tv_respiratory_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_org_text))
			findViewById<TextView>(R.id.tv_respiratory_count_label).setTextColor(ContextCompat.getColor(this, R.color.warn_org_text))
		} else {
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

			containerTemperature.background = null
			containerTemperature.foreground = null
			if (severity == Severity.WARNING) {
				containerTemperature.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
				containerTemperature.foreground = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
				tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			} else if (severity == Severity.CAUTION) {
				containerTemperature.background = ContextCompat.getDrawable(this, R.drawable.cardiac_caution_orange_border)
				tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.warn_org_text))
			} else {
				containerTemperature.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
				tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.text_black))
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

		if (freeFallDetected || arduinoController.isDangerousLumbarAngle(angle)) {
			containerLumbar.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
			containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
			tvLumbarAngle.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			tvLumbarAngle.text = "${angle}°"
			val dot = ContextCompat.getDrawable(this, R.drawable.red_dot_small)
			val sizePx = (6 * resources.displayMetrics.density).toInt()
			dot?.setBounds(0, 0, sizePx, sizePx)
			tvLumbarLabelKr.setCompoundDrawables(null, null, dot, null)
			tvLumbarLabelKr.compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.text_margin_top_medium)
			Log.w(TAG, if (freeFallDetected) "낙상 감지: ${angle}°" else "위험한 허리각도 감지: ${angle}°")
			showFallBanner(R.string.fall_banner_title, R.string.fall_banner_subtitle)
		} else {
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
		tvLumbarAngle.text = "${angle.toInt()}°"
		val isDanger = freeFallDetected || kotlin.math.abs(angle) > 100f
		if (isDanger) {
			containerLumbar.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
			containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
			tvLumbarAngle.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			val dot = ContextCompat.getDrawable(this, R.drawable.red_dot_small)
			val sizePx = (6 * resources.displayMetrics.density).toInt()
			dot?.setBounds(0, 0, sizePx, sizePx)
			tvLumbarLabelKr.setCompoundDrawables(null, null, dot, null)
			tvLumbarLabelKr.compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.text_margin_top_medium)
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
	 * 웨어러블 연결 상태 자동 확인
	 */
	private fun checkWearableConnection() {
		try {
			val nodeClient = com.google.android.gms.wearable.Wearable.getNodeClient(this)
			nodeClient.connectedNodes.addOnSuccessListener { nodes ->
				val connected = nodes.isNotEmpty()
				if (connected != isWearableConnected) {
					isWearableConnected = connected
					updateWearableStatus(connected)

					if (connected) {
						Log.i(TAG, "웨어러블 디바이스 자동 연결됨: ${nodes.size}개")
						val deviceNames = nodes.map { it.displayName }.joinToString(", ")
						Toast.makeText(this, "웨어러블 자동 연결됨: $deviceNames", Toast.LENGTH_SHORT).show()
					} else {
						Log.i(TAG, "웨어러블 디바이스 연결 해제됨")
					}
				}
			}.addOnFailureListener { e ->
				Log.e(TAG, "웨어러블 연결 상태 확인 실패: ${e.message}")
			}
		} catch (e: Exception) {
			Log.e(TAG, "웨어러블 연결 상태 확인 중 오류: ${e.message}")
		}
	}

	/**
	 * 웨어러블 디바이스 연결
	 */
	private fun connectWearable() {
		try {
			Log.i(TAG, "웨어러블 디바이스 연결 시도")

			val nodeClient = com.google.android.gms.wearable.Wearable.getNodeClient(this)
			nodeClient.connectedNodes.addOnSuccessListener { nodes ->
				if (nodes.isNotEmpty()) {
					Log.i(TAG, "연결된 웨어러블 디바이스 발견: ${nodes.size}개")
					isWearableConnected = true
					updateWearableStatus(true)

					val deviceNames = nodes.map { it.displayName }.joinToString(", ")
					Toast.makeText(this, "웨어러블 연결됨: $deviceNames", Toast.LENGTH_SHORT).show()
				} else {
					Log.w(TAG, "연결된 웨어러블 디바이스가 없습니다")
					Toast.makeText(this, "웨어러블 디바이스를 연결해주세요", Toast.LENGTH_SHORT).show()
				}
			}.addOnFailureListener { e ->
				Log.e(TAG, "웨어러블 연결 확인 실패: ${e.message}")
				Toast.makeText(this, "웨어러블 연결 확인 실패", Toast.LENGTH_SHORT).show()
			}

		} catch (e: Exception) {
			Log.e(TAG, "웨어러블 연결 중 오류: ${e.message}")
			Toast.makeText(this, "웨어러블 연결 중 오류 발생", Toast.LENGTH_SHORT).show()
		}
	}

	/**
	 * 웨어러블 디바이스 연결 해제
	 */
	private fun disconnectWearable() {
		Log.i(TAG, "웨어러블 디바이스 연결 해제")
		isWearableConnected = false
		updateWearableStatus(false)
		Toast.makeText(this, "웨어러블 연결 해제됨", Toast.LENGTH_SHORT).show()
	}

	/**
	 * 웨어러블 연결 상태 UI 업데이트
	 */
	private fun updateWearableStatus(connected: Boolean) {
		runOnUiThread {
			if (connected) {
				tvWearableStatusValue.text = "연결됨"
				tvWearableStatusValue.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))
				btnConnectWearable.text = "해제"
				btnConnectWearable.background = ContextCompat.getDrawable(this, R.drawable.btn_white_rounded)
				btnConnectWearable.setTextColor(ContextCompat.getColor(this, android.R.color.black))
			} else {
				tvWearableStatusValue.text = "연결 안됨"
				tvWearableStatusValue.setTextColor(ContextCompat.getColor(this, R.color.text_gray))
				btnConnectWearable.text = "연결"
				btnConnectWearable.background = ContextCompat.getDrawable(this, R.drawable.btn_blue_rounded)
				btnConnectWearable.setTextColor(ContextCompat.getColor(this, android.R.color.white))
			}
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
		try {
			if (::arduinoController.isInitialized) {
				arduinoController.startTracking()
				Log.d(TAG, "Activity Resume - 센서 추적 시작")
			} else {
				Log.w(TAG, "arduinoController 미초기화 - startTracking 생략")
			}

			// Data Layer 런타임 리스너 등록 (서비스 바인딩 보강)
			try { Wearable.getMessageClient(this).addListener(wearableMessageListener) } catch (_: Exception) {}

			checkWearableConnection()
		} catch (e: Exception) {
			Log.e(TAG, "onResume 중 오류", e)
		}
	}

	override fun onPause() {
		super.onPause()
		try {
			if (::arduinoController.isInitialized) {
				arduinoController.stopTracking()
				Log.d(TAG, "Activity Pause - 센서 추적 중지")
			}
			// DL 리스너 해제
			try { Wearable.getMessageClient(this).removeListener(wearableMessageListener) } catch (_: Exception) {}
		} catch (e: Exception) {
			Log.e(TAG, "onPause 중 오류", e)
		}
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
		// 디버그 빌드에서는 로그인 리다이렉트를 임시로 비활성화해 AfterHome에서 수신 리시버 테스트를 가능하게 함
		if (BuildConfig.DEBUG) {
			Log.w(TAG, "AccessToken 없음(디버그) - 로그인 리다이렉트 무시")
			return
		}
		Log.w(TAG, "AccessToken 없음. 로그인 화면으로 이동")
		val intent = Intent(this, LoginActivity::class.java)
		intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
		startActivity(intent)
		finish()
	}

	override fun clearErrors() {
		// 에러 클리어 로직 (필요시 구현)
	}

	// ===== HealthDataView 인터페이스 구현 =====

	override fun showHealthData(healthData: HealthData) {
		try {
			Log.i(TAG, "[HealthDataView] showHealthData: HR=${healthData.heart_rate}, RR=${healthData.respiratory_rate}")
			currentHealthData = healthData
			updateHeartrate(healthData.heart_rate)
			updateRespiratory(healthData.respiratory_rate)
			updateTemperature(
				healthData.body_temperature.toFloat(),
				healthData.ambient_temperature.toFloat()
			)
			// 허리각 정보도 가능 시 반영
			updateLumbarDataRaw(healthData.lumbar_angle.toFloat(), false)
		} catch (e: Exception) {
			Log.e(TAG, "showHealthData 처리 중 오류", e)
		}
	}

	override fun showNoHealthData(message: String) {
		Log.w(TAG, "[HealthDataView] showNoHealthData: $message")
	}

	override fun updateHealthDataDisplay(healthData: HealthData) {
		showHealthData(healthData)
	}

	override fun showSaveSuccess(message: String) {
		Log.i(TAG, "[HealthDataView] showSaveSuccess: $message")
		showToast(message)
	}

	override fun showLoadSuccess() {
		Log.i(TAG, "[HealthDataView] showLoadSuccess")
	}

	override fun showValidationErrors(errors: List<String>) {
		Log.w(TAG, "[HealthDataView] showValidationErrors: ${errors.joinToString()}")
		showToast(errors.firstOrNull() ?: "유효성 오류")
	}

	override fun navigateToLogin() {
		redirectToLogin()
	}

	override fun refreshData() {
		try { healthController.loadLatestHealthData() } catch (_: Exception) {}
	}

	override fun isDataVisible(): Boolean {
		return true
	}

	override fun getCurrentHealthData(): HealthData? {
		return currentHealthData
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
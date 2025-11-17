package com.hexarhumancare.hexarwork.view.AfterHome

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Looper
import android.os.Handler
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.hexarhumancare.hexarwork.BuildConfig
import com.hexarhumancare.hexarwork.utils.LumbarState
import com.hexarhumancare.hexarwork.R
import com.hexarhumancare.hexarwork.controller.AfterHome.AfterHomeController
import com.hexarhumancare.hexarwork.controller.Loading.LoadingController
import com.hexarhumancare.hexarwork.controller.UserScreen.HealthDataController
import com.hexarhumancare.hexarwork.controller.UserScreen.HealthDataControllerImpl
import com.hexarhumancare.hexarwork.controller.UserScreen.UserProfileController
import com.hexarhumancare.hexarwork.controller.UserScreen.UserProfileControllerImpl
import com.hexarhumancare.hexarwork.model.health.HealthData
import com.hexarhumancare.hexarwork.model.health.HealthModelImpl
import com.hexarhumancare.hexarwork.model.health.LumbarAngleData
import com.hexarhumancare.hexarwork.model.health.RPEPredictionResponse
import com.hexarhumancare.hexarwork.model.health.SensorData
import com.hexarhumancare.hexarwork.model.user.User
import com.hexarhumancare.hexarwork.model.user.UserModelImpl
import com.hexarhumancare.hexarwork.utils.CsvExporter
import com.hexarhumancare.hexarwork.utils.HealthThresholds
import com.hexarhumancare.hexarwork.utils.NetworkUtils
import com.hexarhumancare.hexarwork.utils.Severity
import com.hexarhumancare.hexarwork.utils.SharedPreferencesTokenManager
import com.hexarhumancare.hexarwork.utils.LocationHelper
import com.hexarhumancare.hexarwork.utils.WearableListenerService
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import com.hexarhumancare.hexarwork.view.UserScreen.HealthDataView
import com.hexarhumancare.hexarwork.view.UserScreen.UserProfileView
import okhttp3.internal.http2.Http2Reader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AfterHomeActivity : ComponentActivity(),
	UserProfileView,
	HealthDataView {
	companion object {
		private const val TAG = "AfterHomeActivity"
		private const val BLUETOOTH_PERMISSION_REQUEST = 100
		private const val FEATURE_RPE_PREDICT_ENABLED = true
	}

	// 기존 사용자 프로필 관련
	private lateinit var userProfileController: UserProfileController
	private lateinit var tvUserNickname: TextView
	private lateinit var tvUserId: TextView

	// 아두이노 관련
	private lateinit var arduinoController: AfterHomeController

	// 건강 데이터 컨트롤러 추가
	private lateinit var healthController: HealthDataController
	
	// 허리각도 서버 자동 전송 컨트롤러
	//private lateinit var healthDataCollector: com.hexarhumancare.hexarwork.controller.Health.HealthDataCollector

	//줍기 각도
	private var lastPickUpCount: Int = 0

	// 헬스 데이터 관련
	private var healthReceiver: BroadcastReceiver? = null

	//Loading controller 연결
	private var loadingController: LoadingController? = null

	// 마지막 수신 데이터 (변화량 계산용)
	private var lastHeartRate: Int? = null
	private var lastRespiratory: Int? = null
	private var lastBodyTemp: Double? = null
	private var lastAmbientTemp: Double? = null
	
	// RPE 예측용 첫 번째 값 저장
	private var firstHeartRate: Int? = null
	private var firstRespiratoryRate: Int? = null
	
	// RPE 예측 스로틀링 (1초 간격)
	private var lastRPEPredictionTime: Long = 0L
	private val RPE_PREDICTION_INTERVAL = 1000L // 1초
	private var lastLumbarAngle: Int? = null

	// RPE 예측 최신성 판단
	private val RPE_PREDICTION_FRESH_MS = 6000L
	private var lastRpePredictedAtMs: Long = 0L
	
	// 수동 모드 RPE Scale 관리
	private var firstRpeScale: Int? = null  // 첫 번째 선택한 RPE Scale
	private var currentRpeScale: Int? = null  // 현재 선택한 RPE Scale
	private var lastRpeDialogTime: Long = 0L  // 마지막 다이얼로그 표시 시간
	private val RPE_DIALOG_INTERVAL = 30000L  // 30초 간격
	
	// 자동 모드용 이전 RPE 값 (서버 예측 실패시 사용)
	private var lastSavedRpeScale: Int? = null


	private fun getEffectiveRpe(nowMs: Long, hr: Int, rr: Int): Int {
		return lastRPEPrediction?.predicted_rpe ?: 0
	}

	// UI 업데이트 주기 통일 (5초)
	private var smoothedHeartRate: Float? = null
	private var hrLastUiMs: Long = 0L
	private val hrUiIntervalMs: Long = 5000L
	private val hrAlphaUp: Float = 0.28f
	private val hrAlphaDown: Float = 0.12f

	// 다른 데이터들도 5초로 통일
	private var rrLastUiMs: Long = 0L
	private var tempLastUiMs: Long = 0L
	private var lumbarLastUiMs: Long = 0L
	private val uiUpdateIntervalMs: Long = 1000L


	//프로필 주기적 갱신 관련
	private var profileRefreshHandler: Handler? = null
	private var profileRefreshRunnable: Runnable? = null
	private val PROFILE_REFRESH_INTERVAL = 10 * 60 * 1000L // 10분

	// UI 컴포넌트들
	private lateinit var tvHeartrateNumber: TextView
	private lateinit var tvRespiratoryNumber: TextView
	private lateinit var tvTemperatureValue: TextView
	private lateinit var tvTemperatureAmbient: TextView
	private lateinit var tvLumbarAngle: TextView
	private lateinit var tvLumbarLabelKr: TextView
	private lateinit var cardLumbar: CardView
	private lateinit var containerLumbar: View
	private lateinit var tvActivityStrengthText: TextView
	private lateinit var containerTemperature: View
	private lateinit var containerHeartrate: View
	private lateinit var containerRespiratory: View
	private lateinit var rootContainer: ConstraintLayout
	private lateinit var tvHexarHumancare: TextView
	private lateinit var ivProfile : ImageView

	// 경고 배너 관련
	private var bannerView: View? = null
	private var btnBannerConfirm: TextView? = null
	private var isFallBannerVisible: Boolean = false

	// CSV 수집/저장
	private var isDataCollecting: Boolean = false
	private var isAutoCollecting: Boolean = false
	private var isRPESelecting: Boolean = false
	private var isAngleCollecting = false
	private val collectedSensorData = mutableListOf<SensorData>()
	private val collectedAngles = mutableListOf<String>()
	private val collectedAngleData = mutableListOf<LumbarAngleData>()
	private val autoCollectedSensorData = mutableListOf<SensorData>()
	private lateinit var csvExporter: CsvExporter



	// RPE Scale 선택을 위한 대기 중인 센서 데이터
	private var pendingSensorData: SensorData? = null
	// HealthDataView: 최근 건강 데이터 보관
	private var currentHealthData: com.hexarhumancare.hexarwork.model.health.HealthData? = null
	// RPE 예측 결과 저장
	private var lastRPEPrediction: RPEPredictionResponse? = null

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

        // Create notification channels for local push
        try {
            com.hexarhumancare.hexarwork.utils.NotificationHelper.createNotificationChannels(this)
        } catch (_: Exception) {}

		initializeViews()
		setupUserProfileController()
		setupArduinoController()
		setupHealthController()  // 새로 추가

		// 사용자 프로필 로드
		userProfileController.loadUserProfile()

		// 기기 이름 로드
		loadDeviceName()

		// 헬스 데이터 수신 시작
		registerHealthReceiver()

		// CSV Exporter
		csvExporter = CsvExporter(this)

		// Bluetooth 권한 요청
		requestBluetoothPermissions()

		// FCM에서 온 경우 최근 데이터 API 호출
		val fromFcm = intent.getBooleanExtra("FROM_FCM", false)
		if (fromFcm) {
			Log.d(TAG, "FCM 푸시 알림으로 인한 진입 - 최근 건강 데이터 로드")
			// 최근 건강 데이터 API 호출
			healthController.loadLatestHealthData()
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		// singleTop 모드에서 알림 클릭 시 호출됨 - 아무 동작도 하지 않음 (화면 이동 방지)
		Log.d(TAG, "onNewIntent 호출됨 - 알림 클릭으로 인한 호출이지만 아무 동작도 하지 않음")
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
	tvActivityStrengthText = findViewById(R.id.tv_activity_strength_text)

		// 루트 컨테이너 (동적 배너 추가용)
		rootContainer = findViewById(R.id.root_container)

		//뷰 초기화
		ivProfile = findViewById(R.id.iv_profile)
		tvHexarHumancare = findViewById(R.id.tv_hexar_humancare)

		//프로필 사진 클릭 - 허리각 데이터 수집 토글 (비활성화)
		/*
		ivProfile.setOnClickListener {
			if (isAngleCollecting) {
				stopAngleCollection()
			} else {
				startAngleCollection()
			}
		}
		*/

		// 하단 Hexar Humancare - 센서 & 모션센서 데이터 수집 토글 
		tvHexarHumancare.setOnClickListener {
			if (isDataCollecting) {
				stopDataCollection()
				stopAngleCollection()
				updateHexarHumancareButtonUI(false)
			} else {
				startDataCollection()
				startAngleCollection()
				updateHexarHumancareButtonUI(true)
			}
		}
	}

	private fun setupUserProfileController() {
		val tokenManager = SharedPreferencesTokenManager(this)
		val apiService = NetworkUtils.getHexarWorkApiService(this)
		val userModel = UserModelImpl(apiService)
		userProfileController = UserProfileControllerImpl(this, userModel, tokenManager)
	}

	private fun setupArduinoController() {
		arduinoController = AfterHomeController(this)

		// Arduino Controller 콜백 설정
        arduinoController.onHealthDataUpdated = { healthData ->
            runOnUiThread {
                // updateLumbarData(healthData.lumbarAngle, healthData.isFreeFallDetected) // disabled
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
				showToast(errorMessage)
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
			val apiService = NetworkUtils.getHexarWorkApiService(this)
			val healthModel = HealthModelImpl(apiService, tokenManager)

			healthController = HealthDataControllerImpl(this, healthModel, tokenManager)
			Log.d(TAG, "HealthDataController 초기화 완료")
		} catch (e: Exception) {
			Log.e(TAG, "HealthDataController 초기화 실패: ${e.message}", e)
		}
		
		// 허리각도 서버 자동 전송 컨트롤러 초기화 (비활성화)
		//healthDataCollector = com.hexarhumancare.hexarwork.controller.Health.HealthDataCollector(this)
		//Log.d(TAG, "HealthDataCollector 초기화 완료")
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
		// 아두이노(허리각) 전용 필터
		val arduinoFilter = IntentFilter(WearableListenerService.ACTION_ARDUINO_LUMBAR)
		Log.d(TAG, "WearableListenerService 필터 생성: ${WearableListenerService.ACTION_HEALTH_DATA}")

		// 워치에서 직접 보내는 브로드캐스트도 수신 (백업용)
		val directWearFilter = IntentFilter("com.hexarhumancare.hexarwork.ACTION_SENSOR_DATA")
		Log.d(TAG, "Direct Wear 필터 생성: com.hexarhumancare.hexarwork.ACTION_SENSOR_DATA")

		val wearReceiver = object : BroadcastReceiver() {
			override fun onReceive(context: android.content.Context?, intent: Intent?) {
				Log.d(TAG, "=== onReceive 호출됨 ===")

				if (intent == null) {
					Log.w(TAG, "Intent가 null입니다")
					return
				}

				Log.i(TAG, "수신된 브로드캐스트 액션: ${intent.action}")
				Log.d(TAG, "Intent extras: ${intent.extras?.keySet()?.joinToString(", ")}")

				// WearableListenerService를 통한 Wear 데이터
				if (intent.action == WearableListenerService.ACTION_HEALTH_DATA) {
					Log.i(TAG, "WearableListenerService 데이터 수신됨!")

					val hasHr = intent.hasExtra(WearableListenerService.EXTRA_HR)
					val hasRr = intent.hasExtra(WearableListenerService.EXTRA_RR)
					val hasObj = intent.hasExtra(WearableListenerService.EXTRA_OBJ_TEMP)
					val hasAmb = intent.hasExtra(WearableListenerService.EXTRA_AMB_TEMP)
					val hr = if (hasHr) intent.getIntExtra(WearableListenerService.EXTRA_HR, -1) else -1
					val rr = if (hasRr) intent.getIntExtra(WearableListenerService.EXTRA_RR, -1) else -1
					val obj = if (hasObj) intent.getFloatExtra(WearableListenerService.EXTRA_OBJ_TEMP, -1f) else -1f
					val amb = if (hasAmb) intent.getFloatExtra(WearableListenerService.EXTRA_AMB_TEMP, -1f) else -1f
					val freeFall = intent.getBooleanExtra("freeFallDetected", false)

					// 허리각은 이 액션에서 처리하지 않음
					Log.i(TAG, "파싱된 데이터: HR=$hr, RR=$rr, OT=$obj, AT=$amb, FF=$freeFall")
					if (hasHr || hasRr || hasObj || hasAmb) {
						updateWearHealthData(hr, rr, obj, amb, -1f, freeFall)
					} else {
						Log.v(TAG, "바이탈 없음 - ACTION_HEALTH_DATA 무시")
					}
				}
				// 워치에서 직접 보내는 데이터 (백업)
				else if (intent.action == "com.hexarhumancare.hexarwork.ACTION_SENSOR_DATA") {
					Log.i(TAG, "Direct Wear 데이터 수신됨!")

					val hr = intent.getIntExtra("heartRate", -1)
					val rr = intent.getIntExtra("respiratoryRate", -1)
					val obj = intent.getFloatExtra("objectTemperature", -1f)
					val amb = intent.getFloatExtra("ambientTemperature", -1f)

					Log.i(TAG, "파싱된 직접 데이터: HR=$hr, RR=$rr, OT=$obj, AT=$amb")
					updateWearHealthData(hr, rr, obj, amb, -1f, false)
				}
				// 아두이노 허리각 데이터 전용 액션
                else if (intent.action == WearableListenerService.ACTION_ARDUINO_LUMBAR) {
                    val lumbarAngle = intent.getFloatExtra(WearableListenerService.EXTRA_LUMBAR, 0f)
                    val freeFallDetected = intent.getBooleanExtra("freeFallDetected", false)
                    val originalData = intent.getStringExtra("originalData")
                    val isOriginalData = intent.getBooleanExtra("isOriginalData", false)
                    
                    Log.d(TAG, "아두이노 데이터 수신: angle=$lumbarAngle, fall=$freeFallDetected, original=$originalData, isOriginal=$isOriginalData")
                    
                    // 원본 데이터가 있으면 그대로 파싱 (모든 필드 포함)
                    if (!originalData.isNullOrBlank()) {
                        Log.d(TAG, "원본 아두이노 데이터 파싱: $originalData")
                        parseArduinoData(originalData)
                        
                        // UI 업데이트를 위해 파싱된 데이터에서 각도 추출
                        val parsedData = LumbarAngleData.parseFromString(originalData)
                        if (parsedData != null) {
                            updateLumbarDataRaw(parsedData.feAngle, parsedData.freeFallFlag == 1)
                        }
                    } else if (lumbarAngle != 0f) {
                        // 백업: 단일 각도 값만 있는 경우
                        Log.w(TAG, "원본 데이터 없음 - 단일 각도 값 사용: $lumbarAngle")
                        val dataString = "sampleTime:0 LumbarFEAng:$lumbarAngle LumbarLBAng:0 LumbarRotAng:0 freeFallFlag:${if (freeFallDetected) 1 else 0}"
                        parseArduinoData(dataString)
                        
                        // 기존 로직도 유지 (UI 업데이트용)
                        updateLumbarDataRaw(lumbarAngle, freeFallDetected)
                    }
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

			ContextCompat.registerReceiver(
				this,
				wearReceiver,
				arduinoFilter,
				ContextCompat.RECEIVER_EXPORTED
			)
			Log.i(TAG, "Arduino Lumbar 브로드캐스트 리시버 등록 완료")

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

		// 유효한 데이터만 UI 업데이트 (HR: 30~200 허용)
		if (heartRate in 30..200) {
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

		// currentHealthData 업데이트 
		val hasValidHr = heartRate in 30..220
		val hasValidRr = respiratoryRate in 8..40
		val hasValidTemp = objectTemp in 30f..47f
		val hasValidAmb = ambientTemp in -20f..60f
		if (hasValidHr && hasValidRr && hasValidTemp && hasValidAmb) {
			currentHealthData = com.hexarhumancare.hexarwork.model.health.HealthData(
				id = 0, // 임시 ID
				heart_rate = heartRate,
				respiratory_rate = respiratoryRate,
				body_temperature = objectTemp.toDouble(),
				ambient_temperature = ambientTemp.toDouble(),
				rpe = null,
				createdAt = System.currentTimeMillis().toString()
			)
		}

		// 서버 저장 기능: 유효 데이터가 있을 때만 저장 (자동 모드 활성화)
		val readyForSave = hasValidHr && hasValidRr && hasValidTemp && hasValidAmb
		if (readyForSave) {
			// 자동 모드 RPE 예측 기능 활성화
			if (FEATURE_RPE_PREDICT_ENABLED) {
				predictAndSaveHealthData(
					heartRate = if (hasValidHr) heartRate else -1,
					respiratoryRate = if (hasValidRr) respiratoryRate else -1,
					objectTemp = if (hasValidTemp) objectTemp else -1f,
					ambientTemp = if (hasValidAmb) ambientTemp else -1f,
					lumbarAngle = lumbarAngle
				)
			}
		} else {
			Log.v(TAG, "서버 저장 스킵: 불완전/유효하지 않은 바이탈 (HR=$heartRate, RR=$respiratoryRate, OT=$objectTemp, AT=$ambientTemp)")
		}

		// 수동 모드 RPE Scale 다이얼로그 표시 (비활성화)
		/*
		Log.d(TAG, "[RPE_DEBUG] 다이얼로그 조건 체크: isDataCollecting=$isDataCollecting, isRPESelecting=$isRPESelecting")
		if (isDataCollecting && !isRPESelecting) {
			Log.d(TAG, "[RPE_DEBUG] 다이얼로그 표시 조건 만족 - showManualRpeDialog 호출")
			showManualRpeDialog()
		} else {
			Log.d(TAG, "[RPE_DEBUG] 다이얼로그 표시 조건 불만족 - 스킵")
		}
		*/
	}

	// 새로 추가: 서버 저장 함수
	private fun saveToServer(
		heartRate: Int,
		respiratoryRate: Int,
		objectTemp: Float,
		ambientTemp: Float,
		rpe: Int? = null
	) {
		try {
			// 유효한 데이터가 하나라도 있는지 확인
			if (heartRate < 0 && respiratoryRate < 0 && objectTemp < 0f && ambientTemp < 0f) {
				Log.v(TAG, "서버 저장 스킵: 유효한 데이터 없음")
				return
			}

			// HealthDataRequest 모델에 맞는 타입으로 변환
			val validHeartRate = if (heartRate > 0) heartRate else 0  // Int
			val validRespiratory = if (respiratoryRate > 0) respiratoryRate else 0  // Int
			val validObjectTemp = if (objectTemp >= 0f) objectTemp.toDouble() else 0.0  // Double
			val validAmbientTemp = if (ambientTemp >= 0f) ambientTemp.toDouble() else 0.0  // Double
			//val validLumbarAngle = if (lumbarAngle >= 0f) lumbarAngle.toDouble() else 0.0  // Double

			Log.d(TAG, "서버 저장 시도: HR=$validHeartRate, RR=$validRespiratory, OT=$validObjectTemp")

			// HealthDataController를 통해 서버 저장
			if (::healthController.isInitialized) {
				// RPE 예측 수행
				healthController.saveWatchHealthData(
					heartRate = validHeartRate,
					respiratoryRate = validRespiratory,
					bodyTemperature = validObjectTemp,
					ambientTemperature = validAmbientTemp,
					rpe = rpe
				)
				Log.i(TAG, "워치 건강 데이터 서버 저장 완료 (RPE: $rpe)")
			} else {
				Log.w(TAG, "HealthController가 초기화되지 않음 - 서버 저장 스킵")
			}

		} catch (e: Exception) {
			Log.e(TAG, "서버 저장 중 오류: ${e.message}", e)
		}
	}
	// -------------------- 생체 신호 --------------------
	private fun startDataCollection() {
		isDataCollecting = true
		collectedSensorData.clear()
		
		// RPE Scale 변수 초기화
		firstRpeScale = null
		currentRpeScale = null
		lastRpeDialogTime = 0L
		lastSavedRpeScale = null  // 자동 모드용 이전 RPE 값도 초기화
		
		Toast.makeText(this, "생체 신호 센서 데이터 수집이 시작되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "센서 데이터 수집 시작 - RPE Scale 변수 초기화")
	}

	private fun stopDataCollection() {
		isDataCollecting = false
		Toast.makeText(this, "생체 신호 센서 데이터 수집이 중단되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "생체 신호 센서 데이터 수집 중단, CSV 저장 시도")
		if (collectedSensorData.isEmpty()) {
			Toast.makeText(this, "수집된 센서 데이터가 없습니다", Toast.LENGTH_SHORT).show()
		} else {
			saveCsv(collectedSensorData, "sensor_data.csv")
		}
	}

	// -------------------- 자동 모드 --------------------
	private fun startAutoCollection() {
		isAutoCollecting = true
		autoCollectedSensorData.clear()
		Toast.makeText(this, "자동 모드 수집을 시작했습니다 (RPE 자동)", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "자동 모드 수집 시작")
	}

	private fun stopAutoCollection() {
		isAutoCollecting = false
		Toast.makeText(this, "자동 모드 수집을 중단합니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "자동 모드 수집 중단, CSV 저장 시도")
		if (autoCollectedSensorData.isEmpty()) {
			Toast.makeText(this, "자동 모드로 수집된 데이터가 없습니다", Toast.LENGTH_SHORT).show()
		} else {
			saveAutoCollectedDataToCsv()
		}
	}
	
	// -------------------- 허리 각도 --------------------
	private fun startAngleCollection() {
		isAngleCollecting = true
		collectedAngleData.clear()
		Toast.makeText(this, "모션 센서 데이터 수집이 시작되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "각도 데이터 수집 시작")
	}

	private fun stopAngleCollection() {
		isAngleCollecting = false
		Toast.makeText(this, "허리 각도 데이터 수집이 중단되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "각도 데이터 수집 중단, CSV 저장 시도")
		if (collectedAngleData.isEmpty()) {
			Toast.makeText(this, "수집된 각도 데이터가 없습니다", Toast.LENGTH_SHORT).show()
		} else {
			saveAngleDataCsv(collectedAngleData)
		}
	}

// -------------------- UI 업데이트 --------------------
/**
 * Hexar Humancare 버튼의 UI 상태 업데이트
 * @param isCollecting 데이터 수집 중인지 여부
 */
private fun updateHexarHumancareButtonUI(isCollecting: Boolean) {
	if (isCollecting) {
		// 데이터 수집 시작 시 파란색으로 변경
		tvHexarHumancare.setTextColor(ContextCompat.getColor(this, R.color.hexar_blue))
		//Toast.makeText(this, "센서 & 모션 데이터 수집이 시작되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "Hexar Humancare 버튼 색상 변경: 파란색 (수집 중)")
	} else {
		// 데이터 수집 중단 시 기본 색상으로 변경
		tvHexarHumancare.setTextColor(ContextCompat.getColor(this, R.color.text_mid_gray))
		//Toast.makeText(this, "센서 & 모션 데이터 수집이 중단되었습니다", Toast.LENGTH_SHORT).show()
		Log.i(TAG, "Hexar Humancare 버튼 색상 변경: 기본 색상 (수집 중단)")
	}
}

// -------------------- CSV 저장 공통 --------------------
private fun saveCsv(data: List<SensorData>, fileName: String) {
	if (data.isEmpty()) {
		Toast.makeText(this, "수집된 데이터가 없습니다", Toast.LENGTH_SHORT).show()
		return
	}
	try {
		val filePath = csvExporter.exportToCsv(data)
		if (filePath != null) {
			Toast.makeText(this, "CSV 저장 완료\n$filePath", Toast.LENGTH_LONG).show()
		} else {
			Toast.makeText(this, "CSV 저장 실패", Toast.LENGTH_SHORT).show()
		}
	} catch (e: Exception) {
		Toast.makeText(this, "CSV 저장 중 오류: ${e.message}", Toast.LENGTH_SHORT).show()
	}
}

private fun saveAngleDataCsv(data: List<LumbarAngleData>) {
	if (data.isEmpty()) {
		Toast.makeText(this, "수집된 각도 데이터가 없습니다", Toast.LENGTH_SHORT).show()
		return
	}
	try {
		// 허리각도 데이터 전용 CSV 저장 메서드 사용 (고정 파일명 규칙 적용)
		val filePath = csvExporter.exportLumbarAngleDataToCsv(data)
		Log.d(TAG, filePath.toString());
		if (filePath != null) {
			//Toast.makeText(this, "허리각도 데이터 CSV 저장 완료\n$filePath", Toast.LENGTH_LONG).show()
		} else {
			//Toast.makeText(this, "허리각도 데이터 CSV 저장 실패", Toast.LENGTH_SHORT).show()
		}
	} catch (e: Exception) {
		//Toast.makeText(this, "허리각도 데이터 CSV 저장 중 오류: ${e.message}", Toast.LENGTH_SHORT).show()
	}
}

/**
 * 자동 모드에서 수집된 센서 데이터를 CSV로 저장
 */
private fun saveAutoCollectedDataToCsv() {
	if (autoCollectedSensorData.isEmpty()) {
		Toast.makeText(this, "자동 모드에서 수집된 센서 데이터가 없습니다", Toast.LENGTH_SHORT).show()
		return
	}
	try {
		val filePath = csvExporter.exportToCsv(autoCollectedSensorData)
		if (filePath != null) {
			Toast.makeText(this, "자동 모드 센서 데이터 CSV 저장 완료\n$filePath", Toast.LENGTH_LONG).show()
			Log.i(TAG, "자동 모드 센서 데이터 CSV 저장 완료: ${autoCollectedSensorData.size}개 데이터")
		} else {
			Toast.makeText(this, "자동 모드 센서 데이터 CSV 저장 실패", Toast.LENGTH_SHORT).show()
		}
	} catch (e: Exception) {
		Toast.makeText(this, "자동 모드 센서 데이터 CSV 저장 중 오류: ${e.message}", Toast.LENGTH_SHORT).show()
	}
}

	/**
	 * 수동 모드 RPE Scale 다이얼로그 표시 (30초 간격)
	 */
	private fun showManualRpeDialog() {
		val currentTime = System.currentTimeMillis()
		
		// 첫 번째 다이얼로그이거나 30초가 지났을 때만 표시
		val shouldShowDialog = firstRpeScale == null || 
			(currentTime - lastRpeDialogTime) >= RPE_DIALOG_INTERVAL
		
		if (!shouldShowDialog) {
			Log.v(TAG, "RPE 다이얼로그 스킵: 아직 ${(RPE_DIALOG_INTERVAL - (currentTime - lastRpeDialogTime)) / 1000}초 남음")
			return
		}
		
		isRPESelecting = true
		lastRpeDialogTime = currentTime
		
		val isFirstTime = firstRpeScale == null
		val dialogTitle = if (isFirstTime) "첫 번째 RPE Scale 선택" else "현재 RPE Scale 선택"
		val dialogMessage = if (isFirstTime) 
			"현재 운동 강도를 0-10점으로 평가해주세요 (첫 번째 선택)" 
		else 
			"현재 운동 강도를 0-10점으로 평가해주세요 (30초 후 재선택)"
		
		showRpeScaleDialog(dialogTitle, dialogMessage, isFirstTime)
	}

	/**
	 * RPE Scale 선택 다이얼로그 표시 (기존 메서드 수정)
	 */
	private fun showRpeScaleDialog(title: String, message: String, isFirstTime: Boolean) {
		val rpeDescriptions = arrayOf(
			"전혀 힘들지 않음",
			"매우 가벼움",
			"가벼움",
			"약간 가벼움",
			"약간 힘듦",
			"힘듦",
			"약간 힘듦",
			"힘듦",
			"매우 힘듦",
			"극도로 힘듦",
			"최대 힘듦"
		)

		val builder = AlertDialog.Builder(this)
		builder.setTitle("RPE Scale 선택")
		builder.setMessage("현재 운동 강도를 0-10점으로 평가해주세요")

		// 커스텀 레이아웃 생성
		val layout = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(50, 20, 50, 20)
		}

		// 다이얼로그 생성
		val dialog = builder.create()

		// 0-10점 버튼들을 생성
		for (i in 0..10) {
			val button = Button(this).apply {
				text = "$i - ${rpeDescriptions[i]}"
				textSize = 14f
				setPadding(20, 15, 20, 15)
				layoutParams = LinearLayout.LayoutParams(
					LinearLayout.LayoutParams.MATCH_PARENT,
					LinearLayout.LayoutParams.WRAP_CONTENT
				).apply {
					topMargin = 8
				}
				setOnClickListener {
					// RPE Scale 값 저장
					Log.d(TAG, "[RPE_DEBUG] 버튼 클릭: i=$i, isFirstTime=$isFirstTime")
					if (isFirstTime) {
						firstRpeScale = i
						Log.i(TAG, "첫 번째 RPE Scale 선택: $i")
					} else {
						currentRpeScale = i
						Log.i(TAG, "현재 RPE Scale 선택: $i")
					}
					
					isRPESelecting = false
					Toast.makeText(this@AfterHomeActivity, "RPE Scale $i 선택됨", Toast.LENGTH_SHORT).show()
					
					// 센서 데이터 수집 (first + current 합산)
					collectSensorDataWithRpe()
					
					dialog.dismiss()
				}
			}
			layout.addView(button)
		}

		dialog.setView(layout)
		dialog.setCancelable(false) // 사용자가 반드시 선택하도록 함
		dialog.show()
	}

	/**
	 * RPE Scale을 포함한 센서 데이터 수집 (개별 RPE 값 저장)
	 */
	private fun collectSensorDataWithRpe() {
		try {
			// 현재 센서 데이터 가져오기
			val currentData = getCurrentHealthData()
			if (currentData == null) {
				Log.w(TAG, "현재 센서 데이터가 없어서 RPE 수집 스킵")
				return
			}
			
			Log.d(TAG, "[RPE_DEBUG] collectSensorDataWithRpe 호출: firstRpeScale=$firstRpeScale, currentRpeScale=$currentRpeScale")
			
			// 현재 선택된 RPE 값 결정
			val rpeValue = if (firstRpeScale != null && currentRpeScale == null) {
				// 첫 번째 선택만 있는 경우
				firstRpeScale!!
			} else if (currentRpeScale != null) {
				// 두 번째 이후 선택이 있는 경우
				currentRpeScale!!
			} else {
				// 선택된 값이 없는 경우 (예외 상황)
				0
			}
			
			Log.d(TAG, "[RPE_DEBUG] 최종 RPE 값: $rpeValue")
			
			// 센서 데이터 생성
			val sensorData = SensorData(
				timestamp = System.currentTimeMillis(),
				heartRate = currentData.heart_rate,
				temperature = currentData.body_temperature.toFloat(),
				ambientTemperature = currentData.ambient_temperature.toFloat(),
				respiratory = currentData.respiratory_rate.toFloat(),
				ppgAvg = null,
				rpeScale = rpeValue  // 개별 RPE 값
			)
			
			// 수집된 센서 데이터 리스트에 추가
			collectedSensorData.add(sensorData)
			
			Log.i(TAG, "수동 모드 센서 데이터 수집 완료: HR=${currentData.heart_rate}, RR=${currentData.respiratory_rate}, RPE=$rpeValue")
			
		} catch (e: Exception) {
			Log.e(TAG, "RPE 포함 센서 데이터 수집 중 오류: ${e.message}", e)
		}
	}

	/**
	 * RPE 예측 후 건강 데이터 저장 (자동 모드 - 비활성화)
	 */
	private fun predictAndSaveHealthData(
		heartRate: Int,
		respiratoryRate: Int,
		objectTemp: Float,
		ambientTemp: Float,
		lumbarAngle: Float
	) {
		try {
			if (::healthController.isInitialized) {
				
				// RPE 예측 스로틀링 (1초 간격)
				val currentTime = System.currentTimeMillis()
				if (currentTime - lastRPEPredictionTime < RPE_PREDICTION_INTERVAL) {
					Log.v(TAG, "RPE 예측 스로틀링: ${(RPE_PREDICTION_INTERVAL - (currentTime - lastRPEPredictionTime)) / 1000}초 후 재시도")
					return
				}
				lastRPEPredictionTime = currentTime
				
				// 첫 번째 값 저장 (기준값 설정)
				if (firstHeartRate == null) {
					firstHeartRate = heartRate
					Log.d(TAG, "첫 번째 HR 저장: $firstHeartRate")
				}
				if (firstRespiratoryRate == null) {
					firstRespiratoryRate = respiratoryRate
					Log.d(TAG, "첫 번째 RR 저장: $firstRespiratoryRate")
				}
				
				// 차이값 계산 (현재값 - 첫번째값)
				val hrDiff = heartRate - (firstHeartRate ?: heartRate)
				val rrDiff = respiratoryRate - (firstRespiratoryRate ?: respiratoryRate)
				
				Log.d(TAG, "RPE 예측 차이값 계산: HR=$heartRate (첫번째: $firstHeartRate, 차이: $hrDiff), RR=$respiratoryRate (첫번째: $firstRespiratoryRate, 차이: $rrDiff)")
				
				// 요청 데이터 검증 로그
				Log.d(TAG, "[RPE_REQUEST] 요청 데이터 검증: HR=$heartRate, RR=$respiratoryRate, HR_diff=$hrDiff, RR_diff=$rrDiff")
				if (heartRate <= 0 || respiratoryRate <= 0) {
					Log.w(TAG, "[RPE_REQUEST] 경고: HR 또는 RR이 0 이하입니다!")
				}

				// 1단계: RPE 예측 수행 (hr, rr, hr_diff, rr_diff)
				healthController.predictRPE(
					heartRate = heartRate,
					respiratoryRate = respiratoryRate,
					heartRateDiff = hrDiff,
					respiratoryRateDiff = rrDiff
				)
				Log.i(TAG, "RPE 예측 요청 전송: HR=$heartRate, RR=$respiratoryRate, Temp=$objectTemp")

				// 2단계: 예측된 RPE로 건강 데이터 저장 (showRPEPrediction에서 자동 실행됨)
			} else {
				Log.w(TAG, "HealthController가 초기화되지 않음 - RPE 예측 스킵")
			}
		} catch (e: Exception) {
			Log.e(TAG, "RPE 예측 중 오류: ${e.message}", e)
		}
	}


	/**
	 * 심박수 업데이트
	 */
	private fun updateHeartrate(value: Int) {
		if (value < 0) return

		// EMA 스무딩 (상승/하강 비대칭)
		val prev = smoothedHeartRate ?: value.toFloat()
		val alpha = if (value.toFloat() > prev) hrAlphaUp else hrAlphaDown
		val smoothed = prev + alpha * (value - prev)
		smoothedHeartRate = smoothed

		// UI 스로틀: 최소 표시 간격 유지
		val now = System.currentTimeMillis()
		val disp = smoothed.roundToInt().coerceIn(0, 240)

		if (now - hrLastUiMs < hrUiIntervalMs) {
			return
		}
		hrLastUiMs = now

		tvHeartrateNumber.text = disp.toString()
		val severity = HealthThresholds.classifyHeartRate(disp)
		Log.d(TAG, "HR severity: $severity")

		try {
			com.hexarhumancare.hexarwork.utils.NotificationHelper.showHeartRateNotification(this, disp)
		} catch (_: Exception) {}

		if (severity == Severity.WARNING) {
			when {
				value >= 180 -> showMetricBanner(R.string.banner_hr_high_title, R.string.banner_hr_high_sub)
				value <= 40 -> showMetricBanner(R.string.banner_hr_low_title, R.string.banner_hr_low_sub)
			}
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))

			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
		} else if (severity == Severity.CAUTION) {
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))
			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))
		} else {
			tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, android.R.color.white))
			findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, android.R.color.white))
		}

		// HR 배너/색상 알림 비활성화: 기본 색 유지
		//tvHeartrateNumber.setTextColor(ContextCompat.getColor(this, android.R.color.white))
		//findViewById<TextView>(R.id.tv_heartrate_unit).setTextColor(ContextCompat.getColor(this, android.R.color.white))

		updateDelta(
			old = lastHeartRate?.toDouble(),
			new = disp.toDouble(),
			arrowId = R.id.tv_heartrate_trend_arrow,
			valueId = R.id.tv_heartrate_trend_value
		)
		lastHeartRate = disp
	}

	/**
	 * 호흡수 업데이트
	 */
	private fun updateRespiratory(value: Int) {
		if (value < 0) return

		// UI 업데이트 스로틀링 (5초)
		val now = System.currentTimeMillis()
		if (now - rrLastUiMs < uiUpdateIntervalMs) {
			return
		}
		rrLastUiMs = now
		tvRespiratoryNumber.text = value.toString()
		val severity = HealthThresholds.classifyRespiratoryRate(value)
		Log.d(TAG, "RR severity: $severity")

        // Fire local push based on respiratory severity
        try {
            com.hexarhumancare.hexarwork.utils.NotificationHelper.showRespiratoryRateNotification(this, value)
        } catch (_: Exception) {}

		if (severity == Severity.WARNING) {
			when {
				value >= 30 -> showMetricBanner(R.string.banner_rr_high_title, R.string.banner_rr_high_sub)
				value <= 8 -> showMetricBanner(R.string.banner_rr_low_title, R.string.banner_rr_low_sub)
			}
			tvRespiratoryNumber.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_respiratory_unit).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
			findViewById<TextView>(R.id.tv_respiratory_count_label).setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
		} else if (severity == Severity.CAUTION) {
			tvRespiratoryNumber.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))
			findViewById<TextView>(R.id.tv_respiratory_unit).setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))
			findViewById<TextView>(R.id.tv_respiratory_count_label).setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))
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
		// UI 업데이트 스로틀링 (5초)
		val now = System.currentTimeMillis()
		if (now - tempLastUiMs < uiUpdateIntervalMs) {
			return
		}
		tempLastUiMs = now

		if (obj >= 0f) {
			tvTemperatureValue.text = String.format("%.1f°C", obj)
            val severity = HealthThresholds.classifyTemperatureRelaxed(obj.toDouble())
			Log.d(TAG, "Temp severity: $severity")

            // Fire local push based on temperature severity
            try {
                com.hexarhumancare.hexarwork.utils.NotificationHelper.showTemperatureNotification(this, obj.toDouble())
            } catch (_: Exception) {}


			val warnByAmbient = if (amb >= 0f) (amb >= 60f) else false
			containerTemperature.foreground = null
            when {
                severity == Severity.WARNING || warnByAmbient -> {
					containerTemperature.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
					containerTemperature.background = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
					tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
					tvTemperatureAmbient.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
                    try {

                        findViewById<TextView>(R.id.tv_temperature_label_kr)
                            .setCompoundDrawables(null, null, null, null)
                        val dot = ContextCompat.getDrawable(this, R.drawable.red_dot_small)
                        val sizePx = (6 * resources.displayMetrics.density).toInt()
                        dot?.setBounds(0, 0, sizePx, sizePx)
                        findViewById<TextView>(R.id.tv_temperature_ambient).apply {
                            setCompoundDrawables(null, null, dot, null)
                            compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.text_margin_top_medium)
                        }
                    } catch (_: Exception) {}
				}
				severity == Severity.CAUTION -> {
					containerTemperature.background = ContextCompat.getDrawable(this, R.drawable.cardiac_caution_orange_border)
					tvTemperatureValue.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))
					tvTemperatureAmbient.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_light))

                    try {
                        findViewById<TextView>(R.id.tv_temperature_ambient).setCompoundDrawables(null, null, null, null)
                        findViewById<TextView>(R.id.tv_temperature_label_kr).setCompoundDrawables(null, null, null, null)
                    } catch (_: Exception) {}
				}
				else -> {
					containerTemperature.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
					tvTemperatureValue.setTextColor(ContextCompat.getColor(this, R.color.text_black))
                    tvTemperatureAmbient.setTextColor(ContextCompat.getColor(this, R.color.text_mid_gray))

                    try {
                        findViewById<TextView>(R.id.tv_temperature_ambient).setCompoundDrawables(null, null, null, null)
                        findViewById<TextView>(R.id.tv_temperature_label_kr).setCompoundDrawables(null, null, null, null)
                    } catch (_: Exception) {}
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

private fun updateLumbarDataRaw(angle: Float, freeFallDetected: Boolean) {
    // 허리각 데이터 수집 중이면 데이터 추가
    if (isAngleCollecting && angle >= 0f) {
        val lumbarData = LumbarAngleData(
            timestamp = System.currentTimeMillis(),
            feAngle = angle,
            lbAngle = 0f, // 현재는 단일 각도만 받고 있음
            freeFallFlag = if (freeFallDetected) 1 else 0
        )


        //collectedAngleData.add(lumbarData)
        Log.d(TAG, "허리각 데이터 수집: FE=$angle, Fall=$freeFallDetected (총 ${collectedAngleData.size}개)")
    }
}

/**
 * 아두이노에서 전송된 구조화된 데이터 파싱
 * @param dataString 파싱할 데이터 문자열 (예: "|elapsed:123|feAngle:86.68|lbAngle:-75.90|rotAngle:231.28|fall:0")
 */
private fun parseArduinoData(dataString: String) {
    try {
        Log.d(TAG, "아두이노 데이터 파싱: $dataString")
        
        val lumbarData = LumbarAngleData.parseFromString(dataString)
        if (lumbarData != null) {
            Log.d(TAG, "파싱된 허리각 데이터: FE=${lumbarData.feAngle}, LB=${lumbarData.lbAngle}, Fall=${lumbarData.freeFallFlag}")
            
            // 허리각 데이터 수집 중이면 데이터 추가
            if (isAngleCollecting) {
                collectedAngleData.add(lumbarData)
                Log.d(TAG, "허리각 데이터 수집 완료 (총 ${collectedAngleData.size}개)")
            }
            
            // 낙상 감지 시 배너 표시 + 로컬 알림
            if (lumbarData.freeFallFlag == 1) {
                showFallBanner(
                    titleRes = R.string.fall_banner_title,
                    subRes = R.string.fall_banner_subtitle
                )
                try {
                    com.hexarhumancare.hexarwork.utils.NotificationHelper.showFreeFallNotification(this)
                } catch (_: Exception) {}
            }
        } else {
            Log.w(TAG, "아두이노 데이터 파싱 실패: $dataString")
        }
    } catch (e: Exception) {
        Log.e(TAG, "아두이노 데이터 파싱 중 오류: ${e.message}", e)
    }
}

	private fun showMetricBanner(titleRes: Int, subRes: Int) {
		showFallBanner(titleRes, subRes)
	}

	// 활동 강도 텍스트 표시: 1-3 RPE Scale
    private fun setActivityStrengthText(rpe: Int?) {
        Log.d(TAG, "UI 업데이트: RPE=$rpe")
        val label = when (rpe) {
            1 -> "가벼움"
            2 -> "보통"
            3 -> "강함"
            else -> "-"
        }
        try {
            val tvValue = findViewById<TextView>(R.id.tv_lumbar_value)
            tvValue.text = (rpe ?: -1).let { if (it in 1..3) it.toString() else "-" }
            tvActivityStrengthText.text = "/$label"

            when (rpe) {
                3 -> {
                    containerLumbar.setBackgroundColor(ContextCompat.getColor(this, R.color.warn_bg_light))
                    containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.cardiac_warning_border)
                    tvValue.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
                    tvActivityStrengthText.setTextColor(ContextCompat.getColor(this, R.color.warn_red_text))
                }
                2 -> {
                    containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
                    tvValue.setTextColor(ContextCompat.getColor(this, R.color.text_black))
                    tvActivityStrengthText.setTextColor(ContextCompat.getColor(this, R.color.text_mid_gray))
                }
                1 -> {
                    containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
                    tvValue.setTextColor(ContextCompat.getColor(this, R.color.text_black))
                    tvActivityStrengthText.setTextColor(ContextCompat.getColor(this, R.color.text_mid_gray))
                }
                else -> {
                    containerLumbar.background = ContextCompat.getDrawable(this, R.drawable.card_white_border_light_gray)
                    tvValue.setTextColor(ContextCompat.getColor(this, R.color.text_black))
                    tvActivityStrengthText.setTextColor(ContextCompat.getColor(this, R.color.text_mid_gray))
                }
            }
            Log.d(TAG, "UI 업데이트 완료: 숫자=${tvValue.text}, 텍스트=${tvActivityStrengthText.text}")
        } catch (_: Exception) {}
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
		view.layoutParams = ViewGroup.LayoutParams(
			ViewGroup.LayoutParams.MATCH_PARENT,
			ViewGroup.LayoutParams.WRAP_CONTENT
		)

		view.elevation = 16f
		bannerView = view
		btnBannerConfirm = view.findViewById(R.id.btn_banner_confirm)


		btnBannerConfirm?.setOnClickListener {

			loadingController?.cleanup()

			lifecycleScope.launch (Dispatchers.IO) {
				logFallConfirmation()
			}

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
		if(isFinishing || isDestroyed) return


		val banner = bannerView ?: return
		val parent = banner.parent as? ViewGroup

		banner.animate()
			.alpha(0f)
			.setDuration(150)
			.withEndAction {
			try {
				if (!isFinishing && !isDestroyed && parent != null) {
					parent.removeView(banner)
					parent.requestLayout()
					parent.invalidate()
					rootContainer.requestLayout()
					rootContainer.invalidate()
				}
			} catch (e: Exception) {
				Log.e(TAG, "배너 제거 중 오류", e)
			} finally {
				bannerView = null
				isFallBannerVisible = false
				Log.d(TAG, "경고 배너 숨김 완료")
			}
		}.start()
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




	override fun showError(message: String) {
		tvUserNickname.text = "사용자 정보 로딩 실패"
		tvUserId.text = "오류 발생"


		if(message.contains("사용자가 존재하지 않습니다")){
			AlertDialog.Builder(this)
				.setTitle("안내")
				.setMessage(message)
				.setPositiveButton("확인") { dialog, _ ->
					dialog.dismiss()

					//로그인 화면으로 이동
					val intent = Intent(this, LoginActivity::class.java)
					intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
					startActivity(intent)
					finish()
				}
				.setCancelable(false)
				.show()
		}else if (message.contains("서버 오류") || message.contains("서버와 통신 중 에러가 발생했습니다")){
			AlertDialog.Builder(this)
				.setTitle("안내")
				.setMessage("서버와 통신 중 에러가 발생하였습니다")
				.setPositiveButton("확인") { dialog, _ ->
					dialog.dismiss()
				}
				.setCancelable(false)
				.show()
		} else {
			//기타 오류
			Toast.makeText(this, "사용자 정보 로딩 실패", Toast.LENGTH_SHORT).show()
		}
		Log.w(TAG, "에러: $message")
	}

	/**
	 * 일반 토스트 표시
	 */
	private fun showToast(message: String) {
		Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
	}

	/**
	 * GPS 위치 추적 시작
	 */
	private fun startLocationTracking() {
		Log.i(TAG, "GPS 위치 추적 시작")
		
		// 권한 확인
		if (!LocationHelper.hasLocationPermission(this)) {
			Log.w(TAG, "위치 권한 없음 - 권한 요청")
			LocationHelper.requestPermissions(this)
			return
		}
		
		// 지속적인 위치 업데이트 시작 (30초 간격)
		val tokenManager = SharedPreferencesTokenManager(this)
		val accessToken = tokenManager.getAccessToken()
		
		if (accessToken != null) {
			val apiService = NetworkUtils.getHexarWorkApiService(this)
			LocationHelper.startLocationUpdatesWithServerSave(
				activity = this,
				apiService = apiService,
				accessToken = accessToken,
				intervalMs = 5000L, // 5초 간격
				minIntervalMs = 5000L, // 최소 5초 간격
				getCount = { LumbarState.pickUpCount },
				onUpdate = { lat, lng ->
					Log.i(TAG, "위치 업데이트: $lat, $lng")
				},
				onServerSaveSuccess = { lat, lng ->
					Log.d(TAG, "위치 서버 저장 완료: $lat, $lng")
				},
				onServerSaveError = { error ->
					Log.e(TAG, "위치 서버 저장 실패: $error")
				}
			)
		} else {
			Log.w(TAG, "AccessToken 없음 - 위치 추적만 실행")
			LocationHelper.startLocationUpdates(
				activity = this,
				intervalMs = 5000L,
				minIntervalMs = 5000L,
				onUpdate = { lat, lng ->
					Log.i(TAG, "위치 업데이트: $lat, $lng")
				}
			)
		}
		
		Log.i(TAG, "GPS 위치 추적 활성화 완료")
	}
	
	/**
	 * GPS 위치 추적 중지
	 */
	private fun stopLocationTracking() {
		Log.i(TAG, "GPS 위치 추적 중지")
		LocationHelper.stopLocationUpdates(this)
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
			try {
				Wearable.getMessageClient(this).addListener(wearableMessageListener)
			} catch (_: Exception) {
			}

			//주기적 프로필 갱신 시작
			startPeriodicProfileRefresh()

			// GPS 위치 추적 시작
			startLocationTracking()
		} catch (e: Exception){
		Log.e(TAG,"onResum 중 오류", e)
		}
	}
	override fun onPause() {
		super.onPause()
		try {
			// BLE 연결은 유지하여 백그라운드에서도 각도 수신 지속
			if (::arduinoController.isInitialized) {
				Log.d(TAG, "Activity Pause - 센서 추적 유지(연결 유지)")
			}
			// DL 리스너 해제
			try { Wearable.getMessageClient(this).removeListener(wearableMessageListener) } catch (_: Exception) {}

			stopPeriodicProfileRefresh()

			// GPS 위치 추적 중지
			stopLocationTracking()

			}catch (e: Exception){
				Log.e(TAG,"onPause 중 오류",e)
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
		userProfileController.loadUserProfile()
	}
	
	// RPE 예측용 로딩 (사용자 정보 로딩과 분리)
	override fun showRPELoading() {
		Log.d(TAG, "RPE 예측 로딩 시작")
		// RPE 예측 로딩 시에는 사용자 정보를 건드리지 않음
	}
	
	override fun hideRPELoading() {
		Log.d(TAG, "RPE 예측 로딩 완료")
		// RPE 예측 완료 시에도 사용자 정보를 건드리지 않음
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
			//updateLumbarDataRaw(healthData.lumbar_angle.toFloat(),false)
			// 서버 조회된 RPE가 있으면 활동 강도 카드 즉시 반영
			healthData.rpe?.let { setActivityStrengthText(it) }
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

		override fun showRPEPrediction(predictionResponse: RPEPredictionResponse) {
		try {
			val predictedRPE = predictionResponse.predicted_rpe
			val confidence = predictionResponse.confidence
			
			Log.d(TAG, "[RPE_DEBUG] 서버 응답: predicted_rpe=$predictedRPE, confidence=$confidence")

			// 서버 스케일(0-10)을 UI 스케일(1-3)로 변환
			// 0-2 → 1 (안정), 3-4 → 2 (보통), 5-10 → 3 (강함)
			val finalRpe = when {
				predictedRPE in 0..2 -> 1  // 안정
				predictedRPE in 3..4 -> 2  // 보통
				predictedRPE in 5..10 -> 3 // 강함
				else -> 1  // 기본값 (안정)
			}

			// UI에 RPE 결과 표시
			setActivityStrengthText(finalRpe)

			// 예측된 RPE로 건강 데이터 저장
			saveHealthDataWithRPE(finalRpe)

			// RPE 예측 결과 저장
			lastRPEPrediction = predictionResponse
			lastRpePredictedAtMs = System.currentTimeMillis()
 
 		} catch (e: Exception) {
 			Log.e(TAG, "RPE 예측 결과 표시 중 오류: ${e.message}", e)
 		}
 	}

	/**
	 * 예측된 RPE로 건강 데이터 저장
	 */
	private fun saveHealthDataWithRPE(predictedRPE: Int) {
		try {
			if (predictedRPE !in 1..3) {
				Log.w(TAG, "[RPE_FLOW] 예측된 RPE 범위 밖: $predictedRPE - 저장 스킵")
				return
			}

			val currentData = getCurrentHealthData()
			if (currentData != null) {
				// 현재 센서 데이터로 건강 데이터 저장 (예측된 RPE 포함)
				Log.d(TAG, "[RPE_FLOW] 예측된 RPE($predictedRPE)로 저장 진행: HR=${currentData.heart_rate}, RR=${currentData.respiratory_rate}")
				saveToServer(
					heartRate = currentData.heart_rate,
					respiratoryRate = currentData.respiratory_rate,
					objectTemp = currentData.body_temperature.toFloat(),
					ambientTemp = currentData.ambient_temperature.toFloat(),

					rpe = predictedRPE
				)
				Log.i(TAG, "[RPE_FLOW] 예측된 RPE $predictedRPE 건강 데이터 저장 완료")
			} else {
				Log.w(TAG, "[RPE_FLOW] 현재 건강 데이터가 없어서 RPE 저장 스킵")
			}
		} catch (e: Exception) {
			Log.e(TAG, "[RPE_FLOW] RPE 포함 건강 데이터 저장 중 오류: ${e.message}", e)
		}
	}

	private fun startPeriodicProfileRefresh(){
		profileRefreshHandler = Handler(Looper.getMainLooper())
		profileRefreshRunnable = object : Runnable {
			override fun run(){
				Log.d(TAG, "주기적 프로필 갱신 실행")
				userProfileController.refreshUserProfile()
				profileRefreshRunnable?.let { profileRefreshHandler?.postDelayed(it, PROFILE_REFRESH_INTERVAL) }
			}
		}
		profileRefreshRunnable?.let { profileRefreshHandler?.post(it) }
		Log.d(TAG,"주기적 프로필 갱신 시작 (${PROFILE_REFRESH_INTERVAL/1000}초 간격)")
	}

	private fun stopPeriodicProfileRefresh(){
		profileRefreshRunnable?.let { profileRefreshHandler?.removeCallbacks(it) }
		profileRefreshHandler = null
		profileRefreshRunnable = null
		Log.d(TAG,"주기적 프로필 갱신 중지")
	}

	/**
	 * 등록된 기기 이름을 DB에서 가져와서 표시
	 */
	private fun loadDeviceName() {
		CoroutineScope(Dispatchers.IO).launch {
			try {
				val tokenManager = SharedPreferencesTokenManager(this@AfterHomeActivity)
				val accessToken = tokenManager.getAccessToken()
				if (accessToken.isNullOrEmpty()) {
					Log.w(TAG, "AccessToken 없음 - 기기 이름 조회 생략")
					return@launch
				}
				val api = NetworkUtils.getHexarWorkApiService(this@AfterHomeActivity)
				Log.d(TAG, "등록된 기기 조회 시작")
				val registResp = api.getRegisteredDevice("Bearer $accessToken")
				if (!registResp.isSuccessful) {
					Log.w(TAG, "등록된 기기 조회 실패: http=${registResp.code()}")
					return@launch
				}
				val registDevice = registResp.body()?.body?.registDevice
				val deviceId = registDevice?.deviceId
				if (deviceId == null) {
					Log.w(TAG, "등록된 기기 없음")
					return@launch
				}
				Log.d(TAG, "기기 상세 조회 시작: deviceId=$deviceId")
				val deviceResp = api.getDeviceById(
					authorization = "Bearer $accessToken",
					deviceId = deviceId
				)
				if (deviceResp.isSuccessful) {
					val responseBody = deviceResp.body()
					if (responseBody != null && responseBody.code == 200) {
						val device = responseBody.body?.device
						val deviceName = device?.name
						Log.d(TAG, "기기 정보 - id=${device?.id}, name=$deviceName, uuid=${device?.uuid}")
						if (!deviceName.isNullOrBlank()) {
							withContext(Dispatchers.Main) {
								Log.d(TAG, "서버에서 가져온 기기 이름 표시: $deviceName")
								findViewById<TextView>(R.id.device_id).text = deviceName
							}
						} else {
							Log.w(TAG, "서버 응답은 성공했지만 기기 이름이 null이거나 비어있음")
						}
					} else {
						Log.w(TAG, "서버 응답 코드 오류: code=${responseBody?.code}, message=${responseBody?.message}")
					}
				} else {
					Log.w(TAG, "기기 상세 조회 실패: http=${deviceResp.code()}")
					val errorBody = deviceResp.errorBody()?.string()
					Log.w(TAG, "에러 응답 본문: $errorBody")
				}
			} catch (e: Exception) {
				Log.e(TAG, "기기 이름 조회 중 오류: ${e.message}", e)
			}
		}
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

		//주기적 프로필 갱신 처리
		stopPeriodicProfileRefresh()

		Log.d(TAG, "Activity 리소스 정리 완료")
	}

	// ===== Helper methods =====
	private fun updateArduinoConnectionStatus(isConnected: Boolean) {
		val statusText = if (isConnected) "연결됨" else "연결 안됨"
		Log.d(TAG, "아두이노 연결 상태: $statusText")

		if(isConnected){
			val deviceIDTV = findViewById<TextView>(R.id.device_id)
			deviceIDTV.setTextColor(getColor(R.color.hexar_blue))
		}else{
			val deviceIDTV = findViewById<TextView>(R.id.device_id)
			deviceIDTV.setTextColor(getColor(R.color.warn_red_text))
		}
		// 연결 끊김 토스트는 노이즈가 커서 표시하지 않음 (로그만 남김)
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

	// ===== 자동 모드 CSV 수집 함수 =====
	/**
	 * 자동 모드 센서 데이터를 CSV용으로 수집 (예측된 RPE Scale 포함)
	 */
	private fun collectSensorDataForCsv(
		heartRate: Int,
		respiratoryRate: Int,
		objectTemp: Float,
		ambientTemp: Float,
		predictedRPE: Int?
	) {
		try {
			val csvRpeScale = predictedRPE  // 서버에서 받은 1-3 값을 그대로 사용

			val sensorData = SensorData(
				timestamp = System.currentTimeMillis(),
				heartRate = if (heartRate >= 0) heartRate else null,
				temperature = if (objectTemp >= 0f) objectTemp else null,
				ambientTemperature = if (ambientTemp >= 0f) ambientTemp else null,
				respiratory = if (respiratoryRate >= 0) respiratoryRate.toFloat() else null,
				ppgAvg = null,
				rpeScale = csvRpeScale // 예측된 RPE Scale (0-10 범위)
			)

			// 자동 모드용 센서 데이터 리스트에 추가
			autoCollectedSensorData.add(sensorData)
			
			Log.d(TAG, "자동 모드 센서 데이터 수집: HR=$heartRate, RR=$respiratoryRate, RPE=$csvRpeScale (예측: $predictedRPE)")
			
		} catch (e: Exception) {
			Log.e(TAG, "자동 모드 센서 데이터 수집 중 오류: ${e.message}", e)
		}
	}
}

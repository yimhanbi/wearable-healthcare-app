# HexarWork Demo - 생체 신호 모니터링 앱 

[![Android](https://img.shields.io/badge/Android-3DDC84?style=flat&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-0095D5?style=flat&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Wear OS](https://img.shields.io/badge/Wear%20OS-4285F4?style=flat&logo=wear-os&logoColor=white)](https://wearos.google.com/)

산업 및 건설현장 건강 모니터링을 위한 HexarWork 생체 신호 모니터링 앱입니다.

## 📱 주요 기능

### QR 스캐너
- **전체 화면 카메라 프리뷰**: 실시간 카메라 피드가 전체 화면에 표시
- **고급 스캔 오버레이**: 스캔 영역 외부를 어둡게 처리하는 프로페셔널한 UI
- **파란색 스캔 프레임**: 명확한 타겟팅을 위한 파란색 모서리 프레임
- **한국어 지원**: "QR코드를 스캔하여 기기에 연결하세요"
- **플래시라이트 토글**: 어두운 환경에서의 스캐닝 지원

### 연결 화면
- **카운트다운 타이머**: 5분 연결 타이머
- **블루투스 연결 애니메이션**: 시각적 연결 진행 상태
- **연결 상태 관리**: 성공/실패 처리

### Wear OS 지원
- **삼성 헬스 연동**: PPG 센서 데이터 수집
- **실시간 센서 모니터링**: 심박수, 혈중산소포화도 등
- **웨어러블 데이터 통신**: 스마트폰과 스마트워치 간 데이터 전송

## 🏗️ 기술 스택

### Android App (Main Module)
- **Language**: Kotlin
- **Min SDK**: API 24 (Android 7.0)
- **Target SDK**: API 34 (Android 14)
- **Camera**: CameraX
- **QR Scanning**: ML Kit Barcode Scanning
- **UI**: Custom Views, ConstraintLayout

### Wear OS Module
- **Samsung Health SDK**: v1.4.0
- **Sensor APIs**: PPG, Heart Rate, Temperature(Ambient Temperature)
- **Foreground Services**: 백그라운드 센서 모니터링

### 주요 라이브러리
```kotlin
// CameraX
implementation "androidx.camera:camera-camera2:$camerax_version"
implementation "androidx.camera:camera-lifecycle:$camerax_version"
implementation "androidx.camera:camera-view:$camerax_version"

// ML Kit
implementation 'com.google.mlkit:barcode-scanning:17.2.0'

// Samsung Health SDK
implementation files('libs/samsung-health-sensor-api-v1.4.0.aar')
```

## 📁 프로젝트 구조

```
HexarDemo/
├── app/                          # 메인 Android 앱
│   ├── src/main/java/
│   │   ├── controller/           # 비즈니스 로직
│   │   │   ├── QRScan/          # QR 스캔 컨트롤러
│   │   │   ├── Connection/      # 연결 관리
│   │   │   └── Loading/         # 로딩 화면
│   │   ├── view/                # UI 액티비티
│   │   │   ├── QRScan/          # QR 스캔 화면
│   │   │   │   ├── QRScanActivity.kt
│   │   │   │   └── QROverlayView.kt  # 커스텀 오버레이
│   │   │   ├── Connection/      # 연결 화면
│   │   │   └── Loading/         # 로딩 화면
│   │   └── utils/               # 유틸리티 클래스
│   └── src/main/res/
│       ├── layout/              # 레이아웃 파일
│       ├── drawable/            # 이미지 및 벡터 리소스
│       └── values/              # 색상, 문자열, 크기
├── wear/                        # Wear OS 모듈
│   ├── src/main/java/
│   │   ├── controller/          # 센서 및 헬스 관리
│   │   ├── model/               # 데이터 모델
│   │   └── view/                # Wear 화면
│   └── libs/                    # 삼성 헬스 SDK
└── README.md
```

## 🎨 UI/UX 특징

### QR 스캐너 화면
- **240dp 스캔 프레임**: 최적화된 크기
- **8dp 두께 모서리**: 명확한 시각적 가이드
- **둥근 끝 처리**: 부드러운 디자인
- **64dp 원형 버튼**: 터치하기 쉬운 크기
- **80dp 버튼 간격**: 적절한 여백

### 색상 시스템
```xml
<!-- 브랜드 색상 -->
<color name="hexar_brand">#164A8B</color>
<color name="hexar_blue">#3A78F2</color>

<!-- QR 스캔 색상 -->
<color name="scan_frame_blue">#3A78F2</color>
<color name="qr_scan_background">#CC000000</color>

<!-- 버튼 색상 -->
<color name="button_white">#FFFFFF</color>
<color name="button_blue">#3A78F2</color>
```

## 🚀 설치 및 실행

### 요구사항
- Android Studio Arctic Fox 이상
- Android SDK 24+
- Kotlin 1.8+

### 설치 방법
1. **저장소 클론**
   ```bash
   git clone https://github.com/yimhanbi/HexarDemo.git
   cd HexarDemo
   ```

2. **Android Studio에서 프로젝트 열기**
   ```
   File → Open → HexarDemo 폴더 선택
   ```

3. **의존성 동기화**
   ```
   Tools → Sync Project with Gradle Files
   ```

4. **앱 실행**
   ```
   Run → Run 'app'
   ```

### 권한 설정
앱 실행 시 다음 권한이 필요합니다:
- **카메라 권한**: QR 스캔 기능
- **인터넷 권한**: 네트워크 통신 (자동 승인)

## 📱 사용법

### QR 스캔 과정
1. **앱 실행** → 로딩 화면
2. **QR 스캔 화면** → 카메라 권한 허용
3. **QR 코드 스캔** → 기기의 QR 코드를 카메라로 스캔
4. **연결 화면** → 5분 카운트다운과 함께 연결 진행
5. **연결 완료** → 기기와 성공적으로 연결

### 버튼 기능
- **QR창 닫기**: 스캔 화면 종료
- **라이트 켜기/끄기**: 플래시라이트 토글

## 🔧 개발 참고사항

### 커스텀 뷰
`QROverlayView.kt`는 커스텀 Android View로 구현되어 있습니다:
- Canvas API를 사용한 직접 그리기
- 스캔 영역 외부 어둡게 처리
- 파란색 모서리 프레임 렌더링
- 중앙 십자가 타겟 표시

### 카메라 구현
CameraX를 사용하여 최신 카메라 API 활용:
```kotlin
// 프리뷰 설정
val preview = Preview.Builder().build()
preview.setSurfaceProvider(viewFinder.surfaceProvider)

// 이미지 분석 (QR 스캔)
val imageAnalyzer = ImageAnalysis.Builder()
    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
    .build()
```

### ML Kit 바코드 스캐닝
Google ML Kit을 사용한 실시간 QR 코드 인식:
```kotlin
private val scanner = BarcodeScanning.getClient()

scanner.process(image)
    .addOnSuccessListener { barcodes ->
        // QR 코드 처리 로직
    }
```

## 🏥 헬스케어 통합

### 삼성 센서 SDK
- PPG 센서 데이터 수집
- 실시간 심박수 모니터링
- 체온 및 주변온도 측정 
- IMU 허리 각도 측정 

### 센서 데이터 모델
```kotlin
data class SensorData(
    val heartRate: Int,
    val oxygenSaturation: Float,
    val stressLevel: Float,
    val timestamp: Long
)
```

## 📄 라이센스

이 프로젝트는 (주)헥사휴먼케어의 소유입니다.

## 👥 개발팀

- **Hexar Humancare** - 소프트웨어 개발팀 

## 📞 문의

프로젝트 관련 문의사항이 있으시면 GitHub Issues를 통해 연락해주세요.

---

**HexarWork** - 안전을 우선으로 생각하는 헥사워크와 함께해요 💙

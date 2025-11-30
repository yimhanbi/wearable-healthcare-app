# HexarWork

**산업 및 건설현장 건강 모니터링 시스템**

HexarWork는 산업 및 건설현장에서 작업자의 건강 상태를 실시간으로 모니터링하고 관리하는 Android 애플리케이션입니다. 웨어러블 기기와 연동하여 심박수, 호흡수, 체온 등의 생체 신호를 수집하고, 위험 상황을 감지하여 작업자의 안전을 보장합니다.

---

## 📱 프로젝트 개요

### 주요 기능

- **사용자 인증 및 관리**
  - 회원가입, 로그인, 자동 로그인
  - 사용자 프로필 조회 및 관리
  - JWT 기반 토큰 인증 (Access Token, Refresh Token)

- **기기 등록 및 연결**
  - QR 코드 스캔을 통한 기기 등록
  - BLE(Bluetooth Low Energy) 기반 기기 자동 연결
  - UUID 기반 기기 식별 및 관리

- **실시간 건강 데이터 모니터링**
  - 심박수(Heart Rate) 실시간 측정
  - 호흡수(Respiratory Rate) 실시간 측정
  - 체온(Temperature) 실시간 측정
  - 허리 각도(Lumbar Angle) 측정 및 분석

- **위험 상황 감지 및 알림**
  - 심박수/호흡수/체온 이상치 감지
  - 낙상 감지(Fall Detection)
  - 실시간 알림 배너 표시
  - 건강 데이터 임계값 기반 경고

- **RPE(주관적 운동 강도) 예측**
  - 심박수 및 호흡수 변화량 기반 RPE 예측
  - 활동 강도 모니터링

- **데이터 저장 및 동기화**
  - 건강 데이터 서버 자동 전송
  - 위치 정보 저장
  - CSV 파일 내보내기 기능

- **웨어러블 통신**
  - Wear OS 기기와 실시간 데이터 교환
  - Google Play Services Wearable API 활용
  - BLE 광고 전략 기반 배터리 최적화

---

## 🏗️ 프로젝트 구조

### 모듈 구성

```
HexarWork/
├── app/                    # 메인 Android 앱
│   ├── src/main/
│   │   ├── java/com/hexarhumancare/hexarwork/
│   │   │   ├── controller/     # 비즈니스 로직 컨트롤러
│   │   │   ├── model/         # 데이터 모델 및 API 서비스
│   │   │   ├── view/          # UI Activity 및 View
│   │   │   └── utils/        # 유틸리티 클래스
│   │   └── res/              # 리소스 파일
│   └── build.gradle.kts
│
├── wear/                   # Wear OS 워치 앱
│   ├── src/main/
│   │   ├── java/com/hexarhumancare/hexarwork/
│   │   │   ├── controller/   # 센서 컨트롤러 및 서비스
│   │   │   └── model/        # 센서 데이터 모델
│   │   └── res/
│   └── build.gradle.kts
│
└── settings.gradle.kts
```

### 아키텍처 패턴

프로젝트는 **Clean Architecture** 원칙을 따르며, 다음과 같은 계층 구조를 가집니다:

- **View Layer**: Activity 및 UI 컴포넌트
- **Controller Layer**: 비즈니스 로직 처리
- **Model Layer**: 데이터 모델 및 API 통신
- **Utils Layer**: 공통 유틸리티 및 헬퍼 클래스

---

## 🛠️ 기술 스택

### 언어 및 프레임워크
- **Kotlin** 1.9+
- **Android SDK** (minSdk: 24, targetSdk: 35)
- **Wear OS** SDK

### 주요 라이브러리

#### 네트워킹
- **Retrofit 2.9.0**: REST API 통신
- **OkHttp 4.12.0**: HTTP 클라이언트
- **Gson 2.10.1**: JSON 직렬화/역직렬화

#### 비동기 처리
- **Kotlin Coroutines 1.7.3**: 비동기 작업 처리
- **Kotlin Flow**: 반응형 데이터 스트림

#### UI/UX
- **Material Design 3**: Material Design 컴포넌트
- **ConstraintLayout 2.1.4**: 레이아웃 구성
- **Lottie 6.4.0**: 애니메이션 효과

#### 카메라 및 ML
- **CameraX 1.3.1**: 카메라 기능
- **ML Kit Barcode Scanning 17.2.0**: QR 코드 스캔

#### Firebase
- **Firebase Analytics**: 사용자 분석
- **Firebase Cloud Messaging**: 푸시 알림

#### 위치 및 웨어러블
- **Google Play Services Location 21.3.0**: 위치 서비스
- **Google Play Services Wearable 18.1.0**: 웨어러블 통신

#### 테스팅
- **JUnit**: 단위 테스트
- **Espresso**: UI 테스트

---

## 📦 주요 모듈 설명

### 1. 인증 모듈 (`controller/Login/`, `controller/Register/`)
- 사용자 로그인/회원가입 처리
- JWT 토큰 관리 및 자동 갱신
- 세션 관리

### 2. 기기 관리 모듈 (`controller/Device/`)
- QR 코드 스캔 및 파싱
- 기기 등록 및 조회 API 연동
- BLE 기기 스캔 및 연결

### 3. 건강 데이터 모듈 (`controller/UserScreen/healthDataController.kt`)
- 웨어러블 기기로부터 건강 데이터 수신
- 실시간 데이터 표시 및 분석
- 서버 자동 전송

### 4. 허리 각도 모듈 (`controller/Lumbar/`)
- 허리 각도 데이터 수집
- RPE 예측 연동
- 서버 전송

### 5. 웨어러블 통신 모듈 (`utils/WearableListenerService.kt`)
- Wear OS 기기와 메시지 교환
- 실시간 센서 데이터 수신
- 브로드캐스트 리시버를 통한 데이터 전달

### 6. QR 스캔 모듈 (`controller/QRScan/`, `view/QRScan/`)
- CameraX를 활용한 QR 코드 스캔
- ML Kit을 통한 바코드 인식
- UUID 파싱 및 검증

---

## 🚀 설치 및 실행

### 사전 요구사항
- Android Studio Hedgehog (2023.1.1) 이상
- JDK 11 이상
- Android SDK 24 이상
- Wear OS 에뮬레이터 또는 실제 기기 (워치 앱 테스트용)

### 빌드 및 실행

1. **프로젝트 클론**
   ```bash
   git clone https://github.com/yimhanbi/HexarWork.git
   cd HexarWork
   ```

2. **의존성 설치**
   ```bash
   ./gradlew build
   ```

3. **앱 실행**
   - Android Studio에서 프로젝트 열기
   - `app` 모듈을 선택하여 메인 앱 실행
   - `wear` 모듈을 선택하여 워치 앱 실행

### 환경 변수 설정 (릴리즈 빌드)

릴리즈 빌드를 위한 서명 키 설정:

```bash
export APP_STORE_FILE=../release.jks
export APP_STORE_PASSWORD=your_store_password
export APP_KEY_ALIAS=your_key_alias
export APP_KEY_PASSWORD=your_key_password
```

---

## 📡 API 엔드포인트

### 인증
- `POST /user/auth`: 사용자 로그인
- `POST /user/token/refresh`: 토큰 갱신
- `PUT /user/create`: 회원가입

### 사용자
- `GET /user/profile`: 사용자 프로필 조회
- `POST /user/fcm-token`: FCM 토큰 전송

### 기기
- `GET /device/one/uuid?uuid={UUID}`: UUID 기반 기기 조회
- `PUT /device/create`: 기기 생성
- `PUT /device/regist/create`: 기기 등록
- `GET /device/regist/one/token`: 등록된 기기 조회

### 건강 데이터
- `PUT /health/create`: 건강 데이터 저장
- `GET /health/last/one`: 최신 건강 데이터 조회
- `POST /predict`: RPE 예측

### 허리 각도
- `PUT /lumbar/create`: 허리 각도 데이터 저장

### 위치
- `PUT /location/create`: 위치 정보 저장

---

## 🔐 권한 요구사항

### 필수 권한
- **카메라**: QR 코드 스캔
- **인터넷**: API 통신
- **블루투스**: BLE 기기 연결
- **위치**: BLE 스캔 (Android 6.0+)
- **포그라운드 서비스**: 백그라운드 데이터 수집

### 선택 권한
- **저장소**: CSV 파일 내보내기
- **위치 (백그라운드)**: 위치 정보 수집

---

## 📱 주요 화면

### 1. LoadingActivity
- 앱 시작 화면
- 토큰 유효성 검사 및 자동 로그인 처리

### 2. LoginActivity / RegisterActivity
- 사용자 인증 화면

### 3. BeforeHomeActivity
- 기기 연결 전 홈 화면
- 기기 등록 유도

### 4. QRScanActivity
- QR 코드 스캔 화면
- 카메라 프리뷰 및 스캔 결과 처리

### 5. ConnectionActivity
- 기기 연결 중 화면
- BLE 스캔 및 연결 진행 상태 표시

### 6. AfterHomeActivity
- 기기 연결 후 메인 화면
- 실시간 건강 데이터 표시
- 위험 상황 알림 배너

---

## 🔄 기기 등록 및 연결 플로우

### 최초 기기 등록
1. QR 코드 스캔
2. UUID 추출 및 파싱
3. `GET /device/one/uuid` API 호출로 기기 조회
4. `PUT /device/regist/create` API 호출로 기기 등록
5. AfterHome 화면으로 이동

### 앱 재진입 시 자동 연결
1. Loading 화면에서 토큰 검증
2. BeforeHome 화면으로 이동
3. `GET /device/regist/one/token` API 호출로 등록된 기기 조회
4. BLE 스캔 시작 (10초 주기)
5. 기기 발견 시 자동 연결
6. AfterHome 화면으로 이동

자세한 내용은 [`기기_등록_로직_정리.md`](./기기_등록_로직_정리.md) 참고

---

## 🧪 테스팅

### 단위 테스트
```bash
./gradlew test
```

### UI 테스트
```bash
./gradlew connectedAndroidTest
```

---

## 📝 코딩 컨벤션

프로젝트는 다음 원칙을 따릅니다:

- **Clean Code**: 명확하고 읽기 쉬운 코드 작성
- **SOLID 원칙**: 객체지향 설계 원칙 준수
- **Kotlin 코딩 컨벤션**: Kotlin 공식 스타일 가이드 준수
- **함수형 프로그래밍**: 고차 함수 및 람다 활용

### 네이밍 규칙
- 클래스: PascalCase
- 함수/변수: camelCase
- 상수: UPPER_SNAKE_CASE
- 파일명: snake_case

---

## 🤝 기여하기

1. Fork the Project
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`)
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the Branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

---

## 📄 라이선스

이 프로젝트는 Hexar Humancare의 소유입니다.

---

## 👥 개발팀

**Hexar Humancare**

---

## 📞 문의

프로젝트 관련 문의사항이 있으시면 이슈를 등록해주세요.

---

## 🔗 관련 문서

- [기기 등록 로직 정리](./기기_등록_로직_정리.md)
- [사용자 프로필 API 문서]([./Hexarwork-Fire-Department-App/USER_PROFILE_API_README.md](http://211.188.57.171:5000/api-docs/))



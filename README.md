# HexarWork

**산업 및 공공 현장 작업자를 위한 건강·안전 모니터링 시스템**

HexarWork는 산업·공공 환경에서 근무하는 작업자의 상태를  
**Android 앱 + Wear OS 워치 + 외부 센서**를 통해 실시간으로 모니터링하는 시스템입니다.

웨어러블 기기와 센서를 통해 심박수, 호흡수, 체온 등 주요 생체 신호와  
작업 중 발생하는 자세·움직임 정보를 수집하여,  
작업자의 상태를 분석하고 위험 상황을 빠르게 감지할 수 있도록 설계되었습니다.

본 프로젝트는 **지자체 AI 실증 지원 사업**의 일환으로 수행되었으며  
작업자의 활동 강도(RPE) 예측, 반복 동작 감지, 3차원 자세 분석 등  
AI 기반 기능을 개발·실증하는 과정에 참여했습니다.

---

## ✨ 주요 기여 사항

- **Android / Wear OS 앱 개발**
  - 사용자 인증, 기기 등록, 실시간 데이터 스트리밍 UI 구성

- **BLE 기반 외부 센서·웨어러블 통신**
  - QR 코드 기반 기기 등록 및 BLE 자동 연결 로직 개발

- **생체 신호 수집 및 분석**
  - 심박수 · 호흡수 · 체온 · 활동량 데이터 파이프라인 구성

- **3D 자세 분석 기능**
  - 아두이노 기반 자세 센서 데이터 파싱 및 시각화 로직 개발

- **AI 모델 연동**
  - 작업자의 생체 신호 변화를 기반으로 한 RPE(운동 강도) 예측 기능 구현

- **현장 실증 지원**
  - 다양한 근로자 대상의 실증 현장 테스트 참여  
  - 데이터 수집 · 모니터링 · 분석 기능 고도화

> ※ 일부 구체적 기술 · 고객 정보는 보안상 공개하지 않았습니다.

---

## 🧩 시스템 주요 기능

- 실시간 건강 데이터 모니터링  
- BLE 기반 웨어러블 기기 자동 연결  
- QR 코드 기반 기기 등록  
- 심박수 · 호흡수 · 체온 측정  
- 허리 각도(Lumbar Angle) 측정 및 데이터 분석  
- 위험 상황 감지 및 알림  
- AI 기반 RPE 예측  
- 건강 데이터 서버 연동 및 동기화  
- Wear OS 기기와 실시간 데이터 교환
- Firebase Cloud Messaging(FCM) 푸시 알림

---

## 🛠️ 기술 스택

**언어 및 플랫폼**
- Kotlin  
- Android SDK (minSdk 24+)  
- Wear OS  

**주요 라이브러리**
- Retrofit, OkHttp, Gson  
- CameraX, ML Kit  
- Google Play Services (Location / Wearable)  
- Coroutines, Flow  
- Material Design 3  

**하드웨어/센서**
- BLE 기반 웨어러블 기기  
- 아두이노 기반 3D 자세 센서  

---

## 📂 프로젝트 구조(요약)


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

---

## 🔐 주의 사항

본 프로젝트는 기업 소유 기술이 포함된 프로젝트이며,  
포트폴리오 목적 외의 상업적 사용을 금합니다.  
일부 기술적 내용은 회사 보안 정책에 따라 비공개 처리되었습니다.

---

## 👥 개발

**Hexar Humancare**

---



# HexarWork 사용자 프로필 API 클라이언트

이 문서는 HexarWork 앱의 사용자 프로필 조회 API 클라이언트 구현에 대해 설명합니다.

## 📋 API 명세

### 엔드포인트
- **URL**: `GET /user/profile`
- **Content-Type**: `application/json`
- **Authorization**: `Bearer {AccessToken}`

### 요청 헤더
| Name | Description | Required |
|------|-------------|----------|
| Content-Type | application/json | ✅ |
| authorization | Bearer {AccessToken} | ✅ |

### 응답 형식

#### 성공 응답 (200)
```json
{
  "code": 200,
  "message": "OK",
  "body": {
    "user": {
      "id": 5,
      "nickname": "이용현"
    }
  }
}
```

#### 에러 응답
- **404**: 사용자를 찾을 수 없음
- **500**: 서버 내부 오류

## 🏗️ 구현 구조

### 1. 데이터 모델 (`model/`)

#### `ApiResponse<T>`
```kotlin
data class ApiResponse<T>(
    val code: Int,
    val message: String,
    val body: T
)
```

#### `UserProfileResponse`
```kotlin
data class UserProfileResponse(
    val user: User
)
```

#### `User`
```kotlin
data class User(
    val id: Int,
    val nickname: String
)
```

### 2. API 서비스 (`model/HexarWorkApiService.kt`)
```kotlin
interface HexarWorkApiService {
    @GET("user/profile")
    suspend fun getUserProfile(
        @Header("authorization") authorization: String
    ): Response<ApiResponse<UserProfileResponse>>
}
```

### 3. 모델 계층 (`model/GetUserModel.kt`)
- `UserModel` 인터페이스
- `UserModelImpl` 구현체
- API 응답 처리 및 에러 핸들링

### 4. 컨트롤러 계층 (`controller/UserScreen/`)
- `UserProfileController` 인터페이스
- `UserProfileControllerImpl` 구현체
- 비즈니스 로직 및 상태 관리

### 5. 뷰 계층 (`view/UserScreen/`)
- `UserProfileView` 인터페이스
- `UserProfileActivity` 구현체
- UI 상태 관리 및 사용자 상호작용

### 6. 유틸리티 (`utils/`)
- `TokenManager`: 액세스 토큰 관리
- `SharedPreferencesTokenManager`: SharedPreferences 기반 토큰 저장
- `NetworkUtils`: Retrofit 설정
- `MockApiService`: 테스트용 API 서비스

## 🚀 사용 방법

### 1. 기본 사용법

```kotlin
// 컨트롤러 설정
val tokenManager = SharedPreferencesTokenManager(context)
val apiService = NetworkUtils.getHexarWorkApiService()
val userModel = UserModelImpl(apiService)
val controller = UserProfileControllerImpl(this, userModel, tokenManager)

// 사용자 프로필 로드
controller.loadUserProfile()
```

### 2. 토큰 관리

```kotlin
// 토큰 저장
tokenManager.saveAccessToken("your_access_token")

// 토큰 조회
val token = tokenManager.getAccessToken()

// 토큰 삭제
tokenManager.clearAccessToken()

// 토큰 존재 여부 확인
val hasToken = tokenManager.hasAccessToken()
```

### 3. 에러 처리

```kotlin
// 컨트롤러에서 자동으로 처리되는 에러들
- 400: 잘못된 요청 (토큰 형식 오류 등)
- 401: 인증 실패 (토큰 만료 등)
- 404: 사용자를 찾을 수 없음
- 500: 서버 내부 오류
- 네트워크 오류
```

## 🧪 테스트

### Mock API 서비스 사용
개발 및 테스트 단계에서는 `MockApiService`를 사용하여 실제 백엔드 없이 테스트할 수 있습니다.

```kotlin
// UserProfileActivity에서
private fun createApiService(): HexarWorkApiService {
    return MockApiService() // 테스트용
    // return NetworkUtils.getHexarWorkApiService() // 실제 구현
}
```

### 테스트 토큰
테스트를 위해 자동으로 더미 토큰이 생성됩니다:
- **토큰**: `test_token_12345`
- **응답**: 사용자 ID 5, 닉네임 "이용현"

## 📱 UI 화면

### UserProfileActivity
- 사용자 ID 및 닉네임 표시
- 로딩 인디케이터
- 에러 메시지 표시
- QR 스캔 버튼

### 레이아웃 파일
- `activity_user_profile.xml`
- Material Design 컴포넌트 사용
- 반응형 레이아웃

## 🔧 설정

### 1. 의존성 추가
```kotlin
// build.gradle.kts
dependencies {
    // Retrofit
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    
    // OkHttp
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    
    // Gson
    implementation("com.google.code.gson:gson:2.10.1")
    
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
```

### 2. 권한 설정
```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.INTERNET" />
```

### 3. API 베이스 URL 설정
```kotlin
// NetworkUtils.kt
private const val BASE_URL = "https://api.hexarwork.com/" // 실제 URL로 변경
```

## 🔄 실제 구현으로 전환

### 1. MockApiService 제거
```kotlin
// UserProfileActivity.kt
private fun createApiService(): HexarWorkApiService {
    return NetworkUtils.getHexarWorkApiService() // 실제 API 서비스 사용
}
```

### 2. 테스트 토큰 제거
```kotlin
// UserProfileActivity.kt
private fun setupController() {
    val tokenManager = SharedPreferencesTokenManager(this)
    // 테스트 토큰 생성 코드 제거
    
    val apiService = createApiService()
    val userModel = UserModelImpl(apiService)
    controller = UserProfileControllerImpl(this, userModel, tokenManager)
}
```

### 3. 실제 API URL 설정
```kotlin
// NetworkUtils.kt
private const val BASE_URL = "https://your-actual-api-url.com/"
```

## 📝 주의사항

1. **토큰 보안**: 실제 구현에서는 토큰을 안전하게 저장해야 합니다.
2. **에러 처리**: 네트워크 오류 및 서버 오류에 대한 적절한 사용자 피드백을 제공해야 합니다.
3. **로딩 상태**: API 호출 중에는 적절한 로딩 인디케이터를 표시해야 합니다.
4. **토큰 만료**: 토큰이 만료된 경우 자동으로 로그인 화면으로 리다이렉트됩니다.

## 🐛 문제 해결

### 일반적인 문제들

1. **토큰이 null인 경우**
   - `TokenManager.getAccessToken()`이 null을 반환
   - 로그인 화면으로 리다이렉트됨

2. **네트워크 오류**
   - 인터넷 연결 확인
   - API 서버 상태 확인

3. **권한 오류**
   - `INTERNET` 권한이 AndroidManifest.xml에 추가되었는지 확인

## 📞 지원

추가 질문이나 문제가 있으시면 개발팀에 문의해주세요.

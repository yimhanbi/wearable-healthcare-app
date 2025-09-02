plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.example.wear"
    compileSdk = 35

    defaultConfig {
        // Data Layer requires the same applicationId as the phone app
        applicationId = "com.example.hexarworkdemo"
        minSdk = 28  // Android 9 (API 28) 지원
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

    }

    // 간편 디버그 빌드를 위해 서명 속성을 선택적으로 사용
    signingConfigs {
        create("release") {
            val env = System.getenv()
            val store = env["WEAR_STORE_FILE"]
            val storePw = env["WEAR_STORE_PASSWORD"]
            val alias = env["WEAR_KEY_ALIAS"]
            val keyPw = env["WEAR_KEY_PASSWORD"]
            if (!store.isNullOrBlank() && !storePw.isNullOrBlank() && !alias.isNullOrBlank() && !keyPw.isNullOrBlank()) {
                storeFile = file(store)
                storePassword = storePw
                keyAlias = alias
                keyPassword = keyPw
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            // 환경변수가 설정된 경우에만 릴리즈 키로 서명, 아니면 기본 디버그 키 사용
            val hasRelease = signingConfigs.getByName("release").storeFile != null
            if (hasRelease) signingConfig = signingConfigs.getByName("release")
            isDebuggable = true
        }
    }
    
    // Lint 설정
    lint {
        abortOnError = false  // Lint 오류로 인한 Build 실패 방지
        checkReleaseBuilds = false  // Release 빌드 시 Lint 체크 비활성화
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
}


dependencies {
    implementation(files("libs/samsung-health-sensor-api-1.4.1.aar"))
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.0")
    implementation("com.github.wendykierp:JTransforms:3.1")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.core:core:1.16.0")
    implementation("androidx.wear:wear:1.3.0")
    implementation("com.google.android.gms:play-services-wearable:18.1.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    
    // Activity Result API 의존성
    implementation("androidx.activity:activity-ktx:1.8.2")
    
    // BLE 관련 의존성 제거 (Android 기본 API 사용)
    // implementation("androidx.bluetooth:bluetooth:1.0.0-alpha01")
}





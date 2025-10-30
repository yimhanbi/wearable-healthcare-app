plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.hexarhumancare.hexarwork"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hexarhumancare.hexarwork"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val env = System.getenv()
            // Allow both APP_* and WEAR_* envs; prefer APP_*, fallback to WEAR_*
            val store = env["APP_STORE_FILE"] ?: env["WEAR_STORE_FILE"] ?: "../release.jks"
            val storePw = env["APP_STORE_PASSWORD"] ?: env["WEAR_STORE_PASSWORD"]
            val alias = env["APP_KEY_ALIAS"] ?: env["WEAR_KEY_ALIAS"]
            val keyPw = env["APP_KEY_PASSWORD"] ?: env["WEAR_KEY_PASSWORD"]
            if (!storePw.isNullOrBlank() && !alias.isNullOrBlank() && !keyPw.isNullOrBlank()) {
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        buildConfig = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {


    //프로그레스 바 애니메이션 
    implementation ("com.airbnb.android:lottie:6.4.0")

    //위치 권한 관련
    implementation("com.google.android.gms:play-services-location:21.3.0")

    //Firebase 관련
    implementation(platform("com.google.firebase:firebase-bom:34.3.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-messaging")


    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    
    // ConstraintLayout - 레이아웃 inflate 오류 해결용
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    
    // CameraX dependencies
    implementation("androidx.camera:camera-core:1.3.1")
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")
    
    // ML Kit Barcode Scanning
    implementation("com.google.mlkit:barcode-scanning:17.2.0")
    
    // Networking dependencies
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")
    
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // Wearable communications
    implementation("com.google.android.gms:play-services-wearable:18.1.0")
    
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
package com.hexarhumancare.hexarwork.utils

import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 네트워크 유틸리티 클래스
 * Retrofit 인스턴스 생성 및 API 서비스 설정을 담당합니다.
 */
object NetworkUtils {

    // Base URLs
    private const val BASE_URL = "http://211.188.57.171:5000/"
    private const val PREDICTION_BASE_URL = "http://211.188.57.171:6000/"
    
    // AuthInterceptor를 사용하는 OkHttpClient 생성
    fun createOkHttpClient(tokenManager: TokenManager? = null): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
        val builder = OkHttpClient.Builder()
            // 인증 인터셉터는 토큰이 있을 때만 추가
            .apply {
            }
            // 로깅 인터셉터는 한 번만 추가
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
        
        return builder.build()
    }
    
    // 토큰 매니저를 받는 API 서비스 생성
    fun getHexarWorkApiService(tokenManager: TokenManager? = null): HexarWorkApiService {
        val client = createOkHttpClient(tokenManager)
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        return retrofit.create(HexarWorkApiService::class.java)
    }
    
    fun getPredictionApiService(tokenManager: TokenManager? = null): HexarWorkApiService {
        android.util.Log.d("NetworkUtils", "예측 API 서비스 생성: BASE_URL=$PREDICTION_BASE_URL")
        val client = createPredictionOkHttpClient(tokenManager)
        val retrofit = Retrofit.Builder()
            .baseUrl(PREDICTION_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        val service = retrofit.create(HexarWorkApiService::class.java)
        android.util.Log.d("NetworkUtils", "예측 API 서비스 생성 완료")
        return service
    }
    
    // 예측 API 전용 OkHttpClient (짧은 타임아웃)
    private fun createPredictionOkHttpClient(tokenManager: TokenManager? = null): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
        val builder = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)  // 연결 타임아웃 10초
            .readTimeout(15, TimeUnit.SECONDS)     // 읽기 타임아웃 15초
            .writeTimeout(10, TimeUnit.SECONDS)    // 쓰기 타임아웃 10초
        
        return builder.build()
    }
    
    // 기존 메서드들 (하위 호환성 유지)
    fun getHexarWorkApiService(): HexarWorkApiService {
        return getHexarWorkApiService(null)
    }
    
    fun getPredictionApiService(): HexarWorkApiService {
        return getPredictionApiService(null)
    }
}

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
    private const val BASE_URL = "http://211.188.57.171:5000/" // health/create 등
    private const val PREDICTION_BASE_URL = "http://211.188.57.171:6000/" // POST /predict 전용
    
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    private val predictionRetrofit = Retrofit.Builder()
        .baseUrl(PREDICTION_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    /**
     * HexarWork API 서비스 인스턴스를 반환합니다.
     * @return HexarWorkApiService 인스턴스
     */
    fun getHexarWorkApiService(): HexarWorkApiService {
        return retrofit.create(HexarWorkApiService::class.java)
    }
    
    /**
     * RPE 예측 API 서비스 인스턴스를 반환합니다.
     * @return HexarWorkApiService 인스턴스 (예측 서버용)
     */
    fun getPredictionApiService(): HexarWorkApiService {
        return predictionRetrofit.create(HexarWorkApiService::class.java)
    }
}

package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.hexarhumancare.hexarwork.model.api.HexarWorkApiService
import com.hexarhumancare.hexarwork.model.health.HealthModelImpl
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * NetworkUtils
 * Retrofit + OkHttp 클라이언트 설정 및 자동 토큰 갱신 관리
 */
object NetworkUtils {

    private const val BASE_URL = "http://211.188.57.171:5001/"
    private const val PREDICTION_BASE_URL = "http://211.188.57.171:6000/"



    /**
     * AccessToken 자동 첨부
     * (401 처리는 TokenAuthenticator가 담당)
     */
    private fun createAuthInterceptor(tokenManager: TokenManager?): Interceptor {
        return Interceptor { chain ->
            val original = chain.request()
            val accessToken = tokenManager?.getAccessToken()

            if (accessToken.isNullOrEmpty()) {
                Log.w("NetworkUtils", "AccessToken 없음 → 그대로 요청 진행")
                return@Interceptor chain.proceed(original)
            }

            val newRequest = original.newBuilder()
                .addHeader("authorization", "Bearer $accessToken")
                .build()

            chain.proceed(newRequest)
        }
    }

    /**
     * OkHttpClient 생성
     */
    fun createOkHttpClient(context: Context, tokenManager: TokenManager? = null): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val builder = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .authenticator(TokenAuthenticator(context)) //  401 시 자동 재요청

        // 토큰 헤더 자동 첨부
        tokenManager?.let {
            builder.addInterceptor(createAuthInterceptor(it))
        }

        return builder.build()
    }

    /**
     HexarWork 기본 API
     */
    fun getHexarWorkApiService(context: Context, tokenManager: TokenManager? = null): HexarWorkApiService {
        val client = createOkHttpClient(context, tokenManager)
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        return retrofit.create(HexarWorkApiService::class.java)
    }

    /**
     예측용 (토큰 불필요)
     */
    fun getPredictionApiService(): HexarWorkApiService {
        Log.d("NetworkUtils", "예측 API 서비스 생성: BASE_URL=$PREDICTION_BASE_URL")

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(PREDICTION_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        return retrofit.create(HexarWorkApiService::class.java)
    }

    /**
     * Check current network availability.
     */
    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager: ConnectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        val hasInternet: Boolean = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated: Boolean = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return hasInternet && isValidated
    }
}

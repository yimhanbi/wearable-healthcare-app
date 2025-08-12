package com.example.hexarworkdemo.utils

import com.example.hexarworkdemo.model.ApiResponse
import com.example.hexarworkdemo.model.HexarWorkApiService
import com.example.hexarworkdemo.model.UserProfileResponse
import com.example.hexarworkdemo.model.User
import retrofit2.Response
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * Mock API 서비스 구현체
 * 실제 백엔드 서버 없이 테스트할 수 있도록 API 응답을 시뮬레이션합니다.
 */
class MockApiService : HexarWorkApiService {
    
    override suspend fun getUserProfile(authorization: String): Response<ApiResponse<UserProfileResponse>> {
        // 네트워크 지연을 시뮬레이션
        delay(1000)
        
        // 토큰 유효성 검사
        if (!authorization.startsWith("Bearer ")) {
            return Response.error(400, "".toResponseBody(null))
        }
        
        val token = authorization.substring(7)
        if (token.isBlank()) {
            return Response.error(401, "".toResponseBody(null))
        }
        
        // 성공 응답 시뮬레이션
        val mockUser = User(
            id = 5,
            nickname = "이용현"
        )
        
        val responseBody = ApiResponse(
            code = 200,
            message = "OK",
            body = UserProfileResponse(user = mockUser)
        )
        
        return Response.success(responseBody)
    }
}

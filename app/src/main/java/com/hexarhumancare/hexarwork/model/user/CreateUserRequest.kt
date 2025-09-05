package com.hexarhumancare.hexarwork.model.user

data class CreateUserRequest(
    val phone: String,
    val password: String,
    val nickname: String
)
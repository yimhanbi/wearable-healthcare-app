package com.example.hexarworkdemo.model

data class CreateUserRequest(
    val phone: String,
    val password: String,
    val nickname: String
)
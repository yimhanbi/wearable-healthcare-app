package com.hexarhumancare.hexarwork.utils

import android.annotation.SuppressLint
import android.content.Context

object AppContextHolder {

    @SuppressLint("StaticFieldLeak")
    lateinit var context: Context

    fun init(appContext: Context) {
        context = appContext
    }
}


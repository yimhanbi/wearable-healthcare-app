package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hexarhumancare.hexarwork.view.Login.LoginActivity
import java.util.concurrent.atomic.AtomicBoolean

object SessionNavigator {

    private val gate = AtomicBoolean(false)

    fun goToLogin(context: Context) {
        if (!gate.compareAndSet(false, true)) {
            Log.w("SessionNavigator", "중복 로그인 이동 차단됨")
            return
        }

        Log.d("SessionNavigator", "LoginActivity로 이동")

        val appContext = context.applicationContext
        val intent = Intent(appContext, LoginActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        appContext.startActivity(intent)
        
        // LoginActivity 시작 후 gate 리셋 (다음 이동을 위해)
        Handler(Looper.getMainLooper()).postDelayed({
            resetGate()
        }, 500)
    }

    fun resetGate() {
        gate.set(false)
        Log.d("SessionNavigator", "Gate 리셋됨")
    }
}


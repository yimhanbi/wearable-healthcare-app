package com.example.hexarworkdemo

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.example.hexarworkdemo.view.Loading.LoadingActivity

class MainActivity : ComponentActivity() {

    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, "MainActivity 시작")

        // 올바른 순서: LoadingActivity → BeforeLogin → LoginActivity → BeforeHome
        navigateToLoading()
    }

    private fun navigateToLoading() {
        Log.d(TAG, "LoadingActivity로 이동")
        val intent = Intent(this, LoadingActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "MainActivity 종료")
    }
}
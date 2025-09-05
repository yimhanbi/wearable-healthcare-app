package com.hexarhumancare.hexarwork.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class HealthDataBroadcastLogger : BroadcastReceiver() {

    private val TAG = "HealthDataBR"

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WearableListenerService.ACTION_HEALTH_DATA) return

        val hr = intent.getIntExtra(WearableListenerService.EXTRA_HR, -1)
        val rr = intent.getIntExtra(WearableListenerService.EXTRA_RR, -1)
        val obj = intent.getFloatExtra(WearableListenerService.EXTRA_OBJ_TEMP, -1f)
        val amb = intent.getFloatExtra(WearableListenerService.EXTRA_AMB_TEMP, -1f)
        val lumbar = intent.getFloatExtra(WearableListenerService.EXTRA_LUMBAR, -1f)

        Log.i(TAG, "ACTION_HEALTH_DATA(${WearableListenerService.ACTION_HEALTH_DATA}) 수신: HR=$hr, RR=$rr, OBJ=$obj, AMB=$amb, LUMBAR=$lumbar")
    }
}



package com.hexarhumancare.hexarwork.utils

import android.content.Context
import android.content.Intent
import android.util.Log

object NavigationUtils {
    
    // Intent Flags
    const val FLAG_NEW_TASK_CLEAR_TASK = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    const val FLAG_CLEAR_TOP_SINGLE_TOP = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    
    // Navigation Messages
    const val MSG_NAVIGATION_START = "화면 이동 시작"
    const val MSG_NAVIGATION_COMPLETE = "화면 이동 완료"
    const val MSG_BACK_PRESSED = "뒤로 가기 버튼 클릭"
    
    /**
     * 새 화면으로 이동 (이전 화면 스택 클리어)
     */
    fun navigateToActivity(context: Context, targetActivity: Class<*>, finishCurrent: Boolean = true) {
        Log.d("NavigationUtils", "$MSG_NAVIGATION_START: ${targetActivity.simpleName}")
        
        val intent = Intent(context, targetActivity)
        
        // Context가 Activity인 경우와 아닌 경우를 구분
        if (context is android.app.Activity) {
            // Activity인 경우 일반적인 화면 이동
            context.startActivity(intent)
            if (finishCurrent) {
                context.finish()
            }
        } else {
            // Context가 Activity가 아닌 경우 (ApplicationContext 등)
            intent.flags = FLAG_NEW_TASK_CLEAR_TASK
            context.startActivity(intent)
        }
        
        Log.d("NavigationUtils", "$MSG_NAVIGATION_COMPLETE: ${targetActivity.simpleName}")
    }
    
    /**
     * 일반 화면 이동
     */
    fun navigateToActivitySimple(context: Context, targetActivity: Class<*>, finishCurrent: Boolean = true) {
        Log.d("NavigationUtils", "$MSG_NAVIGATION_START: ${targetActivity.simpleName}")
        
        val intent = Intent(context, targetActivity)
        context.startActivity(intent)
        
        if (finishCurrent && context is android.app.Activity) {
            context.finish()
        }
        
        Log.d("NavigationUtils", "$MSG_NAVIGATION_COMPLETE: ${targetActivity.simpleName}")
    }
    
    /**
     * 뒤로 가기 처리 (특정 화면으로 돌아가기)
     */
    fun navigateBackToActivity(context: Context, targetActivity: Class<*>) {
        Log.d("NavigationUtils", "$MSG_BACK_PRESSED: ${targetActivity.simpleName}")
        
        val intent = Intent(context, targetActivity)
        intent.flags = FLAG_CLEAR_TOP_SINGLE_TOP
        context.startActivity(intent)
        
        if (context is android.app.Activity) {
            context.finish()
        }
    }
} 
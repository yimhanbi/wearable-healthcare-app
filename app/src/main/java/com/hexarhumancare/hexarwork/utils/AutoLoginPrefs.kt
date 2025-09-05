package com.hexarhumancare.hexarwork.utils

import android.content.Context

object AutoLoginPrefs {
    private const val PREF_NAME = "auth_prefs"
    private const val KEY_AUTO_LOGIN = "auto_login_enabled"

    fun setEnabled(context: Context, enabled: Boolean) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit().putBoolean(KEY_AUTO_LOGIN, enabled).apply()
    }

    fun isEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getBoolean(KEY_AUTO_LOGIN, true)
    }
}






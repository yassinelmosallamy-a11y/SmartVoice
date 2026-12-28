package com.talkdim.screenreader

import android.content.Context
import android.content.SharedPreferences

object PrefsManager {
    private const val PREFS_NAME = "talkdim_prefs"
    private const val KEY_CURTAIN_ENABLED = "curtain_enabled"
    private const val KEY_DIM_PERCENT = "dim_percent"
    private const val KEY_SPEECH_RATE = "speech_rate"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isCurtainEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CURTAIN_ENABLED, false)

    fun setCurtainEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CURTAIN_ENABLED, enabled).apply()
    }

    fun getDimPercent(context: Context): Int =
        prefs(context).getInt(KEY_DIM_PERCENT, 90)

    fun setDimPercent(context: Context, percent: Int) {
        prefs(context).edit().putInt(KEY_DIM_PERCENT, percent.coerceIn(10, 100)).apply()
    }

    fun getSpeechRate(context: Context): Float =
        prefs(context).getFloat(KEY_SPEECH_RATE, 1.0f)

    fun setSpeechRate(context: Context, rate: Float) {
        prefs(context).edit().putFloat(KEY_SPEECH_RATE, rate.coerceIn(0.5f, 2.5f)).apply()
    }
}

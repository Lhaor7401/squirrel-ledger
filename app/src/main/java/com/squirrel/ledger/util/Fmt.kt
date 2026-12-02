package com.squirrel.ledger.util

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Fmt {
    fun money(cents: Long): String = String.format(Locale.CHINA, "%.2f", cents / 100.0)

    fun signedMoney(cents: Long, income: Boolean): String =
        (if (income) "+" else "-") + money(cents)

    fun time(millis: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))

    fun day(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(millis))

    fun monthLabel(cal: java.util.Calendar): String =
        String.format(Locale.CHINA, "%d年%d月", cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1)
}

object Prefs {
    private const val NAME = "settings"
    private const val KEY_AUTO = "auto_capture"

    private fun sp(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun autoCapture(context: Context): Boolean = sp(context).getBoolean(KEY_AUTO, true)

    fun setAutoCapture(context: Context, value: Boolean) {
        sp(context).edit().putBoolean(KEY_AUTO, value).apply()
    }
}

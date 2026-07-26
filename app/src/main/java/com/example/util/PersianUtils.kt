package com.example.util

import android.icu.util.Calendar
import android.icu.util.ULocale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object PersianUtils {

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(text: String): String {
        val sb = StringBuilder()
        for (ch in text) {
            if (ch in '0'..'9') {
                sb.append(persianDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toPersianDigits(number: Long): String {
        return toPersianDigits(number.toString())
    }

    fun toPersianDigits(number: Int): String {
        return toPersianDigits(number.toString())
    }

    fun formatTime(timeMillis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        sdf.timeZone = TimeZone.getDefault()
        return toPersianDigits(sdf.format(Date(timeMillis)))
    }

    fun getPersianDateString(timeMillis: Long): String {
        return try {
            val uLocale = ULocale("fa_IR@calendar=persian")
            val calendar = Calendar.getInstance(uLocale)
            calendar.timeInMillis = timeMillis
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH) + 1
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            val formatted = String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
            toPersianDigits(formatted)
        } catch (e: Exception) {
            val sdf = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
            toPersianDigits(sdf.format(Date(timeMillis)))
        }
    }

    fun formatDate(timeMillis: Long): String {
        return getPersianDateString(timeMillis)
    }

    fun getCurrentDateString(): String {
        return getPersianDateString(System.currentTimeMillis())
    }

    fun formatDuration(durationMinutes: Long?): String {
        if (durationMinutes == null || durationMinutes <= 0) {
            return toPersianDigits("0 دقیقه")
        }
        val hours = durationMinutes / 60
        val mins = durationMinutes % 60
        return when {
            hours > 0 && mins > 0 -> toPersianDigits("$hours ساعت و $mins دقیقه")
            hours > 0 -> toPersianDigits("$hours ساعت")
            else -> toPersianDigits("$mins دقیقه")
        }
    }
}

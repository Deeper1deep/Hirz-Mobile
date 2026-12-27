package com.deeper.hirz.ui

import android.content.Context
import android.text.format.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Counts use Western digits in both languages, for legibility. */
fun formatCount(value: Int): String = value.toString()

/** A minute of the day, in the phone's 12 or 24 hour style. */
fun formatMinute(context: Context, minute: Int): String {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minute / 60)
        set(Calendar.MINUTE, minute % 60)
    }
    return formatTime(context, calendar.timeInMillis)
}

fun formatTime(context: Context, at: Long): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(at)).westernDigits()
}

fun formatDay(at: Long): String =
    SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(at)).westernDigits()

/** Date formatters may ignore the locale's Latin-digit setting, so it is applied here too. */
fun String.westernDigits(): String = map {
    when (it) {
        in '\u0660'..'\u0669' -> '0' + (it - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (it - '\u06F0')
        else -> it
    }
}.joinToString("")

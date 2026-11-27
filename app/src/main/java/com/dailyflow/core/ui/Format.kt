package com.dailyflow.core.ui

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

fun LocalTime.formatShort(): String = format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

fun Int.formatMinutes(): String = when {
    this < 60 -> "$this min"
    this % 60 == 0 -> "${this / 60} h"
    else -> "${this / 60} h ${this % 60} min"
}

/** "Every day", or the short names of the selected days in Monday-first order. */
fun Set<DayOfWeek>.formatDays(everyDay: String): String =
    if (size == DayOfWeek.entries.size) everyDay
    else DayOfWeek.entries.filter { it in this }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }

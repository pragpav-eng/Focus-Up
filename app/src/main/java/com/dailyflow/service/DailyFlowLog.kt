package com.dailyflow.service

/**
 * Logcat tags. Filter everything with:  adb logcat -s DailyFlow.Alarm DailyFlow.Monitor DailyFlow.Engine DailyFlow.Overlay DailyFlow.Service DailyFlow.Receiver
 * (or `adb logcat | grep DailyFlow.`).
 */
object LogTags {
    const val ALARM = "DailyFlow.Alarm"
    const val MONITOR = "DailyFlow.Monitor"
    const val ENGINE = "DailyFlow.Engine"
    const val OVERLAY = "DailyFlow.Overlay"
    const val SERVICE = "DailyFlow.Service"
    const val RECEIVER = "DailyFlow.Receiver"
    const val AUDIO = "DailyFlow.Audio"
}

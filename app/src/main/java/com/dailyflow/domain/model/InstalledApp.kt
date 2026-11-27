package com.dailyflow.domain.model

/** A launchable app on the device. Icons are resolved in the UI layer so no Android types leak into the domain. */
data class InstalledApp(val packageName: String, val label: String)

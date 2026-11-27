package com.dailyflow.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Intents that open the system screens where the user grants DailyFlow's special accesses. */
object SystemSettings {
    private fun packageUri(context: Context) = Uri.parse("package:${context.packageName}")

    /** Usage Access list (Android 10+ honours the package URI to open DailyFlow's own entry directly). */
    fun usageAccess(context: Context) = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData(packageUri(context))
    private fun usageAccessGeneric() = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun overlay(context: Context) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri(context))
    fun exactAlarm(context: Context) = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context))
    fun appNotifications(context: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /** Starts [primary], then [fallback]; returns false if no activity could handle either (OEM variations). */
    fun launch(context: Context, primary: Intent, fallback: Intent? = null): Boolean {
        for (intent in listOfNotNull(primary, fallback)) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: ActivityNotFoundException) {
                // try the next one
            } catch (_: SecurityException) {
                // some OEM screens reject the package URI
            }
        }
        return false
    }

    fun launchUsageAccess(context: Context) = launch(context, usageAccess(context), usageAccessGeneric())
}

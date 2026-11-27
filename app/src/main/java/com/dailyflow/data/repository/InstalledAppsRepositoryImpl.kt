package com.dailyflow.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.dailyflow.core.common.IoDispatcher
import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.repository.InstalledAppsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Lists launchable apps via PackageManager.
 *
 * Package visibility (Android 11+): the manifest declares a `<queries>` entry for the
 * MAIN/LAUNCHER intent, which makes exactly the launchable apps visible. QUERY_ALL_PACKAGES is
 * deliberately not used.
 */
class InstalledAppsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) : InstalledAppsRepository {

    override suspend fun getLaunchableApps(): List<InstalledApp> = withContext(io) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        queryLauncherActivities(pm, launcherIntent)
            .asSequence()
            .mapNotNull { info -> info.activityInfo?.packageName?.let { it to info.loadLabel(pm).toString() } }
            .filter { (pkg, _) -> pkg != context.packageName }
            .distinctBy { (pkg, _) -> pkg }
            .map { (pkg, label) -> InstalledApp(pkg, label.ifBlank { pkg }) }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun queryLauncherActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            // The flags-object overload only exists on API 33+; this is the supported call below that.
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
}

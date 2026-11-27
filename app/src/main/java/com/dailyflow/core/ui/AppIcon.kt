package com.dailyflow.core.ui

import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object IconCache : LruCache<String, ImageBitmap>(128)

/**
 * Loads an app's launcher icon off the main thread (cached). Falls back to a generic icon when the
 * package is missing, e.g. it was uninstalled after a routine or limit was saved.
 */
@Composable
fun AppIcon(packageName: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val pm = LocalContext.current.packageManager
    val icon by produceState(IconCache.get(packageName), packageName) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                try {
                    pm.getApplicationIcon(packageName).toBitmap(width = 96, height = 96).asImageBitmap()
                        .also { IconCache.put(packageName, it) }
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                }
            }
        }
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = modifier.size(size))
    } else {
        Icon(Icons.Outlined.Android, contentDescription = null, modifier = modifier.size(size))
    }
}

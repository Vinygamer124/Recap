package com.personalrecap.app.core.designsystem

import android.content.Context
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Label + icon resolved at runtime; only names/icons of installed apps, nothing is stored. */
data class AppInfo(val label: String, val icon: ImageBitmap?)

object AppInfoLoader {
    private val cache = LruCache<String, AppInfo>(300)

    suspend fun load(context: Context, packageName: String): AppInfo {
        cache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            val pm = context.applicationContext.packageManager
            val info = try {
                val ai = pm.getApplicationInfo(packageName, 0)
                AppInfo(
                    pm.getApplicationLabel(ai).toString(),
                    pm.getApplicationIcon(ai).toBitmap(96, 96).asImageBitmap(),
                )
            } catch (_: PackageManager.NameNotFoundException) {
                AppInfo(packageName, null) // uninstalled / not visible: show the package id honestly
            } catch (_: Exception) {
                AppInfo(packageName, null)
            }
            cache.put(packageName, info)
            info
        }
    }
}

@Composable
fun rememberAppInfo(packageName: String): AppInfo? {
    val context = LocalContext.current
    val state by produceState<AppInfo?>(null, packageName) { value = AppInfoLoader.load(context, packageName) }
    return state
}

@Composable
fun AppIcon(packageName: String, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val info = rememberAppInfo(packageName)
    val shape = RoundedCornerShape(size / 4)
    val icon = info?.icon
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = modifier.size(size).clip(shape))
    } else {
        Box(
            modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                (info?.label ?: packageName).take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

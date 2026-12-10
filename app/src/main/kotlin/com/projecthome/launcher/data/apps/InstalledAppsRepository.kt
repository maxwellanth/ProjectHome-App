package com.projecthome.launcher.data.apps

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LaunchableApp(
  val label: String,
  val packageName: String,
  val activityName: String,
  val icon: ImageBitmap?
)

class InstalledAppsRepository(
  private val context: Context,
  private val scope: CoroutineScope
) {
  private val _apps = MutableStateFlow<List<LaunchableApp>>(emptyList())
  val apps: StateFlow<List<LaunchableApp>> = _apps.asStateFlow()

  private var receiverRegistered = false

  private val packageReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      refreshApps()
    }
  }

  fun startObserving() {
    if (!receiverRegistered) {
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addAction(Intent.ACTION_PACKAGE_CHANGED)
        addDataScheme("package")
      }
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
          @Suppress("DEPRECATION")
          context.registerReceiver(packageReceiver, filter)
        }
        receiverRegistered = true
      }
    }
    refreshApps()
  }

  fun stopObserving() {
    if (receiverRegistered) {
      runCatching { context.unregisterReceiver(packageReceiver) }
      receiverRegistered = false
    }
  }

  fun refreshApps() {
    scope.launch {
      val loaded = loadInstalledApps()
      _apps.value = loaded
    }
  }

  private suspend fun loadInstalledApps(): List<LaunchableApp> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val selfPackage = context.packageName
    val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }

    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(launcherIntent, 0)
    }

    resolved
      .asSequence()
      .filter { it.activityInfo != null && it.activityInfo.packageName != selfPackage }
      .distinctBy { it.activityInfo.packageName }
      .map { info ->
        val label = info.loadLabel(pm).toString().trim()
          .ifBlank { info.activityInfo.packageName }
        val icon = runCatching { drawableToImageBitmap(info.loadIcon(pm)) }.getOrNull()
        LaunchableApp(
          label = label,
          packageName = info.activityInfo.packageName,
          activityName = info.activityInfo.name,
          icon = icon
        )
      }
      .sortedBy { it.label.lowercase() }
      .toList()
  }

  fun launchApp(app: LaunchableApp): Boolean {
    return runCatching {
      val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName(app.packageName, app.activityName)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
      }
      context.startActivity(intent)
      true
    }.getOrElse {
      runCatching {
        val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (fallback != null) {
          fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          context.startActivity(fallback)
          true
        } else {
          false
        }
      }.getOrDefault(false)
    }
  }

  fun openAppInfo(packageName: String) {
    runCatching {
      val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }

  fun openDefaultHomeSettings() {
    runCatching {
      val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }

  fun pickDefaultFavorites(allApps: List<LaunchableApp>, maxCount: Int = 8): List<LaunchableApp> {
    if (allApps.isEmpty()) return emptyList()
    val preferredKeywords = listOf(
      "phone", "dialer", "messages", "messaging", "chrome", "browser",
      "camera", "calendar", "clock", "photos", "settings", "gmail", "notes"
    )
    val picked = mutableListOf<LaunchableApp>()
    for (kw in preferredKeywords) {
      if (picked.size >= maxCount) break
      val match = allApps.firstOrNull { app ->
        (app.label.lowercase().contains(kw) || app.packageName.lowercase().contains(kw)) &&
          picked.none { it.packageName == app.packageName }
      }
      if (match != null) picked += match
    }
    for (app in allApps) {
      if (picked.size >= maxCount) break
      if (picked.none { it.packageName == app.packageName }) {
        picked += app
      }
    }
    return picked
  }

  private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
    val sizePx = 128
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
      val src = drawable.bitmap
      val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE
      if (!isHardware) {
        return Bitmap.createScaledBitmap(src, sizePx, sizePx, true).asImageBitmap()
      }
    }
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
  }
}

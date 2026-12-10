package com.projecthome.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.projecthome.launcher.data.apps.InstalledAppsRepository
import com.projecthome.launcher.data.local.LauncherPreferences
import com.projecthome.launcher.data.local.ProjectHomeDatabase
import com.projecthome.launcher.data.repository.LocalProjectRepository
import com.projecthome.launcher.data.update.AndroidAppUpdater
import com.projecthome.launcher.domain.model.AgentProviderType
import com.projecthome.launcher.domain.model.LauncherSettings
import com.projecthome.launcher.ui.ProjectHomeController
import com.projecthome.launcher.ui.ProjectHomeRoot
import com.projecthome.launcher.ui.SettingsStore
import com.projecthome.launcher.ui.theme.ProjectHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File

class MainActivity : ComponentActivity() {

  private val homeReturnEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  private lateinit var appsRepository: InstalledAppsRepository
  private lateinit var controller: ProjectHomeController

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    installCrashRecorder()

    runCatching {
      enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
      )
    }

    val crashFile = File(cacheDir, "last_crash.txt")
    val previousCrash = runCatching {
      if (crashFile.exists()) crashFile.readText().take(3500) else null
    }.getOrNull()

    val database = ProjectHomeDatabase.getInstance(applicationContext)
    val projectRepository = LocalProjectRepository(database.projectDao())
    val prefs = LauncherPreferences(applicationContext)
    val settingsStore = object : SettingsStore {
      override val settingsFlow: Flow<LauncherSettings> = prefs.settingsFlow
      override suspend fun setShowHomeFocusPill(enabled: Boolean) = prefs.setShowHomeFocusPill(enabled)
      override suspend fun setMonochromeAppIcons(enabled: Boolean) = prefs.setMonochromeAppIcons(enabled)
      override suspend fun setFocusModeCollapseBacklog(enabled: Boolean) = prefs.setFocusModeCollapseBacklog(enabled)
      override suspend fun markSamplesSeeded() = prefs.markSamplesSeeded()
      override suspend fun hasSeededSamples(): Boolean = prefs.hasSeededSamples()
      override suspend fun saveAgentConfig(
        provider: AgentProviderType,
        baseUrl: String,
        modelName: String,
        newApiKeyOrNull: String?
      ) = prefs.saveAgentConfig(provider, baseUrl, modelName, newApiKeyOrNull)

      override suspend fun getDecryptedApiKey(): String = prefs.getDecryptedApiKey()
      override suspend fun saveUpdateSource(repoSlug: String, directApkUrl: String) =
        prefs.saveUpdateSource(repoSlug, directApkUrl)
    }

    appsRepository = InstalledAppsRepository(applicationContext, lifecycleScope)
    appsRepository.startObserving()

    controller = ProjectHomeController(
      repository = projectRepository,
      settingsStore = settingsStore,
      installedAppsFlow = appsRepository.apps,
      appUpdater = AndroidAppUpdater(applicationContext),
      defaultFavoritePicker = { appsRepository.pickDefaultFavorites(it, 8) }
    )

    setContent {
      ProjectHomeTheme {
        var crashReport by remember { mutableStateOf(previousCrash) }
        val report = crashReport
        if (report != null) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .background(Color(0xFF0E0E0E))
              .statusBarsPadding()
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Text("ProjectHome Crash Diagnostic", color = Color.White, fontSize = 18.sp)
            Text(
              text = report,
              color = Color(0xFFD0D0D0),
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
            )
            Button(
              onClick = {
                runCatching { crashFile.delete() }
                crashReport = null
              },
              modifier = Modifier.fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
            ) {
              Text("Clear & Continue to ProjectHome")
            }
          }
        } else {
          ProjectHomeRoot(
            controller = controller,
            homeReturnEvents = homeReturnEvents,
            onLaunchAppDirectly = { appsRepository.launchApp(it) },
            onOpenAppInfo = { appsRepository.openAppInfo(it) },
            onOpenDefaultHomeSettings = { appsRepository.openDefaultHomeSettings() }
          )
        }
      }
    }
  }

  private fun installCrashRecorder() {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      runCatching {
        File(cacheDir, "last_crash.txt").writeText(
          "Thread: ${thread.name}\n${throwable.stackTraceToString()}"
        )
      }
      previous?.uncaughtException(thread, throwable)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    if (Intent.ACTION_MAIN == intent.action && intent.hasCategory(Intent.CATEGORY_HOME)) {
      homeReturnEvents.tryEmit(Unit)
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    if (::appsRepository.isInitialized) {
      appsRepository.stopObserving()
    }
    if (::controller.isInitialized) {
      controller.dispose()
    }
  }
}

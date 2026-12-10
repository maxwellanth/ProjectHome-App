package com.projecthome.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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

class MainActivity : ComponentActivity() {

  private val homeReturnEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  private lateinit var appsRepository: InstalledAppsRepository
  private lateinit var controller: ProjectHomeController

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    )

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

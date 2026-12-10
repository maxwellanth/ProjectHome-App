package com.projecthome.launcher

import com.projecthome.launcher.data.update.AppReleaseInfo
import com.projecthome.launcher.data.update.AppUpdateState
import com.projecthome.launcher.data.update.AppUpdater
import com.projecthome.launcher.data.update.AppVersionComparator
import com.projecthome.launcher.data.update.GitHubReleaseParser
import com.projecthome.launcher.ui.ProjectHomeController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateManagerTest {

  @Test
  fun semanticVersionComparatorHandlesPrefixAndMultiDigitSegments() {
    assertTrue(AppVersionComparator.isNewer("v1.0.1", "1.0.0"))
    assertTrue(AppVersionComparator.isNewer("v1.10.0", "1.2.9"))
    assertTrue(AppVersionComparator.isNewer("2.0", "1.9.9"))
    assertFalse(AppVersionComparator.isNewer("v1.0.0", "1.0.0"))
    assertFalse(AppVersionComparator.isNewer("v0.9.9", "1.0.0"))
  }

  @Test
  fun parsesGitHubReleaseJsonAndSelectsApkAsset() {
    val payload = """
      {
        "tag_name": "v1.2.0",
        "name": "ProjectHome v1.2.0",
        "body": "Added 1-tap updater & live widgets",
        "assets": [
          {"name": "checksums.txt", "browser_download_url": "https://example.com/checksums.txt", "size": 256},
          {"name": "ProjectHome-v1.2.0.apk", "browser_download_url": "https://example.com/ProjectHome-v1.2.0.apk", "size": 20971520}
        ]
      }
    """.trimIndent()

    val info = GitHubReleaseParser.parseLatestRelease(payload)
    assertNotNull(info)
    assertEquals("v1.2.0", info!!.versionTag)
    assertEquals("ProjectHome-v1.2.0.apk", info.apkFileName)
    assertEquals("https://example.com/ProjectHome-v1.2.0.apk", info.apkDownloadUrl)
    assertEquals(20971520L, info.apkSizeBytes)

    val noApk = """{"tag_name":"v1.2.0","assets":[{"name":"notes.txt","browser_download_url":"https://x/a.txt","size":10}]}"""
    assertNull(GitHubReleaseParser.parseLatestRelease(noApk))
  }

  @Test
  fun controllerChecksDownloadsAndTriggersInstaller() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val repo = FakeProjectRepository()
    val settings = FakeSettingsStore()
    var installedPath: String? = null
    val sampleRelease = AppReleaseInfo(
      versionTag = "v1.1.0",
      title = "v1.1.0",
      releaseNotes = "New monochrome motif",
      apkDownloadUrl = "https://example.com/app.apk",
      apkFileName = "app.apk",
      apkSizeBytes = 1000L
    )

    val fakeUpdater = object : AppUpdater {
      override fun getInstalledVersionName(): String = "1.0.0"
      override suspend fun checkForUpdate(repoSlug: String, directApkUrl: String): AppUpdateState {
        return AppUpdateState.UpdateAvailable(sampleRelease)
      }
      override suspend fun downloadUpdate(release: AppReleaseInfo, onProgress: (Float) -> Unit): AppUpdateState {
        onProgress(0.5f)
        onProgress(1f)
        return AppUpdateState.ReadyToInstall(release, "/cache/updates/projecthome-update.apk", needsInstallPermission = false)
      }
      override fun canRequestPackageInstalls(): Boolean = true
      override fun openInstallPermissionSettings() {}
      override fun launchApkInstaller(apkPath: String): Boolean {
        installedPath = apkPath
        return true
      }
    }

    val controller = ProjectHomeController(
      repository = repo,
      settingsStore = settings,
      installedAppsFlow = MutableStateFlow(emptyList()),
      appUpdater = fakeUpdater,
      dispatcher = dispatcher
    )
    advanceUntilIdle()

    controller.saveUpdateSource("max/ProjectHome", "")
    advanceUntilIdle()
    assertEquals("max/ProjectHome", controller.uiState.value.settings.updateRepoSlug)

    controller.checkForUpdates()
    advanceUntilIdle()
    val available = controller.uiState.value.updateState as AppUpdateState.UpdateAvailable
    assertEquals("v1.1.0", available.release.versionTag)

    controller.downloadAndInstallUpdate(available.release)
    advanceUntilIdle()
    assertTrue(controller.uiState.value.updateState is AppUpdateState.ReadyToInstall)
    assertEquals("/cache/updates/projecthome-update.apk", installedPath)

    controller.dispose()
  }
}

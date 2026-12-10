package com.projecthome.launcher.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
  val versionTag: String,
  val title: String,
  val releaseNotes: String,
  val apkDownloadUrl: String,
  val apkFileName: String,
  val apkSizeBytes: Long
)

sealed class AppUpdateState {
  data object Idle : AppUpdateState()
  data object Checking : AppUpdateState()
  data class UpToDate(val currentVersion: String) : AppUpdateState()
  data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateState()
  data class Downloading(val release: AppReleaseInfo, val progress: Float) : AppUpdateState()
  data class ReadyToInstall(val release: AppReleaseInfo, val apkPath: String, val needsInstallPermission: Boolean) : AppUpdateState()
  data class Error(val message: String) : AppUpdateState()
}

/**
 * Pure semantic version comparator (JVM-testable).
 */
object AppVersionComparator {

  fun isNewer(candidateTag: String, currentVersion: String): Boolean {
    val candidate = parseParts(candidateTag)
    val current = parseParts(currentVersion)
    if (candidate.isEmpty()) return false
    if (current.isEmpty()) return true
    val maxLen = maxOf(candidate.size, current.size)
    for (i in 0 until maxLen) {
      val a = candidate.getOrElse(i) { 0 }
      val b = current.getOrElse(i) { 0 }
      if (a != b) return a > b
    }
    return false
  }

  private fun parseParts(raw: String): List<Int> {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
    if (cleaned.isBlank()) return emptyList()
    return cleaned.split(".").mapNotNull { part ->
      part.takeWhile { it.isDigit() }.toIntOrNull()
    }
  }
}

/**
 * Pure GitHub Releases API JSON parser (JVM-testable).
 */
object GitHubReleaseParser {
  private val json = Json { ignoreUnknownKeys = true }

  fun parseLatestRelease(rawJson: String): AppReleaseInfo? {
    val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
    val tag = (root["tag_name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    if (tag.isBlank()) return null
    val title = (root["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { tag }
    val body = (root["body"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    val assets = root["assets"]?.jsonArray ?: return null

    val apkAsset = assets.mapNotNull { el ->
      val obj = el.jsonObject
      val name = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
      val url = (obj["browser_download_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
      val size = (obj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
      if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
        Triple(name, url, size)
      } else {
        null
      }
    }.firstOrNull() ?: return null

    return AppReleaseInfo(
      versionTag = tag,
      title = title,
      releaseNotes = body,
      apkDownloadUrl = apkAsset.second,
      apkFileName = apkAsset.first,
      apkSizeBytes = apkAsset.third
    )
  }
}

interface AppUpdater {
  fun getInstalledVersionName(): String
  suspend fun checkForUpdate(repoSlug: String, directApkUrl: String): AppUpdateState
  suspend fun downloadUpdate(release: AppReleaseInfo, onProgress: (Float) -> Unit): AppUpdateState
  fun canRequestPackageInstalls(): Boolean
  fun openInstallPermissionSettings()
  fun launchApkInstaller(apkPath: String): Boolean
}

class AndroidAppUpdater(private val context: Context) : AppUpdater {

  override fun getInstalledVersionName(): String {
    return runCatching {
      val info = context.packageManager.getPackageInfo(context.packageName, 0)
      info.versionName?.ifBlank { "1.0.0" } ?: "1.0.0"
    }.getOrDefault("1.0.0")
  }

  override suspend fun checkForUpdate(repoSlug: String, directApkUrl: String): AppUpdateState =
    withContext(Dispatchers.IO) {
      val currentVersion = getInstalledVersionName()
      val cleanDirect = directApkUrl.trim()
      val cleanRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')

      // Mode 1: Direct APK URL (instant pull from local LAN server, Tailscale, or direct host)
      if (cleanDirect.isNotBlank()) {
        if (!cleanDirect.startsWith("http://") && !cleanDirect.startsWith("https://")) {
          return@withContext AppUpdateState.Error("Direct APK URL must start with http:// or https://")
        }
        val fileName = cleanDirect.substringAfterLast("/").substringBefore("?").ifBlank { "ProjectHome-update.apk" }
        return@withContext AppUpdateState.UpdateAvailable(
          AppReleaseInfo(
            versionTag = "Direct Build",
            title = "Direct APK Update",
            releaseNotes = "Ready to download directly from $cleanDirect",
            apkDownloadUrl = cleanDirect,
            apkFileName = fileName,
            apkSizeBytes = 0L
          )
        )
      }

      // Mode 2: GitHub Releases API (owner/repo)
      if (cleanRepo.isBlank() || !cleanRepo.contains("/")) {
        return@withContext AppUpdateState.Error(
          "Set your GitHub repo (owner/repo) or a Direct APK URL in Settings → App Updates."
        )
      }

      try {
        val endpoint = "https://api.github.com/repos/$cleanRepo/releases/latest"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 15_000
          readTimeout = 20_000
          setRequestProperty("Accept", "application/vnd.github+json")
          setRequestProperty("User-Agent", "ProjectHome-Launcher/$currentVersion")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText) }.orEmpty()
        conn.disconnect()

        if (code == 404) {
          return@withContext AppUpdateState.Error("No GitHub Release found yet for $cleanRepo. Publish a release with an .apk asset first.")
        }
        if (code !in 200..299) {
          return@withContext AppUpdateState.Error("Update check failed (HTTP $code).")
        }

        val release = GitHubReleaseParser.parseLatestRelease(body)
          ?: return@withContext AppUpdateState.Error("Latest GitHub release has no .apk asset attached.")

        if (AppVersionComparator.isNewer(release.versionTag, currentVersion)) {
          AppUpdateState.UpdateAvailable(release)
        } else {
          AppUpdateState.UpToDate(currentVersion)
        }
      } catch (e: Exception) {
        AppUpdateState.Error("Update check failed: ${e.message ?: "Network error"}")
      }
    }

  override suspend fun downloadUpdate(
    release: AppReleaseInfo,
    onProgress: (Float) -> Unit
  ): AppUpdateState = withContext(Dispatchers.IO) {
    try {
      val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
      val targetFile = File(updatesDir, "projecthome-update.apk")
      if (targetFile.exists()) targetFile.delete()

      val conn = openFollowingRedirects(release.apkDownloadUrl)
      val code = conn.responseCode
      if (code !in 200..299) {
        conn.disconnect()
        return@withContext AppUpdateState.Error("Download failed (HTTP $code).")
      }

      val totalBytes = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
      var downloaded = 0L
      BufferedInputStream(conn.inputStream).use { input ->
        FileOutputStream(targetFile).use { output ->
          val buffer = ByteArray(16 * 1024)
          while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            downloaded += read
            if (totalBytes > 0L) {
              onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
            }
          }
          output.flush()
        }
      }
      conn.disconnect()
      onProgress(1f)

      val needsPerm = !canRequestPackageInstalls()
      AppUpdateState.ReadyToInstall(
        release = release,
        apkPath = targetFile.absolutePath,
        needsInstallPermission = needsPerm
      )
    } catch (e: Exception) {
      AppUpdateState.Error("Download failed: ${e.message ?: "Network error"}")
    }
  }

  override fun canRequestPackageInstalls(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      context.packageManager.canRequestPackageInstalls()
    } else {
      true
    }
  }

  override fun openInstallPermissionSettings() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      runCatching {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
          data = Uri.parse("package:${context.packageName}")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
      }
    }
  }

  override fun launchApkInstaller(apkPath: String): Boolean {
    val file = File(apkPath)
    if (!file.exists()) return false
    return runCatching {
      val contentUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
      )
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  private fun openFollowingRedirects(urlString: String, maxRedirects: Int = 5): HttpURLConnection {
    var currentUrl = urlString
    repeat(maxRedirects) {
      val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 20_000
        readTimeout = 60_000
        setRequestProperty("User-Agent", "ProjectHome-Launcher")
      }
      val code = conn.responseCode
      if (code in listOf(301, 302, 303, 307, 308)) {
        val next = conn.getHeaderField("Location")
        conn.disconnect()
        if (next.isNullOrBlank()) throw IllegalStateException("Redirect missing Location header")
        currentUrl = next
      } else {
        return conn
      }
    }
    throw IllegalStateException("Too many redirects downloading APK")
  }
}

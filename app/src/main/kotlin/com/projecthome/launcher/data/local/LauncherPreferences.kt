package com.projecthome.launcher.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.projecthome.launcher.domain.model.AgentProviderConfig
import com.projecthome.launcher.domain.model.AgentProviderType
import com.projecthome.launcher.domain.model.LauncherSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "projecthome_prefs"
)

class LauncherPreferences(private val context: Context) {

  private object Keys {
    val SHOW_HOME_FOCUS_PILL = booleanPreferencesKey("show_home_focus_pill")
    val MONOCHROME_APP_ICONS = booleanPreferencesKey("monochrome_app_icons")
    val FOCUS_MODE_COLLAPSE_BACKLOG = booleanPreferencesKey("focus_mode_collapse_backlog")
    val HAS_SEEDED_SAMPLES = booleanPreferencesKey("has_seeded_samples")
    val AGENT_PROVIDER = stringPreferencesKey("agent_provider")
    val AGENT_BASE_URL = stringPreferencesKey("agent_base_url")
    val AGENT_MODEL_NAME = stringPreferencesKey("agent_model_name")
    val AGENT_API_KEY_ENC = stringPreferencesKey("agent_api_key_enc")
    val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
    val UPDATE_DIRECT_APK_URL = stringPreferencesKey("update_direct_apk_url")
  }

  val settingsFlow: Flow<LauncherSettings> = context.launcherDataStore.data.map { prefs ->
    val providerName = prefs[Keys.AGENT_PROVIDER] ?: AgentProviderType.OFFLINE_LOCAL.name
    val provider = runCatching { AgentProviderType.valueOf(providerName) }
      .getOrDefault(AgentProviderType.OFFLINE_LOCAL)
    val defaultModel = when (provider) {
      AgentProviderType.GEMINI -> "gemini-2.5-flash"
      AgentProviderType.OPENAI_COMPATIBLE -> "gpt-4o-mini"
      AgentProviderType.OFFLINE_LOCAL -> "local-command-v1"
    }
    LauncherSettings(
      showHomeFocusPill = prefs[Keys.SHOW_HOME_FOCUS_PILL] ?: true,
      monochromeAppIcons = prefs[Keys.MONOCHROME_APP_ICONS] ?: true,
      focusModeCollapseBacklog = prefs[Keys.FOCUS_MODE_COLLAPSE_BACKLOG] ?: true,
      hasSeededSamples = prefs[Keys.HAS_SEEDED_SAMPLES] ?: false,
      agentConfig = AgentProviderConfig(
        provider = provider,
        baseUrl = prefs[Keys.AGENT_BASE_URL] ?: "https://api.openai.com/v1",
        modelName = prefs[Keys.AGENT_MODEL_NAME] ?: defaultModel,
        hasApiKey = !prefs[Keys.AGENT_API_KEY_ENC].isNullOrBlank()
      ),
      updateRepoSlug = prefs[Keys.UPDATE_REPO_SLUG] ?: LauncherSettings.DEFAULT_UPDATE_REPO_SLUG,
      updateDirectApkUrl = prefs[Keys.UPDATE_DIRECT_APK_URL].orEmpty()
    )
  }

  suspend fun setShowHomeFocusPill(enabled: Boolean) {
    context.launcherDataStore.edit { it[Keys.SHOW_HOME_FOCUS_PILL] = enabled }
  }

  suspend fun setMonochromeAppIcons(enabled: Boolean) {
    context.launcherDataStore.edit { it[Keys.MONOCHROME_APP_ICONS] = enabled }
  }

  suspend fun setFocusModeCollapseBacklog(enabled: Boolean) {
    context.launcherDataStore.edit { it[Keys.FOCUS_MODE_COLLAPSE_BACKLOG] = enabled }
  }

  suspend fun markSamplesSeeded() {
    context.launcherDataStore.edit { it[Keys.HAS_SEEDED_SAMPLES] = true }
  }

  suspend fun hasSeededSamples(): Boolean {
    return context.launcherDataStore.data.first()[Keys.HAS_SEEDED_SAMPLES] ?: false
  }

  suspend fun saveAgentConfig(
    provider: AgentProviderType,
    baseUrl: String,
    modelName: String,
    newApiKeyOrNull: String?
  ) {
    context.launcherDataStore.edit { prefs ->
      prefs[Keys.AGENT_PROVIDER] = provider.name
      prefs[Keys.AGENT_BASE_URL] = baseUrl.trim().ifBlank { "https://api.openai.com/v1" }
      prefs[Keys.AGENT_MODEL_NAME] = modelName.trim().ifBlank {
        when (provider) {
          AgentProviderType.GEMINI -> "gemini-2.5-flash"
          AgentProviderType.OPENAI_COMPATIBLE -> "gpt-4o-mini"
          AgentProviderType.OFFLINE_LOCAL -> "local-command-v1"
        }
      }
      if (newApiKeyOrNull != null) {
        if (newApiKeyOrNull.isBlank()) {
          prefs.remove(Keys.AGENT_API_KEY_ENC)
        } else {
          prefs[Keys.AGENT_API_KEY_ENC] = KeystoreSecretStore.encrypt(newApiKeyOrNull.trim())
        }
      }
    }
  }

  suspend fun getDecryptedApiKey(): String {
    val enc = context.launcherDataStore.data.first()[Keys.AGENT_API_KEY_ENC].orEmpty()
    return KeystoreSecretStore.decrypt(enc)
  }

  suspend fun saveUpdateSource(repoSlug: String, directApkUrl: String) {
    context.launcherDataStore.edit { prefs ->
      prefs[Keys.UPDATE_REPO_SLUG] = repoSlug.trim()
      prefs[Keys.UPDATE_DIRECT_APK_URL] = directApkUrl.trim()
    }
  }
}

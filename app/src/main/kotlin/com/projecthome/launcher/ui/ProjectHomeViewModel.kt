package com.projecthome.launcher.ui

import com.projecthome.launcher.agent.AgentLlmClient
import com.projecthome.launcher.agent.AgentOrchestrator
import com.projecthome.launcher.agent.AgentRunStatus
import com.projecthome.launcher.agent.GeminiLlmClient
import com.projecthome.launcher.agent.LocalFallbackAgent
import com.projecthome.launcher.agent.OpenAiCompatibleLlmClient
import com.projecthome.launcher.data.apps.LaunchableApp
import com.projecthome.launcher.data.repository.ProjectRepository
import com.projecthome.launcher.data.update.AppReleaseInfo
import com.projecthome.launcher.data.update.AppUpdateState
import com.projecthome.launcher.data.update.AppUpdater
import com.projecthome.launcher.domain.FocusCoachEngine
import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.AgentActionChip
import com.projecthome.launcher.domain.model.AgentChatMessage
import com.projecthome.launcher.domain.model.AgentProviderType
import com.projecthome.launcher.domain.model.LauncherSettings
import com.projecthome.launcher.domain.model.PendingConfirmation
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.PortfolioSummary
import com.projecthome.launcher.domain.model.ProductivityRecommendation
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectProgressSummary
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.SprintTimerState
import com.projecthome.launcher.domain.model.WorkItemStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class ProjectHomeUiState(
  val projects: List<Project> = emptyList(),
  val projectSummaries: Map<Long, ProjectProgressSummary> = emptyMap(),
  val projectRecommendations: Map<Long, ProductivityRecommendation> = emptyMap(),
  val portfolioSummary: PortfolioSummary = PortfolioSummary(0f, 0, 0, 0, null, null),
  val portfolioRecommendation: ProductivityRecommendation? = null,
  val settings: LauncherSettings = LauncherSettings(),
  val allApps: List<LaunchableApp> = emptyList(),
  val pinnedApps: List<LaunchableApp> = emptyList(),
  val pinnedPackages: Set<String> = emptySet(),
  val frictionPackages: Set<String> = emptySet(),
  val sprintTimer: SprintTimerState? = null,
  val agentMessages: List<AgentChatMessage> = emptyList(),
  val agentStatus: AgentRunStatus = AgentRunStatus(),
  val installedVersionName: String = "1.0.0",
  val updateState: AppUpdateState = AppUpdateState.Idle
)

interface SettingsStore {
  val settingsFlow: Flow<LauncherSettings>
  suspend fun setShowHomeFocusPill(enabled: Boolean)
  suspend fun setMonochromeAppIcons(enabled: Boolean)
  suspend fun setFocusModeCollapseBacklog(enabled: Boolean)
  suspend fun markSamplesSeeded()
  suspend fun hasSeededSamples(): Boolean
  suspend fun saveAgentConfig(
    provider: AgentProviderType,
    baseUrl: String,
    modelName: String,
    newApiKeyOrNull: String?
  )
  suspend fun getDecryptedApiKey(): String
  suspend fun saveUpdateSource(repoSlug: String, directApkUrl: String)
}

class ProjectHomeController(
  private val repository: ProjectRepository,
  private val settingsStore: SettingsStore,
  private val installedAppsFlow: StateFlow<List<LaunchableApp>>,
  private val appUpdater: AppUpdater? = null,
  private val defaultFavoritePicker: (List<LaunchableApp>) -> List<LaunchableApp> = { it.take(8) },
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
  private val hourProvider: () -> Int = { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) },
  dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {
  private val errorHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
  private val scope = CoroutineScope(SupervisorJob() + dispatcher + errorHandler)
  private val orchestrator = AgentOrchestrator(repository)
  private val sprintTimerFlow = MutableStateFlow<SprintTimerState?>(null)
  private val updateStateFlow = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
  private var sprintJob: Job? = null

  private val baseProjectsFlow = combine(
    repository.observeProjects(),
    settingsStore.settingsFlow,
    repository.observeAgentMessages(),
    orchestrator.status,
    sprintTimerFlow
  ) { projects, settings, messages, status, sprint ->
    ProjectStateBundle(projects, settings, messages, status, sprint)
  }

  private val appsBundleFlow = combine(
    installedAppsFlow,
    repository.observePinnedAppPackages(),
    repository.observeFrictionAppPackages(),
    updateStateFlow
  ) { allApps, pinnedOrder, frictionSet, updateState ->
    AppStateBundle(allApps, pinnedOrder, frictionSet, updateState)
  }

  val uiState: StateFlow<ProjectHomeUiState> = combine(
    baseProjectsFlow,
    appsBundleFlow
  ) { projectBundle, appBundle ->
    val now = nowProvider()
    val hour = hourProvider()
    val summaries = projectBundle.projects.associate { it.id to ProgressCalculator.summarizeProject(it) }
    val perProjectRecs = projectBundle.projects.associate {
      it.id to FocusCoachEngine.recommendForProject(it, now, hour)
    }
    val portfolioSummary = ProgressCalculator.summarizePortfolio(projectBundle.projects)
    val portfolioRec = FocusCoachEngine.recommendForPortfolio(projectBundle.projects, now, hour)

    val appMap = appBundle.allApps.associateBy { it.packageName }
    val pinnedApps = appBundle.pinnedOrder.mapNotNull { appMap[it] }

    ProjectHomeUiState(
      projects = projectBundle.projects,
      projectSummaries = summaries,
      projectRecommendations = perProjectRecs,
      portfolioSummary = portfolioSummary,
      portfolioRecommendation = portfolioRec,
      settings = projectBundle.settings,
      allApps = appBundle.allApps,
      pinnedApps = pinnedApps,
      pinnedPackages = appBundle.pinnedOrder.toSet(),
      frictionPackages = appBundle.frictionSet,
      sprintTimer = projectBundle.sprint,
      agentMessages = projectBundle.messages,
      agentStatus = projectBundle.status,
      installedVersionName = appUpdater?.getInstalledVersionName() ?: "1.0.0",
      updateState = appBundle.updateState
    )
  }.stateIn(
    scope = scope,
    started = SharingStarted.Eagerly,
    initialValue = ProjectHomeUiState(installedVersionName = appUpdater?.getInstalledVersionName() ?: "1.0.0")
  )

  init {
    scope.launch {
      if (!settingsStore.hasSeededSamples()) {
        repository.seedSampleProjects(force = false)
        settingsStore.markSamplesSeeded()
      }
    }
    scope.launch {
      installedAppsFlow.collect { apps ->
        if (apps.isNotEmpty() && repository.getPinnedAppCount() == 0) {
          defaultFavoritePicker(apps).forEach { app ->
            repository.pinApp(app.packageName, app.activityName)
          }
        }
      }
    }
  }

  // --- Project, Phase, Task & Roadblock Mutations ---

  fun createProject(
    name: String,
    tagline: String,
    themeConfig: ProjectThemeConfig,
    starterPhases: List<String>
  ) {
    if (name.isBlank()) return
    scope.launch {
      repository.createProject(name, tagline, themeConfig, starterPhases)
    }
  }

  fun updateProjectMeta(projectId: Long, name: String, tagline: String) {
    scope.launch { repository.updateProjectMeta(projectId, name, tagline) }
  }

  fun updateProjectTheme(projectId: Long, themeConfig: ProjectThemeConfig) {
    scope.launch { repository.updateProjectTheme(projectId, themeConfig) }
  }

  fun deleteProject(projectId: Long) {
    scope.launch { repository.deleteProject(projectId) }
  }

  fun clearSampleProjects() {
    scope.launch { repository.deleteSampleProjects() }
  }

  fun restoreSampleProjects() {
    scope.launch {
      repository.deleteSampleProjects()
      repository.seedSampleProjects(force = true)
    }
  }

  fun addPhase(projectId: Long, name: String, status: PhaseStatus = PhaseStatus.NOT_STARTED) {
    if (name.isBlank()) return
    scope.launch { repository.addPhase(projectId, name, status) }
  }

  fun cyclePhaseStatus(phaseId: Long, current: PhaseStatus) {
    scope.launch { repository.updatePhaseStatus(phaseId, current.next()) }
  }

  fun setPhaseStatus(phaseId: Long, status: PhaseStatus) {
    scope.launch { repository.updatePhaseStatus(phaseId, status) }
  }

  fun addTask(
    projectId: Long,
    title: String,
    phaseId: Long? = null,
    status: WorkItemStatus = WorkItemStatus.TODO,
    isNextAction: Boolean = false
  ) {
    if (title.isBlank()) return
    scope.launch { repository.addTask(projectId, title, phaseId, status, isNextAction) }
  }

  fun cycleTaskStatus(taskId: Long, current: WorkItemStatus) {
    scope.launch { repository.updateTaskStatus(taskId, current.next()) }
  }

  fun setTaskStatus(taskId: Long, status: WorkItemStatus) {
    scope.launch { repository.updateTaskStatus(taskId, status) }
  }

  fun toggleTaskById(taskId: Long) {
    scope.launch {
      val task = uiState.value.projects.flatMap { it.tasks }.firstOrNull { it.id == taskId } ?: return@launch
      repository.updateTaskStatus(taskId, task.status.next())
    }
  }

  fun pinNextAction(projectId: Long, taskId: Long) {
    scope.launch { repository.setNextAction(projectId, taskId) }
  }

  fun trimWipToSingleTask(keepTaskId: Long) {
    scope.launch { repository.trimWipToSingleTask(keepTaskId) }
  }

  fun deleteTask(taskId: Long) {
    scope.launch { repository.deleteTask(taskId) }
  }

  fun addRoadblock(
    projectId: Long,
    title: String,
    unblockNote: String = "",
    severity: RoadblockSeverity = RoadblockSeverity.HIGH,
    phaseId: Long? = null
  ) {
    if (title.isBlank()) return
    scope.launch { repository.addRoadblock(projectId, title, unblockNote, severity, phaseId) }
  }

  fun resolveRoadblock(roadblockId: Long, resolved: Boolean = true) {
    scope.launch { repository.setRoadblockResolved(roadblockId, resolved) }
  }

  fun deleteRoadblock(roadblockId: Long) {
    scope.launch { repository.deleteRoadblock(roadblockId) }
  }

  // --- Live Coded Widgets ---

  fun updateWidgetCode(widgetId: Long, title: String, htmlCode: String, heightDp: Int) {
    scope.launch {
      repository.updateCustomWidget(widgetId = widgetId, title = title, htmlCode = htmlCode, heightDp = heightDp)
    }
  }

  fun rollbackWidget(widgetId: Long) {
    scope.launch { repository.rollbackCustomWidget(widgetId) }
  }

  fun saveWidgetState(widgetId: Long, stateJson: String) {
    scope.launch { repository.saveWidgetStateJson(widgetId, stateJson) }
  }

  fun deleteWidget(widgetId: Long) {
    scope.launch { repository.deleteCustomWidget(widgetId) }
  }

  // --- Micro-Sprint Timer (ADHD Focus) ---

  fun startSprint(projectId: Long, projectName: String, taskTitle: String, minutes: Int) {
    sprintJob?.cancel()
    val total = (minutes.coerceIn(1, 90)) * 60
    sprintTimerFlow.value = SprintTimerState(
      projectId = projectId,
      projectName = projectName,
      taskTitle = taskTitle,
      totalSeconds = total,
      remainingSeconds = total,
      isRunning = true
    )
    launchSprintTickLoop()
  }

  fun toggleSprintPause() {
    val current = sprintTimerFlow.value ?: return
    if (current.isRunning) {
      sprintJob?.cancel()
      sprintTimerFlow.value = current.copy(isRunning = false)
    } else if (current.remainingSeconds > 0) {
      sprintTimerFlow.value = current.copy(isRunning = true)
      launchSprintTickLoop()
    }
  }

  fun stopSprint() {
    sprintJob?.cancel()
    sprintTimerFlow.value = null
  }

  private fun launchSprintTickLoop() {
    sprintJob?.cancel()
    sprintJob = scope.launch {
      while (true) {
        delay(1_000L)
        val cur = sprintTimerFlow.value ?: break
        if (!cur.isRunning) break
        if (cur.remainingSeconds <= 1) {
          sprintTimerFlow.value = cur.copy(remainingSeconds = 0, isRunning = false)
          break
        } else {
          sprintTimerFlow.value = cur.copy(remainingSeconds = cur.remainingSeconds - 1)
        }
      }
    }
  }

  // --- Launcher Apps & ADHD Friction Gate ---

  fun togglePinApp(app: LaunchableApp) {
    scope.launch {
      if (uiState.value.pinnedPackages.contains(app.packageName)) {
        repository.unpinApp(app.packageName)
      } else {
        repository.pinApp(app.packageName, app.activityName)
      }
    }
  }

  fun toggleFrictionApp(packageName: String) {
    scope.launch {
      val currentlyFlagged = uiState.value.frictionPackages.contains(packageName)
      repository.setFrictionApp(packageName, !currentlyFlagged)
    }
  }

  // --- Settings ---

  fun setShowHomeFocusPill(enabled: Boolean) {
    scope.launch { settingsStore.setShowHomeFocusPill(enabled) }
  }

  fun setMonochromeAppIcons(enabled: Boolean) {
    scope.launch { settingsStore.setMonochromeAppIcons(enabled) }
  }

  fun setFocusModeCollapseBacklog(enabled: Boolean) {
    scope.launch { settingsStore.setFocusModeCollapseBacklog(enabled) }
  }

  fun saveAgentSettings(
    provider: AgentProviderType,
    baseUrl: String,
    modelName: String,
    newApiKeyOrNull: String?
  ) {
    scope.launch { settingsStore.saveAgentConfig(provider, baseUrl, modelName, newApiKeyOrNull) }
  }

  // --- Built-in Live Agent ---

  fun sendAgentPrompt(prompt: String, activeProjectId: Long?) {
    scope.launch {
      val client = buildLlmClient()
      orchestrator.sendPrompt(prompt, activeProjectId, client)
    }
  }

  fun undoAgentChip(chip: AgentActionChip, activeProjectId: Long?) {
    scope.launch { orchestrator.undoChip(chip, activeProjectId) }
  }

  fun confirmAgentAction(messageId: Long, confirmation: PendingConfirmation, activeProjectId: Long?) {
    scope.launch { orchestrator.confirmPendingAction(messageId, confirmation, activeProjectId) }
  }

  fun cancelAgentAction(messageId: Long, activeProjectId: Long?) {
    scope.launch { orchestrator.cancelPendingAction(messageId, activeProjectId) }
  }

  fun clearAgentChat() {
    scope.launch { repository.clearAgentMessages() }
  }

  private suspend fun buildLlmClient(): AgentLlmClient {
    val cfg = uiState.value.settings.agentConfig
    val apiKey = settingsStore.getDecryptedApiKey()
    return when (cfg.provider) {
      AgentProviderType.GEMINI -> {
        if (apiKey.isBlank()) LocalFallbackAgent() else GeminiLlmClient(apiKey, cfg.modelName)
      }
      AgentProviderType.OPENAI_COMPATIBLE -> {
        if (apiKey.isBlank() && cfg.baseUrl.contains("api.openai.com")) {
          LocalFallbackAgent()
        } else {
          OpenAiCompatibleLlmClient(cfg.baseUrl, apiKey, cfg.modelName)
        }
      }
      AgentProviderType.OFFLINE_LOCAL -> LocalFallbackAgent()
    }
  }

  // --- In-App Self-Updater ---

  fun saveUpdateSource(repoSlug: String, directApkUrl: String) {
    scope.launch {
      settingsStore.saveUpdateSource(repoSlug, directApkUrl)
      updateStateFlow.value = AppUpdateState.Idle
    }
  }

  fun checkForUpdates() {
    val updater = appUpdater ?: run {
      updateStateFlow.value = AppUpdateState.Error("Updater unavailable in this build.")
      return
    }
    scope.launch {
      updateStateFlow.value = AppUpdateState.Checking
      val settings = uiState.value.settings
      updateStateFlow.value = updater.checkForUpdate(
        repoSlug = settings.updateRepoSlug,
        directApkUrl = settings.updateDirectApkUrl
      )
    }
  }

  fun downloadAndInstallUpdate(release: AppReleaseInfo) {
    val updater = appUpdater ?: return
    scope.launch {
      updateStateFlow.value = AppUpdateState.Downloading(release, 0f)
      val result = updater.downloadUpdate(release) { progress ->
        updateStateFlow.value = AppUpdateState.Downloading(release, progress)
      }
      updateStateFlow.value = result
      if (result is AppUpdateState.ReadyToInstall && !result.needsInstallPermission) {
        updater.launchApkInstaller(result.apkPath)
      }
    }
  }

  fun installPendingUpdate() {
    val updater = appUpdater ?: return
    val current = updateStateFlow.value as? AppUpdateState.ReadyToInstall ?: return
    if (!updater.canRequestPackageInstalls()) {
      updater.openInstallPermissionSettings()
      updateStateFlow.value = current.copy(needsInstallPermission = true)
    } else {
      updateStateFlow.value = current.copy(needsInstallPermission = false)
      val launched = updater.launchApkInstaller(current.apkPath)
      if (!launched) {
        updateStateFlow.value = AppUpdateState.Error("Could not launch Android package installer.")
      }
    }
  }

  fun dismissUpdateState() {
    updateStateFlow.value = AppUpdateState.Idle
  }

  fun dispose() {
    sprintJob?.cancel()
    scope.cancel()
  }

  private data class ProjectStateBundle(
    val projects: List<Project>,
    val settings: LauncherSettings,
    val messages: List<AgentChatMessage>,
    val status: AgentRunStatus,
    val sprint: SprintTimerState?
  )

  private data class AppStateBundle(
    val allApps: List<LaunchableApp>,
    val pinnedOrder: List<String>,
    val frictionSet: Set<String>,
    val updateState: AppUpdateState
  )
}

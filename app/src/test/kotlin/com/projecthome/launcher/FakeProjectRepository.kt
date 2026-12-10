package com.projecthome.launcher

import com.projecthome.launcher.data.repository.ProjectRepository
import com.projecthome.launcher.domain.model.AgentActionChip
import com.projecthome.launcher.domain.model.AgentChatMessage
import com.projecthome.launcher.domain.model.AgentProviderConfig
import com.projecthome.launcher.domain.model.AgentProviderType
import com.projecthome.launcher.domain.model.AgentRole
import com.projecthome.launcher.domain.model.CustomWidget
import com.projecthome.launcher.domain.model.LauncherSettings
import com.projecthome.launcher.domain.model.PendingConfirmation
import com.projecthome.launcher.domain.model.Phase
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.Roadblock
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.WorkItem
import com.projecthome.launcher.domain.model.WorkItemStatus
import com.projecthome.launcher.ui.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class FakeProjectRepository : ProjectRepository {
  private val idGen = AtomicLong(1L)
  private val projectsFlow = MutableStateFlow<List<Project>>(emptyList())
  private val messagesFlow = MutableStateFlow<List<AgentChatMessage>>(emptyList())
  private val pinnedFlow = MutableStateFlow<List<String>>(emptyList())
  private val frictionFlow = MutableStateFlow<Set<String>>(emptySet())

  override fun observeProjects(): Flow<List<Project>> = projectsFlow.asStateFlow()
  override suspend fun getProjectsOnce(): List<Project> = projectsFlow.value
  override suspend fun getProjectById(projectId: Long): Project? = projectsFlow.value.firstOrNull { it.id == projectId }

  override suspend fun createProject(
    name: String,
    tagline: String,
    themeConfig: ProjectThemeConfig,
    starterPhases: List<String>,
    isSample: Boolean,
    updatedAt: Long
  ): Long {
    val pid = idGen.getAndIncrement()
    val phases = starterPhases.mapIndexed { idx, pName ->
      Phase(
        id = idGen.getAndIncrement(),
        projectId = pid,
        name = pName,
        orderIndex = idx,
        status = if (idx == 0) PhaseStatus.IN_PROGRESS else PhaseStatus.NOT_STARTED
      )
    }
    val project = Project(
      id = pid,
      name = name,
      tagline = tagline,
      sortOrder = projectsFlow.value.size,
      themeConfig = themeConfig,
      isSample = isSample,
      updatedAt = updatedAt,
      phases = phases
    )
    projectsFlow.update { it + project }
    return pid
  }

  override suspend fun updateProjectMeta(projectId: Long, name: String, tagline: String) {
    mutateProject(projectId) { it.copy(name = name, tagline = tagline) }
  }

  override suspend fun updateProjectTheme(projectId: Long, themeConfig: ProjectThemeConfig) {
    mutateProject(projectId) { it.copy(themeConfig = themeConfig) }
  }

  override suspend fun deleteProject(projectId: Long) {
    projectsFlow.update { list -> list.filterNot { it.id == projectId } }
  }

  override suspend fun deleteSampleProjects() {
    projectsFlow.update { list -> list.filterNot { it.isSample } }
  }

  override suspend fun seedSampleProjects(force: Boolean) {
    if (!force && projectsFlow.value.isNotEmpty()) return
    createProject("Sample A", "Demo", isSample = true)
  }

  override suspend fun addPhase(projectId: Long, name: String, status: PhaseStatus): Long {
    val id = idGen.getAndIncrement()
    mutateProject(projectId) { p ->
      p.copy(phases = p.phases + Phase(id, projectId, name, p.phases.size, status))
    }
    return id
  }

  override suspend fun updatePhaseStatus(phaseId: Long, status: PhaseStatus) {
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(phases = p.phases.map { if (it.id == phaseId) it.copy(status = status) else it })
      }
    }
  }

  override suspend fun deletePhase(phaseId: Long) {
    projectsFlow.update { list ->
      list.map { p -> p.copy(phases = p.phases.filterNot { it.id == phaseId }) }
    }
  }

  override suspend fun addTask(
    projectId: Long,
    title: String,
    phaseId: Long?,
    status: WorkItemStatus,
    isNextAction: Boolean
  ): Long {
    val id = idGen.getAndIncrement()
    mutateProject(projectId) { p ->
      val cleared = if (isNextAction) p.tasks.map { it.copy(isNextAction = false) } else p.tasks
      p.copy(tasks = cleared + WorkItem(id, projectId, phaseId, title, status, isNextAction, cleared.size))
    }
    return id
  }

  override suspend fun updateTaskStatus(taskId: Long, status: WorkItemStatus) {
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(tasks = p.tasks.map { if (it.id == taskId) it.copy(status = status) else it })
      }
    }
  }

  override suspend fun setNextAction(projectId: Long, taskId: Long) {
    mutateProject(projectId) { p ->
      p.copy(tasks = p.tasks.map { it.copy(isNextAction = it.id == taskId) })
    }
  }

  override suspend fun trimWipToSingleTask(keepTaskId: Long): Int {
    var demoted = 0
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(
          tasks = p.tasks.map { t ->
            if (t.status == WorkItemStatus.IN_PROGRESS && t.id != keepTaskId) {
              demoted++
              t.copy(status = WorkItemStatus.TODO)
            } else if (t.id == keepTaskId) {
              t.copy(isNextAction = true)
            } else {
              t
            }
          }
        )
      }
    }
    return demoted
  }

  override suspend fun deleteTask(taskId: Long) {
    projectsFlow.update { list -> list.map { p -> p.copy(tasks = p.tasks.filterNot { it.id == taskId }) } }
  }

  override suspend fun addRoadblock(
    projectId: Long,
    title: String,
    unblockNote: String,
    severity: RoadblockSeverity,
    phaseId: Long?
  ): Long {
    val id = idGen.getAndIncrement()
    mutateProject(projectId) { p ->
      p.copy(roadblocks = p.roadblocks + Roadblock(id, projectId, phaseId, title, unblockNote, severity, false))
    }
    return id
  }

  override suspend fun setRoadblockResolved(roadblockId: Long, resolved: Boolean) {
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(roadblocks = p.roadblocks.map { if (it.id == roadblockId) it.copy(isResolved = resolved) else it })
      }
    }
  }

  override suspend fun deleteRoadblock(roadblockId: Long) {
    projectsFlow.update { list ->
      list.map { p -> p.copy(roadblocks = p.roadblocks.filterNot { it.id == roadblockId }) }
    }
  }

  override suspend fun createCustomWidget(
    projectId: Long,
    title: String,
    description: String,
    htmlCode: String,
    heightDp: Int
  ): Long {
    val id = idGen.getAndIncrement()
    mutateProject(projectId) { p ->
      p.copy(widgets = p.widgets + CustomWidget(id, projectId, title, description, htmlCode, heightDp, 1, null))
    }
    return id
  }

  override suspend fun updateCustomWidget(
    widgetId: Long,
    title: String?,
    description: String?,
    htmlCode: String,
    heightDp: Int?
  ): CustomWidget? {
    var result: CustomWidget? = null
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(
          widgets = p.widgets.map { w ->
            if (w.id == widgetId) {
              val next = w.copy(
                title = title ?: w.title,
                description = description ?: w.description,
                previousHtmlCode = w.htmlCode,
                htmlCode = htmlCode,
                heightDp = heightDp ?: w.heightDp,
                version = w.version + 1
              )
              result = next
              next
            } else w
          }
        )
      }
    }
    return result
  }

  override suspend fun rollbackCustomWidget(widgetId: Long): CustomWidget? {
    var result: CustomWidget? = null
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(
          widgets = p.widgets.map { w ->
            if (w.id == widgetId && w.previousHtmlCode != null) {
              val next = w.copy(
                htmlCode = w.previousHtmlCode,
                previousHtmlCode = w.htmlCode,
                version = w.version + 1
              )
              result = next
              next
            } else w
          }
        )
      }
    }
    return result
  }

  override suspend fun saveWidgetStateJson(widgetId: Long, stateJson: String) {
    projectsFlow.update { list ->
      list.map { p ->
        p.copy(widgets = p.widgets.map { if (it.id == widgetId) it.copy(widgetStateJson = stateJson) else it })
      }
    }
  }

  override suspend fun deleteCustomWidget(widgetId: Long) {
    projectsFlow.update { list ->
      list.map { p -> p.copy(widgets = p.widgets.filterNot { it.id == widgetId }) }
    }
  }

  override fun observeAgentMessages(): Flow<List<AgentChatMessage>> = messagesFlow.asStateFlow()

  override suspend fun addAgentMessage(
    projectId: Long?,
    role: AgentRole,
    content: String,
    actionChips: List<AgentActionChip>,
    pendingConfirmation: PendingConfirmation?
  ): Long {
    val id = idGen.getAndIncrement()
    messagesFlow.update {
      it + AgentChatMessage(id, projectId, role, content, actionChips, pendingConfirmation, System.currentTimeMillis())
    }
    return id
  }

  override suspend fun clearPendingConfirmation(messageId: Long) {
    messagesFlow.update { list ->
      list.map { if (it.id == messageId) it.copy(pendingConfirmation = null) else it }
    }
  }

  override suspend fun clearAgentMessages() {
    messagesFlow.value = emptyList()
  }

  override fun observePinnedAppPackages(): Flow<List<String>> = pinnedFlow.asStateFlow()
  override suspend fun getPinnedAppCount(): Int = pinnedFlow.value.size
  override suspend fun pinApp(packageName: String, activityName: String) {
    pinnedFlow.update { if (it.contains(packageName)) it else it + packageName }
  }

  override suspend fun unpinApp(packageName: String) {
    pinnedFlow.update { it.filterNot { pkg -> pkg == packageName } }
  }

  override fun observeFrictionAppPackages(): Flow<Set<String>> = frictionFlow.asStateFlow()
  override suspend fun setFrictionApp(packageName: String, enabled: Boolean) {
    frictionFlow.update { if (enabled) it + packageName else it - packageName }
  }

  private fun mutateProject(projectId: Long, transform: (Project) -> Project) {
    projectsFlow.update { list -> list.map { if (it.id == projectId) transform(it) else it } }
  }
}

class FakeSettingsStore : SettingsStore {
  private val state = MutableStateFlow(LauncherSettings())
  private var apiKey = ""
  override val settingsFlow: Flow<LauncherSettings> = state.asStateFlow()

  override suspend fun setShowHomeFocusPill(enabled: Boolean) {
    state.update { it.copy(showHomeFocusPill = enabled) }
  }

  override suspend fun setMonochromeAppIcons(enabled: Boolean) {
    state.update { it.copy(monochromeAppIcons = enabled) }
  }

  override suspend fun setFocusModeCollapseBacklog(enabled: Boolean) {
    state.update { it.copy(focusModeCollapseBacklog = enabled) }
  }

  override suspend fun markSamplesSeeded() {
    state.update { it.copy(hasSeededSamples = true) }
  }

  override suspend fun hasSeededSamples(): Boolean = state.value.hasSeededSamples

  override suspend fun saveAgentConfig(
    provider: AgentProviderType,
    baseUrl: String,
    modelName: String,
    newApiKeyOrNull: String?
  ) {
    if (newApiKeyOrNull != null) apiKey = newApiKeyOrNull
    state.update {
      it.copy(agentConfig = AgentProviderConfig(provider, baseUrl, modelName, apiKey.isNotBlank()))
    }
  }

  override suspend fun getDecryptedApiKey(): String = apiKey

  override suspend fun saveUpdateSource(repoSlug: String, directApkUrl: String) {
    state.update { it.copy(updateRepoSlug = repoSlug.trim(), updateDirectApkUrl = directApkUrl.trim()) }
  }
}

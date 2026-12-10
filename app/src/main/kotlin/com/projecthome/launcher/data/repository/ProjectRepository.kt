package com.projecthome.launcher.data.repository

import com.projecthome.launcher.data.local.AgentMessageEntity
import com.projecthome.launcher.data.local.CustomWidgetEntity
import com.projecthome.launcher.data.local.FrictionAppEntity
import com.projecthome.launcher.data.local.PhaseEntity
import com.projecthome.launcher.data.local.PinnedAppEntity
import com.projecthome.launcher.data.local.ProjectDao
import com.projecthome.launcher.data.local.ProjectEntity
import com.projecthome.launcher.data.local.ProjectWithDetails
import com.projecthome.launcher.data.local.RoadblockEntity
import com.projecthome.launcher.data.local.WorkItemEntity
import com.projecthome.launcher.domain.model.AgentActionChip
import com.projecthome.launcher.domain.model.AgentChatMessage
import com.projecthome.launcher.domain.model.AgentRole
import com.projecthome.launcher.domain.model.CustomWidget
import com.projecthome.launcher.domain.model.PendingConfirmation
import com.projecthome.launcher.domain.model.Phase
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.Roadblock
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.SurfacePolarity
import com.projecthome.launcher.domain.model.ThemeMotif
import com.projecthome.launcher.domain.model.WorkItem
import com.projecthome.launcher.domain.model.WorkItemStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/**
 * Clean, sync-ready repository boundary.
 * Local-first today via [LocalProjectRepository]; future sync adapters (GitHub, Drive, REST)
 * can implement or decorate this interface without touching UI or domain layers.
 */
interface ProjectRepository {
  fun observeProjects(): Flow<List<Project>>
  suspend fun getProjectsOnce(): List<Project>
  suspend fun getProjectById(projectId: Long): Project?

  suspend fun createProject(
    name: String,
    tagline: String,
    themeConfig: ProjectThemeConfig = ProjectThemeConfig(),
    starterPhases: List<String> = listOf("Discovery", "Build", "Ship"),
    isSample: Boolean = false,
    updatedAt: Long = System.currentTimeMillis()
  ): Long

  suspend fun updateProjectMeta(projectId: Long, name: String, tagline: String)
  suspend fun updateProjectTheme(projectId: Long, themeConfig: ProjectThemeConfig)
  suspend fun deleteProject(projectId: Long)
  suspend fun deleteSampleProjects()
  suspend fun seedSampleProjects(force: Boolean = false)

  suspend fun addPhase(projectId: Long, name: String, status: PhaseStatus = PhaseStatus.NOT_STARTED): Long
  suspend fun updatePhaseStatus(phaseId: Long, status: PhaseStatus)
  suspend fun deletePhase(phaseId: Long)

  suspend fun addTask(
    projectId: Long,
    title: String,
    phaseId: Long? = null,
    status: WorkItemStatus = WorkItemStatus.TODO,
    isNextAction: Boolean = false
  ): Long

  suspend fun updateTaskStatus(taskId: Long, status: WorkItemStatus)
  suspend fun setNextAction(projectId: Long, taskId: Long)
  suspend fun trimWipToSingleTask(keepTaskId: Long): Int
  suspend fun deleteTask(taskId: Long)

  suspend fun addRoadblock(
    projectId: Long,
    title: String,
    unblockNote: String = "",
    severity: RoadblockSeverity = RoadblockSeverity.HIGH,
    phaseId: Long? = null
  ): Long

  suspend fun setRoadblockResolved(roadblockId: Long, resolved: Boolean)
  suspend fun deleteRoadblock(roadblockId: Long)

  // --- Live Coded Widgets ---
  suspend fun createCustomWidget(
    projectId: Long,
    title: String,
    description: String,
    htmlCode: String,
    heightDp: Int = 220
  ): Long

  suspend fun updateCustomWidget(
    widgetId: Long,
    title: String? = null,
    description: String? = null,
    htmlCode: String,
    heightDp: Int? = null
  ): CustomWidget?

  suspend fun rollbackCustomWidget(widgetId: Long): CustomWidget?
  suspend fun saveWidgetStateJson(widgetId: Long, stateJson: String)
  suspend fun deleteCustomWidget(widgetId: Long)

  // --- Agent Chat History ---
  fun observeAgentMessages(): Flow<List<AgentChatMessage>>
  suspend fun addAgentMessage(
    projectId: Long?,
    role: AgentRole,
    content: String,
    actionChips: List<AgentActionChip> = emptyList(),
    pendingConfirmation: PendingConfirmation? = null
  ): Long

  suspend fun clearPendingConfirmation(messageId: Long)
  suspend fun clearAgentMessages()

  // --- Pinned & Friction Apps ---
  fun observePinnedAppPackages(): Flow<List<String>>
  suspend fun getPinnedAppCount(): Int
  suspend fun pinApp(packageName: String, activityName: String)
  suspend fun unpinApp(packageName: String)

  fun observeFrictionAppPackages(): Flow<Set<String>>
  suspend fun setFrictionApp(packageName: String, enabled: Boolean)
}

class LocalProjectRepository(
  private val dao: ProjectDao
) : ProjectRepository {

  private val json = Json { ignoreUnknownKeys = true }

  override fun observeProjects(): Flow<List<Project>> {
    return dao.observeActiveProjects().map { list -> list.map { it.toDomain() } }
  }

  override suspend fun getProjectsOnce(): List<Project> {
    return dao.getActiveProjectsOnce().map { it.toDomain() }
  }

  override suspend fun getProjectById(projectId: Long): Project? {
    return dao.getProjectById(projectId)?.toDomain()
  }

  override suspend fun createProject(
    name: String,
    tagline: String,
    themeConfig: ProjectThemeConfig,
    starterPhases: List<String>,
    isSample: Boolean,
    updatedAt: Long
  ): Long {
    val nextSort = dao.getMaxProjectSortOrder() + 1
    val projectId = dao.insertProject(
      ProjectEntity(
        name = name.trim(),
        tagline = tagline.trim(),
        sortOrder = nextSort,
        themeMotif = themeConfig.motif.name,
        accentHue = themeConfig.accentHue,
        accentChroma = themeConfig.accentChroma,
        surfacePolarity = themeConfig.surfacePolarity.name,
        isArchived = false,
        isSample = isSample,
        updatedAt = updatedAt
      )
    )
    starterPhases.filter { it.isNotBlank() }.forEachIndexed { idx, phaseName ->
      dao.insertPhase(
        PhaseEntity(
          projectId = projectId,
          name = phaseName.trim(),
          orderIndex = idx,
          status = if (idx == 0) PhaseStatus.IN_PROGRESS.name else PhaseStatus.NOT_STARTED.name
        )
      )
    }
    return projectId
  }

  override suspend fun updateProjectMeta(projectId: Long, name: String, tagline: String) {
    val existing = dao.getProjectById(projectId)?.project ?: return
    dao.updateProject(
      existing.copy(
        name = name.trim().ifBlank { existing.name },
        tagline = tagline.trim(),
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  override suspend fun updateProjectTheme(projectId: Long, themeConfig: ProjectThemeConfig) {
    dao.updateProjectTheme(
      projectId = projectId,
      motif = themeConfig.motif.name,
      hue = themeConfig.accentHue.coerceIn(0f, 359.9f),
      chroma = themeConfig.accentChroma.coerceIn(0f, 1f),
      polarity = themeConfig.surfacePolarity.name,
      updatedAt = System.currentTimeMillis()
    )
  }

  override suspend fun deleteProject(projectId: Long) {
    dao.deleteProjectById(projectId)
  }

  override suspend fun deleteSampleProjects() {
    dao.deleteSampleProjects()
  }

  override suspend fun seedSampleProjects(force: Boolean) {
    if (!force && dao.getProjectCount() > 0) return
    val now = System.currentTimeMillis()
    val threeDaysAgo = now - 3L * 24L * 60L * 60L * 1000L

    // Sample 1: ~67% VELOCITY with 1 high-severity Roadblock + 1 live coded monochrome widget (Cobalt Blueprint Mono)
    val p1 = createProject(
      name = "ProjectHome App",
      tagline = "Monochromatic launcher + live agent",
      themeConfig = ProjectThemeConfig(
        motif = ThemeMotif.BLUEPRINT,
        accentHue = 215f,
        accentChroma = 0.72f,
        surfacePolarity = SurfacePolarity.DARK
      ),
      starterPhases = emptyList(),
      isSample = true,
      updatedAt = now - 2L * 60L * 60L * 1000L
    )
    val p1Discovery = addPhase(p1, "Architecture", PhaseStatus.COMPLETED)
    val p1Build = addPhase(p1, "Core Launcher", PhaseStatus.IN_PROGRESS)
    val p1Launch = addPhase(p1, "Daily Driver", PhaseStatus.NOT_STARTED)

    addTask(p1, "Lock horizontal pager navigation", p1Discovery, WorkItemStatus.DONE)
    addTask(p1, "Design monochromatic tonal scale", p1Discovery, WorkItemStatus.DONE)
    addTask(p1, "Wire live wallpaper cross-fade", p1Build, WorkItemStatus.DONE)
    addTask(p1, "Build 5s distraction friction gate", p1Build, WorkItemStatus.DONE)
    addTask(p1, "Polish Focus Coach quick-win card", p1Build, WorkItemStatus.IN_PROGRESS, isNextAction = true)
    addTask(p1, "Test with real Gemini API key", p1Launch, WorkItemStatus.TODO)
    addTask(p1, "Set as default Home launcher on phone", p1Launch, WorkItemStatus.TODO)

    addRoadblock(
      projectId = p1,
      title = "Need adaptive monochrome icon mask on Android 15",
      unblockNote = "Test ColorMatrix saturation filter across third-party icon packs",
      severity = RoadblockSeverity.HIGH,
      phaseId = p1Build
    )

    createCustomWidget(
      projectId = p1,
      title = "Mono Sprint Pulse",
      description = "Live interactive mini-widget wired to window.ProjectHome — prompt the agent to edit or restyle it live!",
      htmlCode = SAMPLE_SPRINT_PULSE_WIDGET_HTML,
      heightDp = 190
    )

    // Sample 2: ~20% SPARK — stalled 3 days ago (Terracotta Editorial Mono)
    val p2 = createProject(
      name = "Home Studio Desk",
      tagline = "Acoustic panels, lighting & cable purge",
      themeConfig = ProjectThemeConfig(
        motif = ThemeMotif.EDITORIAL,
        accentHue = 18f,
        accentChroma = 0.62f,
        surfacePolarity = SurfacePolarity.DARK
      ),
      starterPhases = emptyList(),
      isSample = true,
      updatedAt = threeDaysAgo
    )
    val p2Plan = addPhase(p2, "Measurements", PhaseStatus.IN_PROGRESS)
    val p2Order = addPhase(p2, "Sourcing", PhaseStatus.NOT_STARTED)
    val p2Mount = addPhase(p2, "Install", PhaseStatus.NOT_STARTED)

    addTask(p2, "Sketch wall panel layout", p2Plan, WorkItemStatus.DONE)
    addTask(p2, "Measure under-desk cable tray width", p2Plan, WorkItemStatus.TODO, isNextAction = true)
    addTask(p2, "Order bias LED strip & clips", p2Order, WorkItemStatus.TODO)
    addTask(p2, "Mount acoustic tiles", p2Mount, WorkItemStatus.TODO)
    dao.touchProject(p2, threeDaysAgo)

    // Sample 3: 100% SHIPPED — resolved luminescence showcase (Sage Organic Bloom Mono)
    val p3 = createProject(
      name = "Portfolio Refresh",
      tagline = "Minimalist case studies & speed pass",
      themeConfig = ProjectThemeConfig(
        motif = ThemeMotif.ORGANIC_BLOOM,
        accentHue = 148f,
        accentChroma = 0.56f,
        surfacePolarity = SurfacePolarity.DARK
      ),
      starterPhases = emptyList(),
      isSample = true,
      updatedAt = now - 6L * 60L * 60L * 1000L
    )
    val p3Write = addPhase(p3, "Copy & Visuals", PhaseStatus.COMPLETED)
    val p3Ship = addPhase(p3, "Deploy", PhaseStatus.COMPLETED)
    addTask(p3, "Rewrite 3 flagship project summaries", p3Write, WorkItemStatus.DONE)
    addTask(p3, "Compress hero media to WebP", p3Write, WorkItemStatus.DONE)
    addTask(p3, "Publish to custom domain", p3Ship, WorkItemStatus.DONE)
  }

  override suspend fun addPhase(projectId: Long, name: String, status: PhaseStatus): Long {
    val nextOrder = dao.getMaxPhaseOrder(projectId) + 1
    val id = dao.insertPhase(
      PhaseEntity(
        projectId = projectId,
        name = name.trim(),
        orderIndex = nextOrder,
        status = status.name
      )
    )
    dao.touchProject(projectId, System.currentTimeMillis())
    return id
  }

  override suspend fun updatePhaseStatus(phaseId: Long, status: PhaseStatus) {
    val phase = dao.getPhaseById(phaseId) ?: return
    dao.updatePhaseStatus(phaseId, status.name)
    dao.touchProject(phase.projectId, System.currentTimeMillis())
  }

  override suspend fun deletePhase(phaseId: Long) {
    val phase = dao.getPhaseById(phaseId) ?: return
    dao.deletePhaseById(phaseId)
    dao.touchProject(phase.projectId, System.currentTimeMillis())
  }

  override suspend fun addTask(
    projectId: Long,
    title: String,
    phaseId: Long?,
    status: WorkItemStatus,
    isNextAction: Boolean
  ): Long {
    val now = System.currentTimeMillis()
    if (isNextAction) {
      dao.clearNextActionInProject(projectId)
    }
    val nextOrder = dao.getMaxWorkItemOrder(projectId) + 1
    val id = dao.insertWorkItem(
      WorkItemEntity(
        projectId = projectId,
        phaseId = phaseId,
        title = title.trim(),
        status = status.name,
        isNextAction = isNextAction,
        orderIndex = nextOrder,
        updatedAt = now
      )
    )
    dao.touchProject(projectId, now)
    return id
  }

  override suspend fun updateTaskStatus(taskId: Long, status: WorkItemStatus) {
    val task = dao.getWorkItemById(taskId) ?: return
    val now = System.currentTimeMillis()
    dao.updateWorkItemStatus(taskId, status.name, now)
    dao.touchProject(task.projectId, now)
  }

  override suspend fun setNextAction(projectId: Long, taskId: Long) {
    val now = System.currentTimeMillis()
    dao.clearNextActionInProject(projectId)
    dao.markNextAction(taskId, now)
    dao.touchProject(projectId, now)
  }

  override suspend fun trimWipToSingleTask(keepTaskId: Long): Int {
    val all = dao.getActiveProjectsOnce()
    val countDemoted = all.flatMap { it.tasks }
      .count { it.status == WorkItemStatus.IN_PROGRESS.name && it.id != keepTaskId }
    val now = System.currentTimeMillis()
    dao.demoteOtherInProgressTasks(keepTaskId, now)
    val kept = dao.getWorkItemById(keepTaskId)
    if (kept != null) {
      dao.clearNextActionInProject(kept.projectId)
      dao.markNextAction(keepTaskId, now)
      dao.touchProject(kept.projectId, now)
    }
    return countDemoted
  }

  override suspend fun deleteTask(taskId: Long) {
    val task = dao.getWorkItemById(taskId) ?: return
    dao.deleteWorkItemById(taskId)
    dao.touchProject(task.projectId, System.currentTimeMillis())
  }

  override suspend fun addRoadblock(
    projectId: Long,
    title: String,
    unblockNote: String,
    severity: RoadblockSeverity,
    phaseId: Long?
  ): Long {
    val now = System.currentTimeMillis()
    val id = dao.insertRoadblock(
      RoadblockEntity(
        projectId = projectId,
        phaseId = phaseId,
        title = title.trim(),
        unblockNote = unblockNote.trim(),
        severity = severity.name,
        isResolved = false,
        createdAt = now,
        resolvedAt = null
      )
    )
    dao.touchProject(projectId, now)
    return id
  }

  override suspend fun setRoadblockResolved(roadblockId: Long, resolved: Boolean) {
    val rb = dao.getRoadblockById(roadblockId) ?: return
    val now = System.currentTimeMillis()
    dao.setRoadblockResolved(roadblockId, resolved, if (resolved) now else null)
    dao.touchProject(rb.projectId, now)
  }

  override suspend fun deleteRoadblock(roadblockId: Long) {
    val rb = dao.getRoadblockById(roadblockId) ?: return
    dao.deleteRoadblockById(roadblockId)
    dao.touchProject(rb.projectId, System.currentTimeMillis())
  }

  override suspend fun createCustomWidget(
    projectId: Long,
    title: String,
    description: String,
    htmlCode: String,
    heightDp: Int
  ): Long {
    val now = System.currentTimeMillis()
    val nextOrder = dao.getMaxWidgetOrder(projectId) + 1
    val id = dao.insertWidget(
      CustomWidgetEntity(
        projectId = projectId,
        title = title.trim(),
        description = description.trim(),
        htmlCode = htmlCode,
        heightDp = heightDp.coerceIn(110, 460),
        version = 1,
        previousHtmlCode = null,
        widgetStateJson = "{}",
        orderIndex = nextOrder,
        updatedAt = now
      )
    )
    dao.touchProject(projectId, now)
    return id
  }

  override suspend fun updateCustomWidget(
    widgetId: Long,
    title: String?,
    description: String?,
    htmlCode: String,
    heightDp: Int?
  ): CustomWidget? {
    val existing = dao.getWidgetById(widgetId) ?: return null
    val now = System.currentTimeMillis()
    val updated = existing.copy(
      title = title?.trim()?.ifBlank { existing.title } ?: existing.title,
      description = description?.trim() ?: existing.description,
      previousHtmlCode = existing.htmlCode,
      htmlCode = htmlCode,
      heightDp = (heightDp ?: existing.heightDp).coerceIn(110, 460),
      version = existing.version + 1,
      updatedAt = now
    )
    dao.updateWidget(updated)
    dao.touchProject(existing.projectId, now)
    return updated.toDomain()
  }

  override suspend fun rollbackCustomWidget(widgetId: Long): CustomWidget? {
    val existing = dao.getWidgetById(widgetId) ?: return null
    val previous = existing.previousHtmlCode ?: return null
    val now = System.currentTimeMillis()
    val rolledBack = existing.copy(
      htmlCode = previous,
      previousHtmlCode = existing.htmlCode,
      version = existing.version + 1,
      updatedAt = now
    )
    dao.updateWidget(rolledBack)
    dao.touchProject(existing.projectId, now)
    return rolledBack.toDomain()
  }

  override suspend fun saveWidgetStateJson(widgetId: Long, stateJson: String) {
    dao.updateWidgetState(widgetId, stateJson, System.currentTimeMillis())
  }

  override suspend fun deleteCustomWidget(widgetId: Long) {
    val existing = dao.getWidgetById(widgetId) ?: return
    dao.deleteWidgetById(widgetId)
    dao.touchProject(existing.projectId, System.currentTimeMillis())
  }

  override fun observeAgentMessages(): Flow<List<AgentChatMessage>> {
    return dao.observeAgentMessages().map { entities ->
      entities.map { entity ->
        val chips = runCatching {
          json.decodeFromString<List<AgentActionChip>>(entity.actionChipsJson)
        }.getOrDefault(emptyList())
        val pending = entity.pendingConfirmationJson?.let { raw ->
          runCatching { json.decodeFromString<PendingConfirmation>(raw) }.getOrNull()
        }
        AgentChatMessage(
          id = entity.id,
          projectId = entity.projectId,
          role = runCatching { AgentRole.valueOf(entity.role) }.getOrDefault(AgentRole.ASSISTANT),
          content = entity.content,
          actionChips = chips,
          pendingConfirmation = pending,
          timestamp = entity.timestamp
        )
      }
    }
  }

  override suspend fun addAgentMessage(
    projectId: Long?,
    role: AgentRole,
    content: String,
    actionChips: List<AgentActionChip>,
    pendingConfirmation: PendingConfirmation?
  ): Long {
    return dao.insertAgentMessage(
      AgentMessageEntity(
        projectId = projectId,
        role = role.name,
        content = content,
        actionChipsJson = json.encodeToString(actionChips),
        pendingConfirmationJson = pendingConfirmation?.let { json.encodeToString(it) },
        timestamp = System.currentTimeMillis()
      )
    )
  }

  override suspend fun clearPendingConfirmation(messageId: Long) {
    dao.clearPendingConfirmation(messageId)
  }

  override suspend fun clearAgentMessages() {
    dao.clearAgentMessages()
  }

  override fun observePinnedAppPackages(): Flow<List<String>> {
    return dao.observePinnedApps().map { list -> list.map { it.packageName } }
  }

  override suspend fun getPinnedAppCount(): Int = dao.getPinnedAppCount()

  override suspend fun pinApp(packageName: String, activityName: String) {
    val nextOrder = dao.getMaxPinnedOrder() + 1
    dao.upsertPinnedApp(PinnedAppEntity(packageName, activityName, nextOrder))
  }

  override suspend fun unpinApp(packageName: String) {
    dao.deletePinnedApp(packageName)
  }

  override fun observeFrictionAppPackages(): Flow<Set<String>> {
    return dao.observeFrictionApps().map { list -> list.map { it.packageName }.toSet() }
  }

  override suspend fun setFrictionApp(packageName: String, enabled: Boolean) {
    if (enabled) {
      dao.upsertFrictionApp(FrictionAppEntity(packageName, System.currentTimeMillis()))
    } else {
      dao.deleteFrictionApp(packageName)
    }
  }

  private fun ProjectWithDetails.toDomain(): Project {
    return Project(
      id = project.id,
      name = project.name,
      tagline = project.tagline,
      sortOrder = project.sortOrder,
      themeConfig = ProjectThemeConfig(
        motif = runCatching { ThemeMotif.valueOf(project.themeMotif) }.getOrDefault(ThemeMotif.BLUEPRINT),
        accentHue = project.accentHue,
        accentChroma = project.accentChroma,
        surfacePolarity = runCatching { SurfacePolarity.valueOf(project.surfacePolarity) }
          .getOrDefault(SurfacePolarity.DARK)
      ),
      isArchived = project.isArchived,
      isSample = project.isSample,
      updatedAt = project.updatedAt,
      phases = phases.sortedBy { it.orderIndex }.map {
        Phase(
          id = it.id,
          projectId = it.projectId,
          name = it.name,
          orderIndex = it.orderIndex,
          status = runCatching { PhaseStatus.valueOf(it.status) }.getOrDefault(PhaseStatus.NOT_STARTED)
        )
      },
      tasks = tasks.sortedBy { it.orderIndex }.map {
        WorkItem(
          id = it.id,
          projectId = it.projectId,
          phaseId = it.phaseId,
          title = it.title,
          status = runCatching { WorkItemStatus.valueOf(it.status) }.getOrDefault(WorkItemStatus.TODO),
          isNextAction = it.isNextAction,
          orderIndex = it.orderIndex,
          updatedAt = it.updatedAt
        )
      },
      roadblocks = roadblocks.sortedByDescending { it.createdAt }.map {
        Roadblock(
          id = it.id,
          projectId = it.projectId,
          phaseId = it.phaseId,
          title = it.title,
          unblockNote = it.unblockNote,
          severity = runCatching { RoadblockSeverity.valueOf(it.severity) }.getOrDefault(RoadblockSeverity.HIGH),
          isResolved = it.isResolved,
          createdAt = it.createdAt,
          resolvedAt = it.resolvedAt
        )
      },
      widgets = widgets.sortedBy { it.orderIndex }.map { it.toDomain() }
    )
  }

  private fun CustomWidgetEntity.toDomain(): CustomWidget = CustomWidget(
    id = id,
    projectId = projectId,
    title = title,
    description = description,
    htmlCode = htmlCode,
    heightDp = heightDp,
    version = version,
    previousHtmlCode = previousHtmlCode,
    widgetStateJson = widgetStateJson,
    orderIndex = orderIndex,
    updatedAt = updatedAt
  )

  companion object {
    val SAMPLE_SPRINT_PULSE_WIDGET_HTML: String = """
      <style>
        .pulse-wrap { display: flex; flex-direction: column; gap: 10px; font-family: system-ui, -apple-system, sans-serif; color: var(--ph-ink); }
        .row { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
        .kpi { font-size: 26px; font-weight: 700; letter-spacing: -0.02em; font-variant-numeric: tabular-nums; }
        .sub { font-size: 11px; color: var(--ph-ink-muted); text-transform: uppercase; letter-spacing: 0.08em; }
        .bars { display: flex; gap: 5px; height: 22px; align-items: flex-end; }
        .bar { flex: 1; background: var(--ph-border); border-radius: 3px; overflow: hidden; height: 100%; position: relative; }
        .bar-fill { position: absolute; bottom: 0; left: 0; right: 0; background: var(--ph-accent); transition: height 0.35s ease; }
        .btn { background: var(--ph-accent); color: var(--ph-on-accent); border: none; border-radius: 8px; padding: 7px 12px; font-size: 12px; font-weight: 600; cursor: pointer; }
        .btn-ghost { background: transparent; color: var(--ph-ink); border: 1px solid var(--ph-border); border-radius: 8px; padding: 6px 10px; font-size: 12px; cursor: pointer; }
      </style>
      <div class="pulse-wrap">
        <div class="row">
          <div>
            <div class="sub">Phase Velocity</div>
            <div class="kpi" id="pct">--%</div>
          </div>
          <div style="text-align:right">
            <div class="sub">Logged Sprints</div>
            <div class="kpi" id="sprints">0</div>
          </div>
        </div>
        <div class="bars" id="bars"></div>
        <div class="row">
          <button class="btn" id="startBtn">Launch 10m Sprint</button>
          <button class="btn-ghost" id="logBtn">+1 Sprint Win</button>
        </div>
      </div>
      <script>
        function render() {
          const data = JSON.parse(window.ProjectHome.getProjectJson());
          const state = JSON.parse(window.ProjectHome.getWidgetState() || '{}');
          document.getElementById('pct').textContent = Math.round(data.progress * 100) + '%';
          document.getElementById('sprints').textContent = String(state.sprints || 0);
          const bars = document.getElementById('bars');
          bars.innerHTML = '';
          (data.phases || []).forEach(p => {
            const b = document.createElement('div');
            b.className = 'bar';
            const fill = document.createElement('div');
            fill.className = 'bar-fill';
            fill.style.height = Math.max(12, Math.round(p.progress * 100)) + '%';
            b.appendChild(fill);
            bars.appendChild(b);
          });
        }
        document.getElementById('startBtn').onclick = () => window.ProjectHome.startSprintTimer(10);
        document.getElementById('logBtn').onclick = () => {
          const st = JSON.parse(window.ProjectHome.getWidgetState() || '{}');
          st.sprints = (st.sprints || 0) + 1;
          window.ProjectHome.saveWidgetState(JSON.stringify(st));
          render();
        };
        window.addEventListener('projecthome:update', render);
        render();
      </script>
    """.trimIndent()
  }
}

package com.projecthome.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.projecthome.launcher.data.apps.LaunchableApp
import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.CustomWidget
import com.projecthome.launcher.domain.model.ProductivityRecommendation
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.RecommendationActionType
import com.projecthome.launcher.domain.model.WorkItemStatus
import com.projecthome.launcher.ui.agent.AgentChatSheet
import com.projecthome.launcher.ui.agent.CodeInspectorSheet
import com.projecthome.launcher.ui.commandcenter.CommandCenterPage
import com.projecthome.launcher.ui.dashboard.ProjectDashboardPage
import com.projecthome.launcher.ui.editor.AddPhaseSheet
import com.projecthome.launcher.ui.editor.AddRoadblockSheet
import com.projecthome.launcher.ui.editor.AddTaskSheet
import com.projecthome.launcher.ui.editor.LauncherSettingsSheet
import com.projecthome.launcher.ui.editor.ProjectFormSheet
import com.projecthome.launcher.ui.editor.ThemeCustomizerSheet
import com.projecthome.launcher.ui.home.AppDrawerSheet
import com.projecthome.launcher.ui.home.FrictionGateOverlay
import com.projecthome.launcher.ui.home.HomeLauncherPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun ProjectHomeRoot(
  controller: ProjectHomeController,
  homeReturnEvents: Flow<Unit>,
  onLaunchAppDirectly: (LaunchableApp) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onOpenDefaultHomeSettings: () -> Unit
) {
  val uiState by controller.uiState.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()

  val totalPages = 2 + uiState.projects.size
  val pagerState = rememberPagerState(initialPage = 1, pageCount = { totalPages })

  // Modal & overlay states
  var showAppDrawer by remember { mutableStateOf(false) }
  var drawerAutoFocusSearch by remember { mutableStateOf(false) }
  var frictionAppPending by remember { mutableStateOf<LaunchableApp?>(null) }
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showAgentSheet by remember { mutableStateOf(false) }
  var agentPrefillPrompt by remember { mutableStateOf<String?>(null) }

  var showNewProjectSheet by remember { mutableStateOf(false) }
  var editingProject by remember { mutableStateOf<Project?>(null) }
  var themeCustomizerProjectId by remember { mutableStateOf<Long?>(null) }
  var addPhaseProjectId by remember { mutableStateOf<Long?>(null) }
  var addTaskRequest by remember { mutableStateOf<Pair<Long, Long?>?>(null) }
  var addRoadblockProjectId by remember { mutableStateOf<Long?>(null) }
  var inspectingWidget by remember { mutableStateOf<CustomWidget?>(null) }

  // Return cleanly to Page 1 (Home) whenever the Android Home button/gesture fires
  LaunchedEffect(homeReturnEvents) {
    homeReturnEvents.collect {
      showAppDrawer = false
      frictionAppPending = null
      showAgentSheet = false
      showSettingsSheet = false
      if (pagerState.currentPage != 1) {
        pagerState.animateScrollToPage(1)
      }
    }
  }

  val activePageProject: Project? = remember(pagerState.currentPage, uiState.projects) {
    val idx = pagerState.currentPage - 2
    if (idx in uiState.projects.indices) uiState.projects[idx] else null
  }

  // Smooth continuous wallpaper cross-fade driven by pager offset distance from Page 1 (Home)
  val distanceFromHome = abs((pagerState.currentPage + pagerState.currentPageOffsetFraction) - 1f).coerceIn(0f, 1f)

  fun jumpToProject(projectId: Long) {
    val idx = uiState.projects.indexOfFirst { it.id == projectId }
    if (idx >= 0) {
      scope.launch { pagerState.animateScrollToPage(2 + idx) }
    }
  }

  fun requestLaunchApp(app: LaunchableApp) {
    if (uiState.frictionPackages.contains(app.packageName)) {
      frictionAppPending = app
    } else {
      onLaunchAppDirectly(app)
    }
  }

  fun handleRecommendation(rec: ProductivityRecommendation) {
    when (rec.actionType) {
      RecommendationActionType.TRIM_WIP_TO_TOP_ONE -> {
        val keepId = rec.targetTaskId ?: return
        controller.trimWipToSingleTask(keepId)
      }
      RecommendationActionType.ASK_AGENT_UNBLOCK -> {
        rec.projectId?.let { jumpToProject(it) }
        agentPrefillPrompt = "Help brainstorm a 2-minute unblock step for: ${rec.title.removePrefix("Unblock: ")}"
        showAgentSheet = true
      }
      RecommendationActionType.START_SPRINT -> {
        val pid = rec.projectId ?: uiState.portfolioSummary.topNextActionProject?.id ?: return
        val proj = uiState.projects.firstOrNull { it.id == pid } ?: return
        val taskTitle = proj.tasks.firstOrNull { it.id == rec.targetTaskId }?.title
          ?: uiState.projectSummaries[pid]?.nextAction?.title
          ?: proj.name
        controller.startSprint(pid, proj.name, taskTitle, rec.suggestedSprintMinutes)
        jumpToProject(pid)
      }
      RecommendationActionType.SLICE_WITH_AGENT -> {
        rec.projectId?.let { jumpToProject(it) }
        val targetTitle = rec.projectId?.let { pid ->
          uiState.projects.firstOrNull { it.id == pid }?.tasks?.firstOrNull { it.id == rec.targetTaskId }?.title
        } ?: rec.title
        agentPrefillPrompt = "Slice this into 2-minute micro-steps: $targetTitle"
        showAgentSheet = true
      }
      RecommendationActionType.JUMP_TO_PROJECT -> {
        rec.projectId?.let { jumpToProject(it) }
      }
      RecommendationActionType.CREATE_PROJECT -> {
        showNewProjectSheet = true
      }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.08f + distanceFromHome * 0.86f))
  ) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize(),
      beyondViewportPageCount = 1
    ) { page ->
      when (page) {
        0 -> {
          CommandCenterPage(
            projects = uiState.projects,
            summaries = uiState.projectSummaries,
            portfolioSummary = uiState.portfolioSummary,
            recommendation = uiState.portfolioRecommendation,
            sprintTimer = uiState.sprintTimer,
            updateState = uiState.updateState,
            onCheckUpdates = { controller.checkForUpdates() },
            onDownloadUpdate = { controller.downloadAndInstallUpdate(it) },
            onInstallPendingUpdate = { controller.installPendingUpdate() },
            onRecommendationAction = ::handleRecommendation,
            onJumpToProject = ::jumpToProject,
            onResolveRoadblock = { controller.resolveRoadblock(it, true) },
            onStartSprint = { pid, name, title, mins -> controller.startSprint(pid, name, title, mins) },
            onToggleSprintPause = { controller.toggleSprintPause() },
            onStopSprint = { controller.stopSprint() },
            onCreateProject = { showNewProjectSheet = true },
            onOpenSettings = { showSettingsSheet = true },
            onOpenAgent = {
              agentPrefillPrompt = null
              showAgentSheet = true
            },
            modifier = Modifier.graphicsLayer { alpha = distanceFromHome.coerceAtLeast(0.15f) }
          )
        }

        1 -> {
          HomeLauncherPage(
            pinnedApps = uiState.pinnedApps,
            frictionPackages = uiState.frictionPackages,
            monochromeIcons = uiState.settings.monochromeAppIcons,
            showFocusPill = uiState.settings.showHomeFocusPill,
            portfolioSummary = uiState.portfolioSummary,
            sprintTimer = uiState.sprintTimer,
            onLaunchApp = ::requestLaunchApp,
            onUnpinApp = { controller.togglePinApp(it) },
            onToggleFrictionApp = { controller.toggleFrictionApp(it) },
            onOpenAppInfo = onOpenAppInfo,
            onOpenAppDrawer = { focusSearch ->
              drawerAutoFocusSearch = focusSearch
              showAppDrawer = true
            },
            onFocusPillClick = {
              val targetId = uiState.sprintTimer?.projectId ?: uiState.portfolioSummary.topNextActionProject?.id
              if (targetId != null) jumpToProject(targetId)
              else scope.launch { pagerState.animateScrollToPage(0) }
            },
            onOpenAgent = {
              agentPrefillPrompt = null
              showAgentSheet = true
            },
            onSwipeHintLeft = { scope.launch { pagerState.animateScrollToPage(0) } },
            onSwipeHintRight = {
              if (uiState.projects.isNotEmpty()) {
                scope.launch { pagerState.animateScrollToPage(2) }
              }
            },
            hasProjects = uiState.projects.isNotEmpty()
          )
        }

        else -> {
          val project = uiState.projects.getOrNull(page - 2)
          if (project != null) {
            val summary = uiState.projectSummaries[project.id] ?: ProgressCalculator.summarizeProject(project)
            ProjectDashboardPage(
              project = project,
              summary = summary,
              recommendation = uiState.projectRecommendations[project.id],
              sprintTimer = uiState.sprintTimer,
              collapseBacklogByDefault = uiState.settings.focusModeCollapseBacklog,
              onRecommendationAction = ::handleRecommendation,
              onCyclePhaseStatus = { phaseId, cur -> controller.cyclePhaseStatus(phaseId, cur) },
              onCycleTaskStatus = { taskId, cur -> controller.cycleTaskStatus(taskId, cur) },
              onToggleTaskById = { taskId -> controller.toggleTaskById(taskId) },
              onCompleteTask = { taskId -> controller.setTaskStatus(taskId, WorkItemStatus.DONE) },
              onPinNextAction = { taskId -> controller.pinNextAction(project.id, taskId) },
              onDeleteTask = { taskId -> controller.deleteTask(taskId) },
              onResolveRoadblock = { rbId -> controller.resolveRoadblock(rbId, true) },
              onAddPhaseClick = { addPhaseProjectId = project.id },
              onAddTaskClick = { phaseId -> addTaskRequest = project.id to phaseId },
              onAddRoadblockClick = { addRoadblockProjectId = project.id },
              onOpenThemeCustomizer = { themeCustomizerProjectId = project.id },
              onEditProjectClick = { editingProject = project },
              onOpenAgent = { prefill ->
                agentPrefillPrompt = prefill
                showAgentSheet = true
              },
              onStartSprint = { taskTitle, mins -> controller.startSprint(project.id, project.name, taskTitle, mins) },
              onToggleSprintPause = { controller.toggleSprintPause() },
              onStopSprint = { controller.stopSprint() },
              onInspectWidgetCode = { widget -> inspectingWidget = widget },
              onRollbackWidget = { widget -> controller.rollbackWidget(widget.id) },
              onDeleteWidget = { widget -> controller.deleteWidget(widget.id) },
              onSaveWidgetState = { wId, stateJson -> controller.saveWidgetState(wId, stateJson) },
              onQuickAddTaskFromWidget = { title ->
                controller.addTask(project.id, title, project.phases.firstOrNull()?.id, WorkItemStatus.TODO, false)
              },
              modifier = Modifier.graphicsLayer { alpha = distanceFromHome.coerceAtLeast(0.15f) }
            )
          }
        }
      }
    }

    // Minimalist Bottom Monochrome Page Indicator
    Row(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      repeat(totalPages) { index ->
        val selected = pagerState.currentPage == index
        Box(
          modifier = Modifier
            .height(5.dp)
            .width(if (selected) 18.dp else if (index == 1) 8.dp else 5.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (selected) 0.92f else 0.34f))
        )
      }
    }

    // 5-Second ADHD Distraction Friction Gate Overlay
    val pendingApp = frictionAppPending
    if (pendingApp != null) {
      val topProj = uiState.portfolioSummary.topNextActionProject
      val topTask = uiState.portfolioSummary.topNextAction
      FrictionGateOverlay(
        app = pendingApp,
        nextActionProjectName = topProj?.name,
        nextActionTitle = topTask?.title,
        onJumpToNextAction = {
          frictionAppPending = null
          if (topProj != null) jumpToProject(topProj.id)
        },
        onStartFiveMinSprint = {
          frictionAppPending = null
          if (topProj != null && topTask != null) {
            controller.startSprint(topProj.id, topProj.name, topTask.title, 5)
            jumpToProject(topProj.id)
          }
        },
        onProceedToApp = {
          val appToOpen = pendingApp
          frictionAppPending = null
          onLaunchAppDirectly(appToOpen)
        },
        onDismiss = { frictionAppPending = null }
      )
    }
  }

  // --- Modal Sheets ---

  if (showAppDrawer) {
    AppDrawerSheet(
      apps = uiState.allApps,
      pinnedPackages = uiState.pinnedPackages,
      frictionPackages = uiState.frictionPackages,
      monochromeIcons = uiState.settings.monochromeAppIcons,
      autoFocusSearch = drawerAutoFocusSearch,
      onLaunchApp = ::requestLaunchApp,
      onTogglePin = { controller.togglePinApp(it) },
      onToggleFriction = { controller.toggleFrictionApp(it) },
      onOpenAppInfo = onOpenAppInfo,
      onDismiss = { showAppDrawer = false }
    )
  }

  if (showAgentSheet) {
    AgentChatSheet(
      activeProject = activePageProject,
      messages = uiState.agentMessages,
      runStatus = uiState.agentStatus,
      agentConfig = uiState.settings.agentConfig,
      initialPrompt = agentPrefillPrompt,
      onSendPrompt = { prompt -> controller.sendAgentPrompt(prompt, activePageProject?.id) },
      onUndoChip = { chip -> controller.undoAgentChip(chip, activePageProject?.id) },
      onInspectWidgetById = { widgetId ->
        val found = uiState.projects.flatMap { it.widgets }.firstOrNull { it.id == widgetId }
        if (found != null) {
          showAgentSheet = false
          inspectingWidget = found
        }
      },
      onConfirmAction = { msgId, conf -> controller.confirmAgentAction(msgId, conf, activePageProject?.id) },
      onCancelAction = { msgId -> controller.cancelAgentAction(msgId, activePageProject?.id) },
      onClearHistory = { controller.clearAgentChat() },
      onOpenSettings = {
        showAgentSheet = false
        showSettingsSheet = true
      },
      onDismiss = { showAgentSheet = false }
    )
  }

  val codeTarget = inspectingWidget
  if (codeTarget != null) {
    CodeInspectorSheet(
      widget = codeTarget,
      onSaveAndHotReload = { title, html, height ->
        controller.updateWidgetCode(codeTarget.id, title, html, height)
      },
      onRollback = { controller.rollbackWidget(codeTarget.id) },
      onDismiss = { inspectingWidget = null }
    )
  }

  val customizerId = themeCustomizerProjectId
  if (customizerId != null) {
    val proj = uiState.projects.firstOrNull { it.id == customizerId }
    if (proj != null) {
      ThemeCustomizerSheet(
        projectName = proj.name,
        initialConfig = proj.themeConfig,
        currentProgress = uiState.projectSummaries[proj.id]?.progress ?: 0f,
        onSaveTheme = { cfg -> controller.updateProjectTheme(proj.id, cfg) },
        onDismiss = { themeCustomizerProjectId = null }
      )
    }
  }

  if (showNewProjectSheet) {
    ProjectFormSheet(
      existing = null,
      onSaveNew = { name, tagline, theme, phases ->
        controller.createProject(name, tagline, theme, phases)
      },
      onSaveEdit = { _, _, _ -> },
      onDismiss = { showNewProjectSheet = false }
    )
  }

  val editProj = editingProject
  if (editProj != null) {
    ProjectFormSheet(
      existing = editProj,
      onSaveNew = { _, _, _, _ -> },
      onSaveEdit = { id, name, tagline -> controller.updateProjectMeta(id, name, tagline) },
      onDelete = { id ->
        controller.deleteProject(id)
        scope.launch { pagerState.animateScrollToPage(1) }
      },
      onDismiss = { editingProject = null }
    )
  }

  val phaseTargetId = addPhaseProjectId
  if (phaseTargetId != null) {
    AddPhaseSheet(
      onAdd = { name, status -> controller.addPhase(phaseTargetId, name, status) },
      onDismiss = { addPhaseProjectId = null }
    )
  }

  val taskReq = addTaskRequest
  if (taskReq != null) {
    val proj = uiState.projects.firstOrNull { it.id == taskReq.first }
    AddTaskSheet(
      phases = proj?.phases.orEmpty(),
      initialPhaseId = taskReq.second,
      onAdd = { title, phaseId, status, pinNext ->
        controller.addTask(taskReq.first, title, phaseId, status, pinNext)
      },
      onDismiss = { addTaskRequest = null }
    )
  }

  val rbTargetId = addRoadblockProjectId
  if (rbTargetId != null) {
    val proj = uiState.projects.firstOrNull { it.id == rbTargetId }
    AddRoadblockSheet(
      phases = proj?.phases.orEmpty(),
      onAdd = { title, note, sev, phaseId ->
        controller.addRoadblock(rbTargetId, title, note, sev, phaseId)
      },
      onDismiss = { addRoadblockProjectId = null }
    )
  }

  if (showSettingsSheet) {
    LauncherSettingsSheet(
      settings = uiState.settings,
      installedVersionName = uiState.installedVersionName,
      updateState = uiState.updateState,
      onSaveUpdateSource = { repo, directUrl -> controller.saveUpdateSource(repo, directUrl) },
      onCheckUpdates = { controller.checkForUpdates() },
      onDownloadUpdate = { controller.downloadAndInstallUpdate(it) },
      onInstallPendingUpdate = { controller.installPendingUpdate() },
      onToggleFocusPill = { controller.setShowHomeFocusPill(it) },
      onToggleMonoIcons = { controller.setMonochromeAppIcons(it) },
      onToggleCollapseBacklog = { controller.setFocusModeCollapseBacklog(it) },
      onSaveAgentConfig = { provider, baseUrl, model, key ->
        controller.saveAgentSettings(provider, baseUrl, model, key)
      },
      onClearSamples = { controller.clearSampleProjects() },
      onRestoreSamples = { controller.restoreSampleProjects() },
      onOpenDefaultHomeSettings = onOpenDefaultHomeSettings,
      onDismiss = { showSettingsSheet = false }
    )
  }
}

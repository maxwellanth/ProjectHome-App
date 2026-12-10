package com.projecthome.launcher.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.domain.model.CustomWidget
import com.projecthome.launcher.domain.model.PhaseProgress
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.ProductivityRecommendation
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectProgressSummary
import com.projecthome.launcher.domain.model.SprintTimerState
import com.projecthome.launcher.domain.model.WorkItem
import com.projecthome.launcher.domain.model.WorkItemStatus
import com.projecthome.launcher.ui.commandcenter.ActiveSprintBanner
import com.projecthome.launcher.ui.commandcenter.FocusCoachCard
import com.projecthome.launcher.ui.theme.DynamicBackdropCanvas
import com.projecthome.launcher.ui.theme.MonochromeThemeEngine
import com.projecthome.launcher.ui.theme.ResolvedMonoTheme
import com.projecthome.launcher.ui.widget.LiveCodeWidgetCard

@Composable
fun ProjectDashboardPage(
  project: Project,
  summary: ProjectProgressSummary,
  recommendation: ProductivityRecommendation?,
  sprintTimer: SprintTimerState?,
  collapseBacklogByDefault: Boolean,
  onRecommendationAction: (ProductivityRecommendation) -> Unit,
  onCyclePhaseStatus: (Long, PhaseStatus) -> Unit,
  onCycleTaskStatus: (Long, WorkItemStatus) -> Unit,
  onToggleTaskById: (Long) -> Unit,
  onCompleteTask: (Long) -> Unit,
  onPinNextAction: (Long) -> Unit,
  onDeleteTask: (Long) -> Unit,
  onResolveRoadblock: (Long) -> Unit,
  onAddPhaseClick: () -> Unit,
  onAddTaskClick: (Long?) -> Unit,
  onAddRoadblockClick: () -> Unit,
  onOpenThemeCustomizer: () -> Unit,
  onEditProjectClick: () -> Unit,
  onOpenAgent: (prefillPrompt: String?) -> Unit,
  onStartSprint: (taskTitle: String, minutes: Int) -> Unit,
  onToggleSprintPause: () -> Unit,
  onStopSprint: () -> Unit,
  onInspectWidgetCode: (CustomWidget) -> Unit,
  onRollbackWidget: (CustomWidget) -> Unit,
  onDeleteWidget: (CustomWidget) -> Unit,
  onSaveWidgetState: (Long, String) -> Unit,
  onQuickAddTaskFromWidget: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val systemDark = isSystemInDarkTheme()
  val resolvedTheme = remember(project.themeConfig, summary.progress, summary.activeRoadblockCount, systemDark) {
    MonochromeThemeEngine.resolve(
      config = project.themeConfig,
      progress = summary.progress,
      activeRoadblockCount = summary.activeRoadblockCount,
      systemDark = systemDark
    )
  }

  val animatedAccent by animateColorAsState(resolvedTheme.accent, tween(500), label = "monoAccent")
  val animatedProgress by animateFloatAsState(summary.progress, tween(600), label = "monoProgress")
  val theme = resolvedTheme.copy(accent = animatedAccent)

  var selectedPhaseFilterId by remember(project.id) { mutableStateOf<Long?>(null) }
  var showTodoBacklog by remember(project.id, collapseBacklogByDefault) { mutableStateOf(!collapseBacklogByDefault) }
  var showCompleted by remember(project.id) { mutableStateOf(false) }

  val filteredTasks = remember(project.tasks, selectedPhaseFilterId) {
    if (selectedPhaseFilterId == null) project.tasks else project.tasks.filter { it.phaseId == selectedPhaseFilterId }
  }
  val inProgressTasks = filteredTasks.filter { it.status == WorkItemStatus.IN_PROGRESS }
  val todoTasks = filteredTasks.filter { it.status == WorkItemStatus.TODO }
  val doneTasks = filteredTasks.filter { it.status == WorkItemStatus.DONE }

  Box(modifier = modifier.fillMaxSize()) {
    DynamicBackdropCanvas(theme = theme)

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 84.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Hero Header with Progress Ring & Stage Pill
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = theme.accentSoft,
                border = BorderStroke(1.dp, theme.borderStrong)
              ) {
                Text(
                  text = "${summary.stage.label.uppercase()} · ${project.themeConfig.motif.displayName.uppercase()}",
                  style = MaterialTheme.typography.labelSmall,
                  color = theme.inkPrimary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }
            }
            Text(
              text = project.name,
              style = MaterialTheme.typography.headlineMedium,
              color = theme.inkPrimary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            if (project.tagline.isNotBlank()) {
              Text(
                text = project.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = theme.inkMuted
              )
            }
          }

          Spacer(modifier = Modifier.width(12.dp))

          Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
              progress = { animatedProgress },
              modifier = Modifier.size(66.dp),
              color = theme.accent,
              trackColor = theme.border,
              strokeWidth = 5.dp
            )
            Text(
              text = "${(animatedProgress * 100).toInt()}%",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = theme.inkPrimary
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Action Header Row (Agent, Theme, Edit, Add)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            onClick = { onOpenAgent(null) },
            shape = RoundedCornerShape(12.dp),
            color = theme.accent,
            modifier = Modifier.weight(1f)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = theme.onAccent, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Prompt Agent", style = MaterialTheme.typography.labelMedium, color = theme.onAccent, fontWeight = FontWeight.SemiBold)
            }
          }
          Surface(
            onClick = onOpenThemeCustomizer,
            shape = RoundedCornerShape(12.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, theme.borderStrong)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.Palette, contentDescription = "Customize Theme", tint = theme.inkPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(5.dp))
              Text("Theme", style = MaterialTheme.typography.labelMedium, color = theme.inkPrimary)
            }
          }
          Surface(
            onClick = onEditProjectClick,
            shape = RoundedCornerShape(12.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, theme.border)
          ) {
            Box(modifier = Modifier.padding(9.dp)) {
              Icon(Icons.Default.Edit, contentDescription = "Edit Project", tint = theme.inkMuted, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      // Active Sprint Banner
      if (sprintTimer != null && sprintTimer.projectId == project.id) {
        item {
          ActiveSprintBanner(
            sprint = sprintTimer,
            theme = theme,
            onTogglePause = onToggleSprintPause,
            onStop = onStopSprint
          )
        }
      }

      // ADHD Focus Coach Recommendation Card (single zero-paralysis next move)
      if (recommendation != null) {
        item {
          FocusCoachCard(
            recommendation = recommendation,
            theme = theme,
            onAction = { onRecommendationAction(recommendation) }
          )
        }
      }

      // Next Action Spotlight Card
      if (summary.nextAction != null) {
        item {
          val nextTask = summary.nextAction
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = theme.surfaceElevated.copy(alpha = 0.94f),
            border = BorderStroke(1.5.dp, theme.accent)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.Bolt, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                  Text("NEXT ACTION SPOTLIGHT", style = MaterialTheme.typography.labelSmall, color = theme.accent, fontWeight = FontWeight.Bold)
                }
                Text(nextTask.status.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = theme.inkMuted)
              }

              Text(
                text = nextTask.title,
                style = MaterialTheme.typography.titleMedium,
                color = theme.inkPrimary
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Button(
                  onClick = { onCompleteTask(nextTask.id) },
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                  onClick = { onStartSprint(nextTask.title, 10) },
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, theme.borderStrong),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.inkPrimary),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                  Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("10m", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                  onClick = { onOpenAgent("Slice this task into tiny 2-minute micro-steps: ${nextTask.title}") },
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, theme.borderStrong),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.inkPrimary),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                  Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("2m Slice", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }
      }

      // Phase Stepper Strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("PHASES (${summary.phaseProgress.size})", style = MaterialTheme.typography.labelSmall, color = theme.inkMuted)
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectedPhaseFilterId != null) {
              TextButton(onClick = { selectedPhaseFilterId = null }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Show All", style = MaterialTheme.typography.labelSmall, color = theme.accent)
              }
            }
            TextButton(onClick = onAddPhaseClick, contentPadding = PaddingValues(horizontal = 8.dp)) {
              Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
              Text("Phase", style = MaterialTheme.typography.labelSmall, color = theme.accent)
            }
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(summary.phaseProgress, key = { it.phase.id }) { pp ->
            PhasePillCard(
              phaseProgress = pp,
              theme = theme,
              isSelected = selectedPhaseFilterId == pp.phase.id,
              onToggleFilter = {
                selectedPhaseFilterId = if (selectedPhaseFilterId == pp.phase.id) null else pp.phase.id
              },
              onCycleStatus = { onCyclePhaseStatus(pp.phase.id, pp.phase.status) }
            )
          }
        }
      }

      // Roadblocks Section (high-contrast inverted monochrome alert cards)
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "ROADBLOCKS (${project.activeRoadblocks.size})",
            style = MaterialTheme.typography.labelSmall,
            color = theme.inkMuted
          )
          TextButton(onClick = onAddRoadblockClick, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
            Text("Blocker", style = MaterialTheme.typography.labelSmall, color = theme.accent)
          }
        }
      }

      if (project.activeRoadblocks.isNotEmpty()) {
        items(project.activeRoadblocks, key = { it.id }) { blocker ->
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = theme.alertSurface,
            border = BorderStroke(1.5.dp, theme.inkPrimary)
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = theme.alertInk, modifier = Modifier.size(16.dp))
                Text(
                  text = "${blocker.severity.label.uppercase()} ROADBLOCK",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = theme.alertInk.copy(alpha = 0.78f)
                )
              }
              Text(blocker.title, style = MaterialTheme.typography.titleMedium, color = theme.alertInk)
              if (blocker.unblockNote.isNotBlank()) {
                Text(blocker.unblockNote, style = MaterialTheme.typography.bodySmall, color = theme.alertInk.copy(alpha = 0.80f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { onResolveRoadblock(blocker.id) },
                  shape = RoundedCornerShape(10.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = theme.alertInk, contentColor = theme.alertSurface),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Mark Resolved", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                  onClick = { onOpenAgent("Help brainstorm a 2-minute unblock move for roadblock: ${blocker.title}") },
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, theme.alertInk),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.alertInk),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                  Text("Unblock w/ Agent", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }
        }
      }

      // What's Being Done (In Progress)
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("IN PROGRESS (${inProgressTasks.size})", style = MaterialTheme.typography.labelSmall, color = theme.inkMuted)
          TextButton(onClick = { onAddTaskClick(selectedPhaseFilterId) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
            Text("Task", style = MaterialTheme.typography.labelSmall, color = theme.accent)
          }
        }
      }
      if (inProgressTasks.isEmpty()) {
        item {
          Text("Nothing active right now—promote a To Do task or start a 5m sprint.", style = MaterialTheme.typography.bodySmall, color = theme.inkMuted)
        }
      } else {
        items(inProgressTasks, key = { it.id }) { task ->
          WorkItemRowCard(
            task = task,
            theme = theme,
            onCycleStatus = { onCycleTaskStatus(task.id, task.status) },
            onPinNextAction = { onPinNextAction(task.id) },
            onDelete = { onDeleteTask(task.id) }
          )
        }
      }

      // Still To Do (Collapsible Focus-First Backlog)
      item {
        Surface(
          onClick = { showTodoBacklog = !showTodoBacklog },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = theme.surface.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, theme.border)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "STILL TO DO (${todoTasks.size})${if (!showTodoBacklog && todoTasks.isNotEmpty()) " · HIDDEN FOR FOCUS" else ""}",
              style = MaterialTheme.typography.labelSmall,
              color = theme.inkMuted
            )
            Icon(
              imageVector = if (showTodoBacklog) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = null,
              tint = theme.inkMuted,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }
      if (showTodoBacklog) {
        items(todoTasks, key = { it.id }) { task ->
          WorkItemRowCard(
            task = task,
            theme = theme,
            onCycleStatus = { onCycleTaskStatus(task.id, task.status) },
            onPinNextAction = { onPinNextAction(task.id) },
            onDelete = { onDeleteTask(task.id) }
          )
        }
      }

      // Live Coded Widgets Section
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("LIVE CODED WIDGETS (${project.widgets.size})", style = MaterialTheme.typography.labelSmall, color = theme.inkMuted)
          TextButton(
            onClick = { onOpenAgent("Build a monochromatic interactive widget for ${project.name}: ") },
            contentPadding = PaddingValues(horizontal = 8.dp)
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Code Widget", style = MaterialTheme.typography.labelSmall, color = theme.accent)
          }
        }
      }
      items(project.widgets, key = { it.id }) { widget ->
        LiveCodeWidgetCard(
          widget = widget,
          project = project,
          theme = theme,
          onEditWithAgent = { w -> onOpenAgent("Update widget \"${w.title}\" (id=${w.id}): ") },
          onInspectCode = onInspectWidgetCode,
          onRollback = onRollbackWidget,
          onDelete = onDeleteWidget,
          onSaveWidgetState = onSaveWidgetState,
          onToggleTask = onToggleTaskById,
          onResolveRoadblock = onResolveRoadblock,
          onAddTask = onQuickAddTaskFromWidget,
          onStartSprint = { mins -> onStartSprint(summary.nextAction?.title ?: project.name, mins) }
        )
      }

      // Completed Tasks (Collapsible)
      if (doneTasks.isNotEmpty()) {
        item {
          Surface(
            onClick = { showCompleted = !showCompleted },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = theme.surface.copy(alpha = 0.50f),
            border = BorderStroke(1.dp, theme.border)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("COMPLETED (${doneTasks.size})", style = MaterialTheme.typography.labelSmall, color = theme.inkMuted)
              Icon(
                imageVector = if (showCompleted) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = theme.inkMuted,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
        if (showCompleted) {
          items(doneTasks, key = { it.id }) { task ->
            WorkItemRowCard(
              task = task,
              theme = theme,
              onCycleStatus = { onCycleTaskStatus(task.id, task.status) },
              onPinNextAction = { onPinNextAction(task.id) },
              onDelete = { onDeleteTask(task.id) }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PhasePillCard(
  phaseProgress: PhaseProgress,
  theme: ResolvedMonoTheme,
  isSelected: Boolean,
  onToggleFilter: () -> Unit,
  onCycleStatus: () -> Unit
) {
  Surface(
    onClick = onToggleFilter,
    shape = RoundedCornerShape(14.dp),
    color = if (isSelected) theme.accentSoft else theme.surface.copy(alpha = 0.88f),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) theme.accent else theme.border)
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = phaseProgress.phase.name,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = theme.inkPrimary
        )
        Text(
          text = "${(phaseProgress.progress * 100).toInt()}%",
          style = MaterialTheme.typography.labelSmall,
          color = theme.accent
        )
      }
      Surface(
        onClick = onCycleStatus,
        shape = RoundedCornerShape(6.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(1.dp, theme.border)
      ) {
        Text(
          text = phaseProgress.phase.status.label.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = theme.inkMuted,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
      }
    }
  }
}

@Composable
private fun WorkItemRowCard(
  task: WorkItem,
  theme: ResolvedMonoTheme,
  onCycleStatus: () -> Unit,
  onPinNextAction: () -> Unit,
  onDelete: () -> Unit
) {
  val isDone = task.status == WorkItemStatus.DONE
  Surface(
    onClick = onCycleStatus,
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = theme.surface.copy(alpha = if (isDone) 0.55f else 0.90f),
    border = BorderStroke(1.dp, if (task.isNextAction && !isDone) theme.accent else theme.border)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = when (task.status) {
          WorkItemStatus.DONE -> Icons.Default.CheckCircle
          WorkItemStatus.IN_PROGRESS -> Icons.Default.PlayArrow
          WorkItemStatus.TODO -> Icons.Default.RadioButtonUnchecked
        },
        contentDescription = "Advance status",
        tint = if (task.status == WorkItemStatus.IN_PROGRESS || isDone) theme.accent else theme.inkMuted,
        modifier = Modifier.size(20.dp)
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = task.title,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isDone) theme.inkMuted else theme.inkPrimary,
        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
        modifier = Modifier.weight(1f)
      )
      if (!isDone) {
        IconButton(onClick = onPinNextAction, modifier = Modifier.size(32.dp)) {
          Icon(
            imageVector = if (task.isNextAction) Icons.Default.Star else Icons.Default.StarBorder,
            contentDescription = "Pin as Next Action",
            tint = if (task.isNextAction) theme.accent else theme.inkMuted,
            modifier = Modifier.size(18.dp)
          )
        }
      }
      IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
        Icon(
          imageVector = Icons.Default.DeleteOutline,
          contentDescription = "Delete task",
          tint = theme.inkMuted,
          modifier = Modifier.size(17.dp)
        )
      }
    }
  }
}
